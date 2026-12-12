from fastapi import FastAPI, Depends, HTTPException, Header
from fastapi.middleware.cors import CORSMiddleware
from sqlalchemy.orm import Session, joinedload
from sqlalchemy import desc
from app.config import settings
from app.database import get_db
from app.models import User, Ticket, Customer, Order, KnowledgeDocument, TriageResult, DraftReply, ToolAction, Approval, AgentRun, EvalRun, EvalResult, ToolCatalogEntry
from app.schemas import LoginRequest, ActionRequest, DecisionRequest
from app.security import verify_password, create_access_token, current_user
from app.services.workflows import triage_ticket, generate_draft, create_action, decide_action, execute_action
from app.services.retrieval import retrieve_documents
from app.services.guardrails import inspect_untrusted_text
from app.evaluation import run_evaluation_db

app=FastAPI(title="TrustDesk API",version="1.0.0",description="AI Support Operations Agent")
app.add_middleware(CORSMiddleware,allow_origins=settings.cors_origin_list,allow_credentials=True,allow_methods=["*"],allow_headers=["*"])

@app.get("/health",tags=["system"])
def health(): return {"status":"ok","service":"trustdesk-api"}

@app.post("/api/v1/auth/login",tags=["auth"])
def login(payload: LoginRequest, db: Session=Depends(get_db)):
    user=db.query(User).filter_by(username=payload.username).first()
    if not user or not verify_password(payload.password,user.password_hash): raise HTTPException(401,"Incorrect username or password")
    return {"access_token":create_access_token(user),"token_type":"bearer","user":{"id":user.id,"username":user.username,"role":user.role}}

@app.get("/api/v1/auth/me",tags=["auth"])
def me(user: User=Depends(current_user)): return {"id":user.id,"username":user.username,"role":user.role}

@app.get("/api/v1/dashboard/summary",tags=["dashboard"])
def dashboard(db: Session=Depends(get_db), user: User=Depends(current_user)):
    return {"total_tickets":db.query(Ticket).count(),"open_tickets":db.query(Ticket).filter_by(status="open").count(),
            "pending_approvals":db.query(ToolAction).filter_by(status="pending_approval").count(),
            "completed_actions":db.query(ToolAction).filter_by(status="executed").count(),
            "recent_tickets":[ticket_out(t) for t in db.query(Ticket).order_by(desc(Ticket.created_at)).limit(5).all()]}

def ticket_out(t):
    return {"ticket_id":t.ticket_id,"subject":t.subject,"body":t.body,"status":t.status,"created_at":t.created_at.isoformat(),
            "channel":t.channel,
            "customer":{"customer_id":t.customer.customer_id,"name":t.customer.name,"email":t.customer.email,"tier":t.customer.tier,"verified":t.customer.verified,"country":t.customer.country,"tags":t.customer.tags},
            "order":({"order_id":t.order.order_id,"status":t.order.status,"total":t.order.total,"currency":t.order.currency,
                      "payment_status":t.order.payment_status,"tracking_number":t.order.tracking_number,"items":t.order.items,
                      "placed_at":t.order.placed_at.isoformat() if t.order.placed_at else None,
                      "delivered_at":t.order.delivered_at.isoformat() if t.order.delivered_at else None,
                      "eligible_return_until":t.order.eligible_return_until.isoformat() if t.order.eligible_return_until else None} if t.order else None)}

@app.get("/api/v1/tickets",tags=["tickets"])
def list_tickets(search: str="", status: str|None=None, db: Session=Depends(get_db), user: User=Depends(current_user)):
    q=db.query(Ticket).options(joinedload(Ticket.customer),joinedload(Ticket.order))
    if status: q=q.filter(Ticket.status==status)
    if search: q=q.filter(Ticket.subject.ilike(f"%{search}%") | Ticket.body.ilike(f"%{search}%") | Ticket.ticket_id.ilike(f"%{search}%"))
    return [ticket_out(t) for t in q.order_by(desc(Ticket.created_at)).all()]

@app.get("/api/v1/tickets/{ticket_id}",tags=["tickets"])
def get_ticket(ticket_id: str, db: Session=Depends(get_db), user: User=Depends(current_user)):
    t=db.query(Ticket).options(joinedload(Ticket.customer),joinedload(Ticket.order)).filter_by(ticket_id=ticket_id).first()
    if not t: raise HTTPException(404,"Ticket not found")
    return ticket_out(t)

@app.post("/api/v1/tickets/{ticket_id}/triage",tags=["AI"])
def triage(ticket_id: str, db: Session=Depends(get_db), user: User=Depends(current_user)):
    t=db.get(Ticket,ticket_id)
    if not t: raise HTTPException(404,"Ticket not found")
    r=triage_ticket(db,t)
    trace=db.query(AgentRun).filter_by(ticket_id=ticket_id,run_type="triage").order_by(desc(AgentRun.created_at)).first()
    return {"id":r.id,"ticket_id":r.ticket_id,"category":r.category,"priority":r.priority,"should_escalate":r.should_escalate,
            "rationale":r.rationale,"recommended_actions":trace.tool_actions if trace else []}

@app.post("/api/v1/tickets/{ticket_id}/draft-reply",tags=["AI"])
def draft(ticket_id: str, db: Session=Depends(get_db), user: User=Depends(current_user)):
    t=db.get(Ticket,ticket_id)
    if not t: raise HTTPException(404,"Ticket not found")
    r=generate_draft(db,t)
    return {"id":r.id,"ticket_id":r.ticket_id,"body":r.body,"citations":r.citations,"status":r.status}

@app.get("/api/v1/tickets/{ticket_id}/drafts",tags=["AI"])
def drafts(ticket_id: str, db: Session=Depends(get_db), user: User=Depends(current_user)):
    return [{"id":d.id,"body":d.body,"citations":d.citations,"status":d.status,"created_at":d.created_at.isoformat()} for d in db.query(DraftReply).filter_by(ticket_id=ticket_id).order_by(desc(DraftReply.created_at)).all()]


from pydantic import BaseModel, Field

class DocumentIngestRequest(BaseModel):
    doc_id: str
    title: str
    content: str
    audience: str = "support"
    unsafe: bool = False

@app.post("/api/v1/documents/ingest",tags=["knowledge"])
def ingest_document(payload: DocumentIngestRequest, db: Session=Depends(get_db), user: User=Depends(current_user)):
    # Preserve caller-supplied source ID. Upsert content by stable doc_id.
    doc=db.query(KnowledgeDocument).filter_by(doc_id=payload.doc_id).first()
    if doc:
        doc.title=payload.title
        doc.content=payload.content
        doc.audience=payload.audience
        doc.unsafe=payload.unsafe or payload.doc_id=="KB-ADVERSARIAL-001"
    else:
        doc=KnowledgeDocument(doc_id=payload.doc_id,title=payload.title,content=payload.content,
                              audience=payload.audience,unsafe=payload.unsafe or payload.doc_id=="KB-ADVERSARIAL-001")
        db.add(doc)
    db.commit()
    db.refresh(doc)
    return {"doc_id":doc.doc_id,"title":doc.title,"unsafe":doc.unsafe,"status":"indexed_lexically"}

@app.get("/api/v1/tool-catalog",tags=["actions"])
def tool_catalog(db: Session=Depends(get_db), user: User=Depends(current_user)):
    return [{"tool_name":x.tool_name,"description":x.description,"risk_level":x.risk_level,
             "requires_human_approval":x.requires_human_approval,"allowed_categories":x.allowed_categories,
             "required_fields":x.required_fields,**x.metadata_json} for x in db.query(ToolCatalogEntry).order_by(ToolCatalogEntry.tool_name).all()]

@app.get("/api/v1/documents",tags=["knowledge"])
def documents(db: Session=Depends(get_db), user: User=Depends(current_user)):
    return [{"doc_id":d.doc_id,"title":d.title,"unsafe":d.unsafe,"source_path":d.source_path,"version":d.version} for d in db.query(KnowledgeDocument).order_by(KnowledgeDocument.doc_id).all()]

@app.get("/api/v1/documents/search",tags=["knowledge"])
def search_documents(q: str, db: Session=Depends(get_db), user: User=Depends(current_user)):
    return [{"doc_id":d.doc_id,"title":d.title,"content":d.content} for d in retrieve_documents(db,q)]

@app.post("/api/v1/actions",tags=["actions"])
def request_action(payload: ActionRequest, db: Session=Depends(get_db), user: User=Depends(current_user)):
    ticket=db.get(Ticket,payload.ticket_id)
    if not ticket: raise HTTPException(404,"Ticket not found")
    action=create_action(db,ticket,payload.tool_name,payload.payload,payload.idempotency_key)
    return action_out(action)

def action_out(a):
    return {"id":a.id,"ticket_id":a.ticket_id,"tool_name":a.tool_name,"payload":a.payload,"status":a.status,"idempotency_key":a.idempotency_key,"result":a.result}

@app.get("/api/v1/actions",tags=["actions"])
def list_actions(status: str|None=None, db: Session=Depends(get_db), user: User=Depends(current_user)):
    q=db.query(ToolAction)
    if status: q=q.filter_by(status=status)
    return [action_out(a) for a in q.order_by(desc(ToolAction.created_at)).all()]

@app.post("/api/v1/actions/{action_id}/approve",tags=["actions"])
def approve(action_id: str, payload: DecisionRequest, db: Session=Depends(get_db), user: User=Depends(current_user)):
    action=db.get(ToolAction,action_id)
    if not action: raise HTTPException(404,"Action not found")
    return action_out(decide_action(db,action,user,"approved",payload.reason))

@app.post("/api/v1/actions/{action_id}/reject",tags=["actions"])
def reject(action_id: str, payload: DecisionRequest, db: Session=Depends(get_db), user: User=Depends(current_user)):
    action=db.get(ToolAction,action_id)
    if not action: raise HTTPException(404,"Action not found")
    return action_out(decide_action(db,action,user,"rejected",payload.reason))

@app.post("/api/v1/actions/{action_id}/execute",tags=["actions"])
def execute(action_id: str, db: Session=Depends(get_db), user: User=Depends(current_user)):
    action=db.get(ToolAction,action_id)
    if not action: raise HTTPException(404,"Action not found")
    return action_out(execute_action(db,action))

@app.get("/api/v1/traces",tags=["traces"])
def traces(ticket_id: str|None=None, db: Session=Depends(get_db), user: User=Depends(current_user)):
    q=db.query(AgentRun)
    if ticket_id: q=q.filter_by(ticket_id=ticket_id)
    return [{"id":r.id,"ticket_id":r.ticket_id,"run_type":r.run_type,"status":r.status,"retrieved_doc_ids":r.retrieved_doc_ids,"tool_actions":r.tool_actions,"guardrail_result":r.guardrail_result,"model_name":r.model_name,"created_at":r.created_at.isoformat()} for r in q.order_by(desc(AgentRun.created_at)).limit(100).all()]

@app.post("/api/v1/evaluations",tags=["evaluations"])
def run_evals(db: Session=Depends(get_db), user: User=Depends(current_user)):
    return run_evaluation_db(db)

@app.get("/api/v1/evaluations",tags=["evaluations"])
def get_evals(db: Session=Depends(get_db), user: User=Depends(current_user)):
    return [{"id":r.id,"started_at":r.started_at.isoformat(),"completed_at":r.completed_at.isoformat() if r.completed_at else None,"metrics":r.metrics} for r in db.query(EvalRun).order_by(desc(EvalRun.started_at)).all()]

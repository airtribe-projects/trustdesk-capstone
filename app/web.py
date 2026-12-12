from fastapi import APIRouter
from fastapi.responses import HTMLResponse

router = APIRouter()


@router.get("/", response_class=HTMLResponse, include_in_schema=False)
def dashboard():
    return HTMLResponse("""
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>TrustDesk Support Dashboard</title>
<style>
body{font-family:Arial,sans-serif;background:#f3f5f9;color:#202938;margin:0}
header{background:#172b4d;color:white;padding:22px 6%}
main{max-width:1100px;margin:25px auto;padding:0 18px}
.card{background:white;padding:20px;margin-bottom:18px;border-radius:10px;box-shadow:0 2px 8px #0001}
h1{margin:0;font-size:25px}h2{margin-top:0;font-size:19px}
input{padding:11px;border:1px solid #ccd3df;border-radius:6px;max-width:100%;box-sizing:border-box}
button{padding:10px 14px;border:0;border-radius:6px;background:#2457a6;color:white;cursor:pointer;margin:4px}
button:hover{background:#173c78}
.secondary{background:#596579}.danger{background:#b83232}
#tickets,#drafts{display:grid;gap:12px}
.item{border:1px solid #e0e5ed;padding:14px;border-radius:8px}
pre{white-space:pre-wrap;overflow-wrap:anywhere;background:#172033;color:#e5edf9;padding:15px;border-radius:8px;max-height:400px;overflow:auto}
small{color:#68758a}
label{display:block;margin:10px 0 5px}
</style>
</head>
<body>
<header>
<h1>TrustDesk</h1>
<p>AI-powered customer support and human approval dashboard</p>
</header>
<main>
<section class="card">
<h2>API Authentication</h2>
<label for="token">Demo API Token (Bearer token)</label>
<input id="token" type="password" placeholder="Enter your API token" style="width:100%">
<button onclick="saveToken()">Save Token</button>
<button class="secondary" onclick="clearToken()">Clear Token</button>
<p id="authStatus"><small>Enter your configured API token to use the dashboard.</small></p>
</section>

<section class="card">
<h2>Customer Tickets</h2>
<button onclick="loadTickets()">Load Tickets</button>
<div id="tickets"></div>
</section>

<section class="card">
<h2>Pending Draft Approvals</h2>
<label for="reviewer">Reviewer ID</label>
<input id="reviewer" value="demo-reviewer">
<button onclick="loadDrafts()">Load Pending Drafts</button>
<div id="drafts"></div>
</section>

<section class="card">
<h2>API Results</h2>
<pre id="output">Results will appear here.</pre>
</section>
</main>

<script>
const tokenInput=document.getElementById("token");
const output=document.getElementById("output");

tokenInput.value=sessionStorage.getItem("trustdesk_token")||"";

function saveToken(){
    if(!tokenInput.value.trim()){alert("Enter your API token.");return;}
    sessionStorage.setItem("trustdesk_token",tokenInput.value.trim());
    document.getElementById("authStatus").textContent="Token saved for this browser session.";
}

function clearToken(){
    sessionStorage.removeItem("trustdesk_token");
    tokenInput.value="";
    document.getElementById("authStatus").textContent="Token cleared.";
}

async function api(path,method="GET",body=null){
    const token=tokenInput.value.trim();
    if(!token)throw new Error("Please enter your API token first.");
    const options={
        method,
        headers:{"Authorization":"Bearer "+token}
    };
    if(body!==null){
        options.headers["Content-Type"]="application/json";
        options.body=JSON.stringify(body);
    }
    const response=await fetch("/api"+path,options);
    const data=await response.json();
    if(!response.ok)throw new Error(JSON.stringify(data));
    return data;
}

function showResult(data){
    output.textContent=JSON.stringify(data,null,2);
}

async function loadTickets(){
    try{
        const data=await api("/tickets");
        const container=document.getElementById("tickets");
        container.innerHTML="";
        data.forEach(ticket=>{
            const item=document.createElement("div");
            item.className="item";
            const heading=document.createElement("strong");
            heading.textContent=ticket.subject;
            const details=document.createElement("p");
            details.textContent="Ticket: "+ticket.ticket_id+" | Status: "+ticket.status;
            const triage=document.createElement("button");
            triage.textContent="Run AI Triage";
            triage.onclick=()=>runTriage(ticket.ticket_id);
            const draft=document.createElement("button");
            draft.textContent="Generate Draft";
            draft.onclick=()=>createDraft(ticket.ticket_id);
            item.append(heading,details,triage,draft);
            container.appendChild(item);
        });
        showResult(data);
    }catch(error){showResult({error:error.message});}
}

async function runTriage(id){
    try{
        const result=await api("/tickets/"+encodeURIComponent(id)+"/triage","POST");
        showResult(result);
    }catch(error){showResult({error:error.message});}
}

async function createDraft(id){
    try{
        const result=await api("/tickets/"+encodeURIComponent(id)+"/draft","POST");
        showResult(result);
        await loadDrafts();
    }catch(error){showResult({error:error.message});}
}

async function loadDrafts(){
    try{
        const result=await api("/drafts/pending");
        const container=document.getElementById("drafts");
        container.innerHTML="";
        result.drafts.forEach(draft=>{
            const item=document.createElement("div");
            item.className="item";
            const heading=document.createElement("strong");
            heading.textContent="Draft: "+draft.draft_id;
            const details=document.createElement("p");
            details.textContent="Ticket: "+draft.ticket_id+" | "+draft.status;
            const body=document.createElement("p");
            body.textContent=draft.body;
            const approve=document.createElement("button");
            approve.textContent="Approve";
            approve.onclick=()=>reviewDraft(draft.draft_id,"approve");
            const reject=document.createElement("button");
            reject.textContent="Reject";
            reject.className="danger";
            reject.onclick=()=>reviewDraft(draft.draft_id,"reject");
            item.append(heading,details,body,approve,reject);
            container.appendChild(item);
        });
        showResult(result);
    }catch(error){showResult({error:error.message});}
}

async function reviewDraft(id,decision){
    const reviewer=document.getElementById("reviewer").value.trim();
    if(!reviewer){alert("Enter reviewer ID.");return;}
    if(!confirm("Are you sure you want to "+decision+" this draft?"))return;
    try{
        const result=await api(
            "/drafts/"+encodeURIComponent(id)+"/"+decision,
            "POST",
            {reviewer_id:reviewer,reason:"Reviewed through TrustDesk dashboard"}
        );
        showResult(result);
        await loadDrafts();
    }catch(error){showResult({error:error.message});}
}
</script>
</body>
</html>
""")

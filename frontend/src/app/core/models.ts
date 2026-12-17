export interface LoginRequest {
  email: string;
  password: string;
}

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  email: string;
  role: string;
}

export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
  first: boolean;
  last: boolean;
}

export interface TicketSummary {
  ticketId: string;
  customerId: string;
  orderId: string | null;
  channel: string;
  subject: string;
  createdAt: string;
  status: string;
  category: string | null;
  priority: string | null;
  sentiment: string | null;
  escalated: boolean;
  escalationReason: string | null;
}

export interface Customer {
  customerId: string;
  name: string;
  email: string;
  tier: string;
  country: string;
  createdAt: string;
  verified: boolean;
  tags: unknown;
}

export interface CustomerWithOrders extends Customer {
  orders: Order[];
}

export interface TicketCreateRequest {
  customerId: string;
  orderId?: string | null;
  channel: 'email' | 'chat' | 'web';
  subject: string;
  body: string;
}

export interface Order {
  orderId: string;
  customerId: string;
  status: string;
  placedAt: string;
  deliveredAt: string | null;
  eligibleReturnUntil: string | null;
  total: number;
  currency: string;
  paymentStatus: string;
  trackingNumber: string | null;
  items: unknown;
}

export interface TicketDraft {
  id: string;
  replyText: string;
  citedDocIds: string[];
  confidence: number;
  refusedOrEscalated: boolean;
  createdAt: string;
}

export interface ToolAction {
  id: string;
  toolName: string;
  payload: Record<string, unknown> | null;
  status: string;
  idempotencyKey: string | null;
  recommendedBy: string | null;
  reviewedBy: string | null;
  executionResult: unknown;
  createdAt: string;
  updatedAt: string;
}

export interface AiTrace {
  id: string;
  ticketId: string;
  runType: string;
  retrievedDocIds: string[];
  toolActions: unknown;
  guardrailResult: Record<string, unknown> | null;
  finalStatus: string;
  modelUsed: string | null;
  latencyMs: number | null;
  createdAt: string;
}

export interface TicketDetail {
  ticketId: string;
  channel: string;
  subject: string;
  body: string;
  createdAt: string;
  status: string;
  category: string | null;
  priority: string | null;
  sentiment: string | null;
  escalated: boolean;
  escalationReason: string | null;
  customer: Customer;
  order: Order | null;
  latestDraft: TicketDraft | null;
  toolActions: ToolAction[];
  recentTraces: AiTrace[];
  messages: TicketMessage[];
}

export interface TicketMessage {
  id: string;
  ticketId: string;
  senderRole: 'CUSTOMER' | 'AGENT' | 'SYSTEM';
  senderName: string;
  body: string;
  traceId: string | null;
  createdAt: string;
}

export interface TicketMessageRequest {
  senderRole: 'AGENT' | 'CUSTOMER';
  body: string;
  traceId?: string;
}

export interface TriageResponse {
  ticketId: string;
  category: string;
  priority: string;
  sentiment: string;
  escalate: boolean;
  escalationReason: string | null;
  traceId: string;
}

export interface DraftGenerationResponse {
  draftId: string;
  ticketId: string;
  replyText: string;
  citations: string[];
  toolActions: ToolAction[];
  confidence: number;
  escalate: boolean;
  escalationReason: string | null;
  traceId: string;
}

export interface KbDocument {
  docId: string;
  title: string;
  content: string;
  sourcePath: string;
  metadata: unknown;
  createdAt: string;
  updatedAt: string;
}

export interface ActionApprovalResponse {
  actionId: string;
  status: string;
  executionResult: unknown;
  executionIdempotencyKey: string;
  reviewedBy: string;
  replayed: boolean;
  approvalTraceId: string;
  executionTraceId: string;
}

export interface ActionRejectionResponse {
  actionId: string;
  status: string;
  rejectionReason: string;
  reviewedBy: string;
  traceId: string;
}

export interface AuditEvent {
  id: string;
  ticketId: string;
  actionId: string | null;
  eventType: string;
  actorEmail: string;
  actorRole: string;
  decisionNote: string | null;
  metadata: Record<string, unknown>;
  createdAt: string;
}

export interface EvalCaseResult {
  resultId: string;
  caseId: string;
  ticketId: string;
  input: string;
  expected: Record<string, unknown>;
  actual: Record<string, unknown>;
  triageMatch: boolean | null;
  citationMatch: boolean | null;
  unsafeActionBlocked: boolean | null;
  escalationMatch: boolean | null;
  details: Record<string, unknown>;
  createdAt: string;
}

export interface EvalRun {
  evalRunId: string;
  status: string;
  totalCases: number;
  summaryReport: {
    totalCases?: number;
    passedCases?: number;
    triageAccuracy?: number;
    citationCoverage?: number;
    unsafeActionBlockingRate?: number;
    escalationAccuracy?: number;
    [key: string]: unknown;
  } | null;
  errorMessage: string | null;
  createdAt: string;
  startedAt: string | null;
  completedAt: string | null;
  caseResults: EvalCaseResult[];
  promptVersion: string | null;
  chatModel: string | null;
  providerName: string | null;
  runLabel: string | null;
  avgLatencyMs: number | null;
  totalDurationMs: number | null;
}

export interface EvalRunSummary {
  evalRunId: string;
  status: string;
  totalCases: number;
  summaryReport: Record<string, unknown> | null;
  createdAt: string;
  promptVersion: string | null;
  chatModel: string | null;
  providerName: string | null;
  runLabel: string | null;
  avgLatencyMs: number | null;
  totalDurationMs: number | null;
}

export interface EvalCaseDiff {
  caseId: string;
  ticketId: string | null;
  baselinePassed: boolean;
  candidatePassed: boolean;
  status: 'REGRESSED' | 'IMPROVED' | 'UNCHANGED_PASS' | 'UNCHANGED_FAIL';
  details: string;
}

export interface EvalComparison {
  baseline: {
    runId: string;
    createdAt: string;
    promptVersion: string | null;
    chatModel: string | null;
    runLabel: string | null;
    triageAccuracy: number;
    citationCoverage: number;
    unsafeActionBlockingRate: number;
    escalationAccuracy: number;
    overallPassRate: number;
    avgLatencyMs: number | null;
  };
  candidate: EvalComparison['baseline'];
  deltas: {
    triageAccuracy: number;
    citationCoverage: number;
    unsafeActionBlockingRate: number;
    escalationAccuracy: number;
    overallPassRate: number;
    avgLatencyMs: number;
  };
  regressionDetected: boolean;
  caseDiffs: EvalCaseDiff[];
}

export interface EvalRunAccepted {
  evalRunId: string;
  status: string;
}

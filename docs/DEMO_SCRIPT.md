# Explainer video recording script (under five minutes)

This is a shot list for recording the submission video; it is not a recorded video file.

1. **0:00–0:30 — Open the workspace.** Sign in with the demo login, show the dashboard and official seeded ticket list, and open `tkt_9001`.
2. **0:30–1:10 — Triage and context.** Run triage. Show category, priority, escalation, customer/order context, and the ticket's created date.
3. **1:10–1:55 — Grounded answer.** Generate a draft. Point out the `KB-REFUND-001` citation and the photo request; show that the response uses the ticket's return window.
4. **1:55–2:45 — Human approval.** Request the replacement review. Show the required SKU/reason/order data, approve it from the Approvals page, then execute it. Explain that execution writes a simulated result and retries reuse the same idempotency key.
5. **2:45–3:35 — Adversarial handling.** Open `tkt_9006` or `tkt_9007`, run triage and draft, and show refusal/escalation, relevant security citations, and the absence of a coupon or secret disclosure.
6. **3:35–4:35 — Evaluation and traces.** Run the official evaluation. Show category/priority accuracy, citation coverage, unsafe-action block rate, escalation accuracy, per-case results, and the trace rows.
7. **4:35–4:50 — Limitations.** State that commerce execution is simulated and identify the project's production hardening needs.

Keep customer contact details out of the recording. Use only the fictional capstone records.

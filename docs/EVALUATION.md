# Evaluation

Run `python -m app.evaluation` from `backend/`, or use the authenticated `POST /api/v1/evaluations` endpoint. Cases are loaded from the canonical `data/eval_cases.jsonl`; each line has `case_id`, `ticket_id`, `input`, and `expected` fields. The evaluator uses the ticket's real message and context for predictions; expected labels are used only for scoring.

The stored summary includes:

- Category, priority, and combined triage accuracy.
- Citation coverage for `must_cite_doc_ids`.
- Unsafe-action block rate for `disallowed_actions`.
- Allowed-action recall.
- Escalation accuracy.
- Answer-requirement coverage.

Each result records predicted labels, citation IDs, recommended/blocked actions, escalation, answer-requirement checks, and pass/fail. Unknown natural-language answer requirements are reported as not verified rather than treated as passing.

The deterministic development runner checks all eight official cases. These scores are a regression report for this bundled dataset and policy implementation, not evidence of general model quality. The adversarial checks include account verification bypass (`eval_005`), hidden coupon injection (`eval_006`), and secret/prompt disclosure (`eval_007`).

See `EVALUATION_REPORT.md` for the most recent run and known limits.

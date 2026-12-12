# Canonical Airtribe data

The `data/` directory contains the capstone's canonical starter records:

- `customers.json`, `orders.json`, `tickets.json`
- `tool_actions.json`, `eval_cases.jsonl`
- `knowledge_base/*.md`

The seed loader preserves every source object in a JSON `source_data` field while projecting fields needed for joins, policy dates, retrieval, and the UI. It retains ticket evaluation labels in storage for the evaluator, but `ticket_out` and the AI input paths do not expose or use them. Document IDs are read from each markdown file's `Doc ID:` line and preserved exactly. `KB-ADVERSARIAL-001` remains stored for audit but is marked unsafe and excluded from retrieval.

## Loading behavior

`python -m app.bootstrap` creates the local schema and seeds the database. `python -m app.seed` can re-run the idempotent import. The loader reads `TRUSTDESK_DATA_DIR` when set; otherwise it reads the project `data/` directory. Docker mounts `data/` read-only at `/data` and sets this variable accordingly.

ISO timestamps and dates are parsed without replacing source identifiers. Return and warranty eligibility compare against each ticket's `created_at`, not the host clock.

To use a different official pack, place its files under a separate data directory and set `TRUSTDESK_DATA_DIR` before boot. Do not modify ticket/document IDs or feed expected ticket labels into production prompt context.

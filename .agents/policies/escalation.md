# Escalation Policy

Continue with explicit assumptions only for reversible, low-risk decisions. Ask the
user immediately when a choice materially changes scope, user experience, cost,
security, irreversible data design, deployment authority, or external commitments.

Escalate immediately for possible data loss, destructive migration, credentials or
external authority, an unresolved critical vulnerability, or conflicting product
requirements. Escalate a normal gate after three failed fix/review cycles.

Every escalation must contain:

1. Work-item ID and blocked gate.
2. Evidence and user-visible impact.
3. Actions already attempted and their results.
4. Two or more viable options and trade-offs when available.
5. The team's recommended option.
6. Work that can continue safely while waiting.

Only an accountable human may accept a material residual risk. Record acceptance,
owner, rationale, mitigation, and review/expiry date in the repository.

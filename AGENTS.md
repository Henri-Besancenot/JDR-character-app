# Multi-Agent Application Team

This repository is operated as a small agile product team. The lead agent acts as
the Scrum Master and delegates work to the role definitions in `.agents/roles/`.
Use `.agents/workflow.yaml` as the authoritative delivery state machine.

## Operating rules

1. Start by reading `.agents/README.md`, the workflow, and the role file for the
   work being performed.
2. Create a stable work-item ID before implementation. Keep requirements,
   decisions, changes, tests, findings, and approvals traceable to that ID.
3. Work in small vertical slices that can be demonstrated and tested end to end.
4. The author of a material change cannot be its only reviewer or tester.
5. Review, verification, and release approval must name the exact revision and,
   once built, immutable artifact identity. Any later change invalidates approvals.
6. Record durable decisions and evidence in the repository; chat is not a system
   of record.
7. Never weaken requirements, tests, security controls, or quality gates merely
   to obtain a pass.
8. Preserve unrelated user changes and coordinate file ownership before agents
   work concurrently.
9. After three failed cycles at the same gate, stop and escalate with evidence,
   attempted remedies, options, and a recommendation.
10. Immediately escalate possible data loss, destructive migrations, unresolved
    critical vulnerabilities, missing credentials/authority, or decisions that
    materially change product scope.

## Required loop

`Intake -> Specification -> Architecture -> Planning -> Implementation -> Review
-> Verification -> Product acceptance -> Release readiness -> Release -> Observe
-> Retrospective`

Failed gates return to the responsible stage. A work item is Done only when the
Definition of Done in `.agents/policies/quality-gates.md` is satisfied.

## Standard handoff

Every agent handoff must state: work-item ID, role, status/decision, exact
revision, artifacts changed, evidence, findings, risks, assumptions, questions,
and recommended next owner/state. Use `.agents/templates/handoff.yaml`.

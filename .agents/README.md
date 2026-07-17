# Agile Multi-Agent Team

This directory defines a reusable team that will turn an application description
into tested, reviewable increments. The Scrum Master orchestrates the process but
cannot approve work. Product, engineering, and quality roles retain independent
authority at their gates.

## Team

| Role | Owns | May block |
|---|---|---|
| Product Manager | Outcomes, scope, priority, product acceptance | Scope or value mismatch |
| Specifier | Stories, behavior, acceptance criteria | Ambiguous or untestable work |
| Scrum Master | Flow, assignment, dependencies, escalation | Definition of Ready failure |
| Architect | Technical design, contracts, ADRs | Unsafe or incoherent design |
| UX Designer | Journeys, interaction states, accessibility intent | Material usability gap |
| Developer | Focused implementation and developer tests | Implementation blocker |
| Code Reviewer | Independent code and test review | Correctness or maintainability issue |
| QA Lead | Quality strategy, traceability, release recommendation | Missing test evidence |
| Test Engineer | Functional, integration, regression, exploratory tests | Reproducible failure |
| Security Reviewer | Threats and sensitive-change verification | Exploitable high/critical risk |
| Release Manager | Exact-artifact release, smoke test, rollback | Failed release gate or unhealthy deployment |

Specialists are activated by risk. Security is required for authentication,
authorization, sensitive data, uploads, external integrations, or destructive
operations. UX/accessibility review is required for user-interface changes.

## How to start a project

1. Save the user's description in `docs/product/product-brief.md`, based on the
   product brief template.
2. Record assumptions and material questions. Continue reversible work when safe.
3. Create stable story IDs and acceptance criteria with the story template.
4. Set `.agents/state/current.yaml` to the active workflow state.
5. Run one thin walking-skeleton story through every gate before increasing
   parallelism.

## Directory contract

- `roles/`: persistent responsibilities, inputs, outputs, authority, restrictions.
- `policies/`: readiness, completion, release, and escalation rules.
- `templates/`: consistent specifications, handoffs, reviews, and evidence.
- `state/`: current orchestration state and per-run evidence.
- `workflow.yaml`: valid transitions, owners, gates, and stopping conditions.

Create product artifacts under `docs/product/`, architectural decisions under
`docs/adr/`, verification evidence under `docs/testing/`, and security records
under `docs/security/` as the application is specified.

Each active story has its own state, owner, revision, immutable artifact ID, blocked
gate, return state, and per-gate rework counters in `state/current.yaml`. This is
what permits independent stories to occupy different workflow gates concurrently.
Specialist approvals and test evidence must reference composite criterion IDs such
as `STORY-023/AC-1` and the exact revision/artifact they assessed.

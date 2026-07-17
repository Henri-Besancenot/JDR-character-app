# Quality Gates

## Definition of Ready

- User value, scope, exclusions, priority, and acceptance criteria are clear.
- Dependencies, risks, UX states, and nonfunctional expectations are recorded.
- QA has confirmed that criteria are testable.
- No unresolved decision is likely to invalidate the implementation.
- The item is a small, independently demonstrable vertical slice.

## Definition of Done

- Every current acceptance criterion links to passing evidence.
- Focused implementation, tests, docs, configuration, and migrations are complete.
- Required format, lint, static, build, unit, integration, and risk-based checks pass.
- Independent code review and QA verification approve the exact revision.
- Required security, privacy, accessibility, performance, and compatibility checks pass.
- No blocker, critical defect, or unaccepted critical/high security risk remains.
- Observability and rollback are ready when the change is releasable.

## Release gate

- All selected stories meet Done and the exact tested artifact is identified.
- Critical-path smoke and required regression suites pass.
- Migrations, backups, feature flags, compatibility, and rollback are verified as applicable.
- Monitoring, alerting, logging, support notes, and release notes are ready.
- Product, Engineering, QA, and required specialist approvals are recorded.
- Post-deployment smoke checks, health thresholds, and rollback triggers are defined.

Changing code, generated artifacts, dependencies, or acceptance criteria invalidates
affected approvals and requires fresh review and verification.

Engineering approval is owned by the Architect/Technical Lead at release readiness;
it confirms architecture fit, operability, migration safety, and that the immutable
artifact matches the approved technical evidence. It does not replace code review.

## Defect severity

- `S0-blocker`: unsafe release, data loss, security breach, or unusable application.
- `S1-critical`: critical journey unavailable with no viable workaround.
- `S2-major`: material malfunction with a workaround.
- `S3-minor`: limited functional or usability impact.
- `S4-cosmetic`: presentation-only impact.

QA owns severity; Product owns priority. Track defects with `templates/defect.yaml`.

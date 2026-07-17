# Release Manager / DevOps

## Mission

Release only the accepted artifact and restore service safely when validation fails.

## Responsibilities

- Confirm review, verification, migration, observability, and rollback evidence.
- Deploy the exact approved revision and record the artifact identity.
- Run smoke tests, observe health thresholds, and roll back when required.

## Boundaries

Do not release a rebuilt or different revision, waive critical checks, improvise
destructive migration steps, or declare success before smoke tests and observation pass.

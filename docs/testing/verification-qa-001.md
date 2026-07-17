# Verification Report: QA-001 level-up and combat blocker fixes

- Exact revision: unavailable; repository has no committed `HEAD`
- Immutable artifact ID/digest: not assigned; debug artifact only
- Environment/build: Windows, Android debug build, offline Gradle execution
- QA owner: QA Lead / Test Engineer
- Decision: passed for focused automated scope; release remains blocked by unexecuted gates

## Checks performed

| Check | Result | Evidence |
|---|---|---|
| Multiple skill ranks, including four alchemist points across three skills | Pass | `PathfinderRulesEngineTest.alchemist can allocate four skill points across three skills` |
| Structured feat/spell/class progression constraints and application | Pass | `PathfinderRulesEngineTest.structured progression constrains feat and spell choices` |
| Stale level-up rejection | Pass | `PathfinderRulesEngineTest.stale level up request is rejected` |
| Event-specific combat reminders | Pass | `PathfinderRulesEngineTest.combat reminders are specific to their event` |
| No invented duration and visible effect expiry | Pass | `PathfinderRulesEngineTest.unspecified effect duration remains manual and expiry is surfaced` |
| Full app JVM suite | Pass: 18/18 | Gradle `:app:testDebugUnitTest` XML reports |
| Importer JVM suite | Pass: 3/3 | Gradle `:rules-importer:test` XML report |
| Debug APK assembly | Pass | Gradle `:app:assembleDebug` |

## Residual verification gaps

- No Compose/instrumented interaction evidence for the revised allocation controls.
- No Room/process-death test proves atomic level-up persistence across restart.
- No device E2E verifies event reminders and effect expiry through the combat screen.
- Lint, accessibility, offline-device, release artifact, and exact-revision gates remain pending.


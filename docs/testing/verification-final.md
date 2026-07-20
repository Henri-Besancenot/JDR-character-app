# Final verification

Date: 2026-07-17

## Verified artifact

- Artifact: `artifacts/pathfinder-companion-debug.apk`
- SHA-256: `0DD89906C986F613B1FD552741DB0785C0E2773A8972363FBB3ECD5E37F02795`
- Build type: Android debug APK

## Automated gate

The following clean, serialized, offline command passed from the repository root:

```text
gradle testDebugUnitTest :rules-importer:test lintDebug assembleDebug compileReleaseKotlin --offline --no-daemon --no-parallel --no-build-cache
```

Results:

- Android rules, recommendation, creation-requirements, HP, import-contract, and serialization tests: 24/24 passed.
- Pathfinder-Fr importer tests: 4/4 passed.
- Android lint: passed (warnings only for available dependency/SDK updates and deprecated directional icon aliases).
- Debug APK assembly: passed.
- Release Kotlin compilation: passed.
- `git diff --check`: passed.

## Review cycle

Independent product, engineering, and QA reviews were run. Their first/second-pass blockers drove the following fixes: immutable pack identity and pinning, semantic import validation, multi-pack backups, background parsing, persisted creation drafts, rule-driven level-up validation, event-specific combat reminders, explicit effect duration handling, source links, rename/note deletion/empty states, and structured Pathfinder-Fr page-family parsing.

The creation workflow was subsequently revised and reverified: mandatory ability rolling comes first; explainable class recommendations use primary and secondary abilities; class-aware race recommendations distinguish reinforcement, weakness mitigation, trade-offs, and manual review; the level-one hit-die roll is stored and used in HP; skills use structured class-skill metadata; and exact feat, spell, and grouped class/race/archetype choices are derived and validated from structured rule metadata.

## Residual manual verification

No Android emulator or physical device was available in this run. TalkBack, large-font layout, device process recreation, and full gesture/navigation journeys remain manual release checks. The app has no Internet permission and uses local Room storage plus user-initiated JSON import/export.

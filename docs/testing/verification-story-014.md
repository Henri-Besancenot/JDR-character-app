# Verification Report: STORY-014

- Exact revision: `working-tree-2026-07-20` based on `3a5d4e60385bc9217a1a1e40ae327552d74e503a`
- Immutable artifact ID/digest: APK SHA-256 `9A2F6279ABC7E503FE75D037EBAA569357CC9B714E09679A4E8307D7DC2A749F`; rule-pack SHA-256 `DC128E68F40F33ED9E8635FD61E84C7D0BEFAA515F71CD20A43E7FC7D8E8B643`
- Source snapshot: official Pathfinder-Fr Git export commit `344fc2f1ade4ee9ee84ae5642d6451702564b1fd`
- Environment/build: Windows, Android Studio JBR, Gradle offline debug build
- QA owner: independent QA agent
- Decision: passed for the automated and code-review scope; device UI checks remain residual

## Acceptance traceability

| Composite criterion ID | Test ID/type | Result | Evidence |
|---|---|---|---|
| STORY-014/AC-1 | Importer fixtures + generated-corpus audit | Pass | 1,763 feats; every feat whose text announces a condition/prerequisite has structured or `manual_review` prerequisites; HTTPS source retained |
| STORY-014/AC-2 | JSON contract + rules-engine unit tests | Pass | 1,743 spell detail records; class levels resolve to usable class IDs; Enquêteur aliases are covered; six Sahir-afiyun entries are retained as a feat-gated special list rather than a false class |
| STORY-014/AC-3 | JSON contract + rules-engine unit tests | Pass | 25 detail skills all contain ability/training metadata; fixed class/race skills resolve to IDs; variable or inherited class-skill rules retain an explicit conditional effect |
| STORY-014/AC-4 | Navigation/detail-screen code review + debug assembly | Pass in reviewed code | Internal rule route renders description, prerequisites, effects and relations; Pathfinder-Fr reference is last; device visual check remains manual |
| STORY-014/AC-5 | Importer URL-scope and bounded-depth tests | Pass | Exact HTTPS host/path allowlist, redirect validation, page cap and explicit maximum-depth warning |

## Regression and specialist checks

| Check | Required because | Result | Evidence |
|---|---|---|---|
| Importer unit tests | Parser and crawl behavior changed | Pass: 12/12 | `:rules-importer:test --offline --rerun-tasks` |
| App unit tests | Pack contract and rule engine changed | Pass: 28/28 | `:app:testDebugUnitTest --offline --rerun-tasks` |
| Android debug assembly | Asset and Compose/navigation changed | Pass | `:app:assembleDebug --offline --rerun-tasks` |
| Pack integrity | Large generated asset is shipped | Pass | Contract digest validates; embedded APK asset hash exactly matches the source asset hash |
| Whitespace review | Broad working-tree change | Pass | `git diff --check` |

The exact combined command was:

```text
gradlew.bat :rules-importer:test :app:testDebugUnitTest :app:assembleDebug --offline --no-daemon --no-parallel --no-build-cache --rerun-tasks
```

## Defects, flaky tests, and residual risks

- No failing or flaky automated test was observed.
- Pathfinder-Fr markup can evolve; imports remain reproducible from a pinned Git snapshot and ambiguous feat conditions remain visible as manual review instead of being guessed.
- No emulator or physical device was available. The rule-detail layout, TalkBack behavior, large fonts and external-browser handoff require a manual device pass before a production release.
- Content redistribution remains subject to the Pathfinder-Fr/Paizo terms identified in STORY-014 and ADR-0003.

## Required specialist approvals

| Specialist | Exact revision | Artifact ID | Decision | Evidence |
|---|---|---|---|---|
| Independent reviewer | `working-tree-2026-07-20` | `9A2F6279…749F` | Approved | No blocking finding; exact asset/APK independently verified |
| Independent QA | `working-tree-2026-07-20` | `9A2F6279…749F` | Passed | Independent 40/40 rerun, byte-identical rebuild and acceptance audit |

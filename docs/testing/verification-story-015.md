# STORY-015 verification — 2026-07-20

## Delivered behavior

- Character creation lists only playable classes, ordered as base, additional, hybrid, then occult.
- The archetype choice follows the class choice, filters on the selected class, and keeps an explicit base-class option.
- Archetype class-skill additions and removals are reflected in selection, calculation, validation, and the saved sheet.
- Previous/confirm actions remain fixed below the scrolling creation content.
- Rule and choice cards use bounded title/description previews while retaining the detailed rule page.

## Automated verification

Command:

```text
gradlew.bat :rules-importer:test :app:testDebugUnitTest :app:assembleDebug --offline --no-daemon --no-parallel --no-build-cache --rerun-tasks
```

| Check | Result |
|---|---|
| Importer unit tests | Pass: 12/12 |
| App unit tests | Pass: 29/29 |
| Debug APK assembly | Pass |
| Corpus contract | Pass: 4,340 rules; groups 11/11/10/6; 302 compatible archetypes |
| Archetype skill regression | Pass: base + additions - removals |
| Embedded asset integrity | Pass: APK asset hash equals source asset hash |

## Independent verification

| Gate | Result |
|---|---|
| Independent code review | APPROVED after compatibility and skill-display corrections |
| Independent QA | PASS for STORY-015/AC-1 through AC-5 |

The QA combined automated contracts with Compose code inspection. A final visual smoke test on an
Android device remains recommended for extreme display sizes; no emulator/device was available in
this verification environment.

## Artifact

- APK: `artifacts/pathfinder-companion-class-flow-debug.apk`
- Size: 21,871,951 bytes
- APK SHA-256: `1F1B1DC2AF504EDA8AD07B508F23BB6094BEA6D9A13CCCF19025495BAF893A16`
- Rule-pack SHA-256: `8796E6846E4AD4875C99967493E8E98F173900DA2702E078F6D26EDA833A341F`

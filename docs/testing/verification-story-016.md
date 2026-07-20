# STORY-016 verification — 2026-07-20

## Defect and correction

The application imported the updated bundled corpus under a new digest but kept the previous
`pathfinder-fr-complet` digest active. Guided creation therefore observed rules without the new
`classGroup` metadata and displayed “Classes introuvables”.

Initialization now activates the current bundled digest when the active selection is the starter
or an older digest of the official bundled pack. Pack rows are only upserted under their digest;
older rows and character references are not deleted. A custom pack with another ID remains active.
Malformed persisted identities also fall back safely instead of terminating the eager active-pack
Flow before initialization can repair the setting.

## Verification

Command:

```text
gradlew.bat :app:testDebugUnitTest :app:assembleDebug --offline --no-daemon --no-parallel --no-build-cache --rerun-tasks
```

| Check | Result |
|---|---|
| App unit tests | Pass: 33/33 |
| Bundled-pack migration tests | Pass: 4/4 |
| Debug APK assembly | Pass |
| Playable-class corpus contract | Pass: 38 classes; groups 11/11/10/6 |
| Independent code review | APPROVED |
| Independent QA | PASS: STORY-016/AC-1 through AC-4 |
| Embedded corpus integrity | Pass |

AC-2 non-deletion is covered by the storage-key design and independent code inspection; no Android
device was available for a Room persistence migration test or installation smoke test.

## Artifact

- APK: `artifacts/pathfinder-companion-pack-migration-debug.apk`
- Size: 21,871,951 bytes
- APK SHA-256: `C0BB028E78075469E31A4AD3BCAD0438B041A382AF6F0F8293C2BF9C1EA76AE5`
- Embedded asset SHA-256: `8796E6846E4AD4875C99967493E8E98F173900DA2702E078F6D26EDA833A341F`

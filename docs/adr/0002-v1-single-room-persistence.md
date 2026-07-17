# ADR 0002: Single Room database with logical pack isolation for version one

- Status: Accepted for version one
- Date: 2026-07-17
- Work item: ENG-002
- Supersedes: ADR 0001 only where it requires separate character and rules Room databases

## Context

ADR 0001 proposed separate Room databases for mutable character data and imported
rules. The first implementation is a compact offline application with one process,
one repository, no background rule updater, and a small team delivering a walking
skeleton. Two physical databases add cross-database coordination, backup, and test
complexity before those operational boundaries provide measurable value.

Version one also persists aggregate character and rule payloads as versioned JSON
inside indexed Room rows. This keeps the Kotlin Serialization transfer contract
and stored aggregate representation aligned while the Pathfinder domain model is
still being expanded.

The important safety property is not the number of files: imported rules must be
immutable, existing characters must retain their exact rule interpretation, and a
failed import must not damage either user data or the active pack.

## Decision

Use one Room database for version one, with character, rule, and settings tables.
Retain logical isolation as follows:

- A rule pack is identified by `(packId, packVersion, contentSha256)`.
- The derived storage key contains all three fields. Rule rows are keyed and
  queried by that immutable key; importing another version or digest never clears
  or overwrites an older identity.
- Each character persists the same complete pack reference. Calculations and
  character screens resolve rules using that reference, not merely the globally
  active pack.
- The active-pack setting controls browsing and new-character defaults only.
- Rule-pack and backup imports are fully decoded and semantically validated before
  a Room transaction changes state. The transaction installs immutable rows,
  imports characters, and changes the active reference atomically.
- A backup may contain several complete rule-pack envelopes so characters pinned
  to different packs remain restorable. Character-only imports require every
  referenced immutable pack to be installed already.

JSON payload columns are allowed for version-one aggregates, but identity,
category, name, source URL, pack key, and timestamps needed for isolation and
listing remain first-class columns. JSON is never queried as an unvalidated
source of pack identity.

## Consequences

### Positive

- Imports and user-data changes share one transactional boundary.
- Backup and restore do not require coordinating multiple database files.
- Immutable pack identity prevents silent reinterpretation while keeping the
  implementation small enough for the initial offline release.
- Domain and transfer schemas can evolve together during early Pathfinder rule
  coverage work.

### Costs and controls

- Rules and characters share a database failure and migration domain. Every Room
  migration therefore requires representative character and multi-pack fixtures.
- JSON payloads limit relational queries. Search/list columns must remain
  normalized, and data that needs filtering or integrity constraints must be
  promoted to columns/tables rather than parsed in UI code.
- Database size may grow because referenced historical packs are retained. Pack
  cleanup must prove that no character or backup draft references the immutable
  key before deletion.

## Revisit triggers

Split into physical databases when any of the following becomes true:

- rule packs are updated by a background or independently deployed component;
- pack size or migration duration materially affects character availability;
- rules need independent encryption, distribution, or lifecycle controls;
- relational querying can no longer be served by indexed metadata plus bounded
  decoded aggregates; or
- failure testing shows the shared database prevents an acceptable recovery path.

Until then, logical immutability, semantic validation, transactional import, and
exact pack resolution are release gates.

# ADR 0003 — Versioned Pathfinder-Fr corpus and bounded web fallback

## Status

Accepted for STORY-014 on 2026-07-20.

## Context

The live wiki exposes feats and spells through multi-level indexes, conditions as
sections of one physical page, and many cross-links that do not inherit the type
of the page that links to them. A generic recursive spider therefore both misses
records and assigns incorrect categories. The corporate runtime also cannot
reliably validate the live wiki TLS chain.

Pathfinder-Fr publishes and recommends a Git repository containing the complete
raw wiki, updated independently of this application. It also explicitly provides
the data for reuse under the source licences and requires attribution.

## Decision

- The reproducible full build consumes a pinned shallow clone of
  `pathfinder-fr/pf1-screwturnwiki` and classifies pages using their versioned
  category metadata.
- The HTTP manifest importer remains a focused fallback. It accepts only
  Pathfinder-RPG HTTPS pages and enforces depth and page-count bounds.
- Unsupported or partially understood prerequisites remain `manual_review` and
  are never treated as automatically eligible.
- Rule records retain detailed local prose and the exact Pathfinder-Fr HTTPS page.
  The app opens an internal rule fiche first; the external reference is the last
  section of that fiche.
- The generated JSON stays within the existing v1 rule-pack contract and is
  validated before it becomes the active bundled pack.

## Consequences

The import is reproducible and independent from live navigation markup. Updating
the content requires refreshing the external Git clone and regenerating the pack.
The 13.45 MB generated pack increases APK size and first-run database seeding
work. Redistribution must continue to display Pathfinder-Fr attribution and
respect OGL, Pathfinder community-use, and translation terms.

# Pathfinder-Fr rules importer

This JVM module converts an explicit manifest of Pathfinder-Fr pages into a
versioned JSON rule pack while preserving every original URL.

```powershell
./gradlew :rules-importer:run --args="manifests/starter.json ../build/pathfinder-fr-rules.json"
```

For a complete, reproducible offline import, use the Git export recommended by
Pathfinder-Fr:

```powershell
git clone --depth 1 https://gitlab.com/pathfinder-fr/pf1-screwturnwiki.git build/pathfinder-fr-wiki
./gradlew :rules-importer:run --args="--wiki-dir ../build/pathfinder-fr-wiki ../build/pathfinder-fr-complete.json"
```

The local mode classifies the versioned page metadata instead of guessing from
navigation links. It currently emits races, classes, feats, spells, skills, and
the individual sections of the conditions page. The HTTP manifest mode remains
available for focused imports and is bounded by `crawlDepth` (1 to 4) and
`maxPages` (up to 100,000).

The importer has page-family parsers for races, classes, skills, spells, weapons,
armor, equipment, and class progression. It normalizes calculation-ready fields
(for example hit dice, BAB, saves, spell levels, armor modifiers, damage, price,
and weight) and recognizes common ability/BAB/level prerequisites. Ambiguous
free-text prerequisites remain explicitly tagged `manual_review`; the app never
silently treats them as validated mechanics. Review Pathfinder-Fr/Paizo reuse
terms before redistributing generated packs; the importer is intended for
controlled local use.

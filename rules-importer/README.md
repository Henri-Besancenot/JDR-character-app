# Pathfinder-Fr rules importer

This JVM module converts an explicit manifest of Pathfinder-Fr pages into a
versioned JSON rule pack while preserving every original URL.

```powershell
./gradlew :rules-importer:run --args="rules-importer/manifests/starter.json build/pathfinder-fr-rules.json"
```

The importer has page-family parsers for races, classes, skills, spells, weapons,
armor, equipment, and class progression. It normalizes calculation-ready fields
(for example hit dice, BAB, saves, spell levels, armor modifiers, damage, price,
and weight) and recognizes common ability/BAB/level prerequisites. Ambiguous
free-text prerequisites remain explicitly tagged `manual_review`; the app never
silently treats them as validated mechanics. Review Pathfinder-Fr/Paizo reuse
terms before redistributing generated packs; the importer is intended for
controlled local use.

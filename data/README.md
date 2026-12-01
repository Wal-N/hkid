# Shared reference data

This directory contains the shared reference data used by every implementation
of HKID Utilities.

- `defined-prefixes.json` stores HKID prefix descriptions and date ranges.
- `hkid-symbols.json` stores a smart-card symbol table.
- `card-generation.json` stores the inclusive default age range and birthplace
  weights used by the card generators.
- `chinese-name-seed.csv` stores the starter data used by name generation. Its
  `sexAssociation` field is `MALE`, `FEMALE`, or `UNISEX`. Surname rows use
  `UNISEX` because surnames are shared.

The prefix and symbol tables are non-authoritative and are best treated as
internet folklore rather than verified documentation. Their contents may be
incomplete, outdated, or wrong. You may edit either file and rebuild the library
with your own values.

The structured documents carry a `schemaVersion`; their enum names, category
names, and `zh-Hant` locale key are stable machine keys. The CSV is reserved for
the genuinely tabular name seed. Language implementations should strictly
validate the schema and every entry while loading or embedding the data, so
custom versions must retain the required schema and fields. When a male or
female name is requested, implementations may select matching or `UNISEX`
given-name entries. `UNISEX` maps to support for both card sex values rather
than to a third public enum value. Classification describes a generation
tendency, not an intrinsic property of a real person's name. Validation rules
and domain behaviour remain in code rather than in these files.

## Customising card generation defaults

To customise card generation defaults, edit `card-generation.json` and rebuild.
`defaultAgeRange.min` and `defaultAgeRange.max` must satisfy
`11 <= min <= max <= 100`. Each integer age in the range is equally likely.
`birthplaceWeights` uses the four birthplace symbol IDs from `hkid-symbols.json`.
Each weight must be a nonnegative integer and their sum must be between 1 and
2,147,483,647. The bundled weights are all-ages resident counts from Hong Kong's
2021 Population Census. `BORN_ELSEWHERE` combines 17,761 residents born in
Taiwan and 624,374 born in all other places outside Hong Kong, mainland China
and Macao.

Some Java tests assert the shipped age range and exact census weights. To build
a JAR with your own settings, skip the tests for that packaging run. Run this
command from the repository root on macOS or Linux.

```sh
bash ./java/mvnw -f java/pom.xml -DskipTests package
```

Use this command from the repository root in Windows PowerShell.

```powershell
.\java\mvnw.cmd -f java/pom.xml -DskipTests package
```

## Prefix date periods

Date periods use an inclusive `start` and an exclusive `endExclusive`; a null
`endExclusive` represents an open-ended period. A first-issue month overlaps a
period when at least one day in that calendar month falls inside the period.
When a source identifies only the month of a transition, the data expands the
uncertain boundary to the whole month: a start uses the first day of that month,
and an end uses the first day of the following month. Descriptions retain the
source's original precision. This lets month-based lookups return every prefix
that may apply without inventing an exact transition date.

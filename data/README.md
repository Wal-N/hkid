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

The prefix and symbol tables are non-authoritative reference data. The prefix
table combines documented transitions with historical estimates. Sources for
the date checks appear below. You may edit either file and rebuild the library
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

The Java, Rust and Python test suites include assertions against the shipped
defaults (exact 2021 census weights in Java and Rust, mixed Hong Kong and
non-Hong Kong birthplace sampling in Java and Rust, and ages 11 through 85 in
Java and Python). To package a customised Java JAR, run the command for your
platform from the repository root. Maven's `-DskipTests` skips all Java tests
for that packaging run.

macOS or Linux

```sh
bash ./java/mvnw -f java/pom.xml -DskipTests package
```

Windows PowerShell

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

The optional `birthDateEndExclusive` is the first date of birth that warrants
review for that exact prefix. When the field is absent, the check uses the
period's `endExclusive`. An open or missing period without an explicit cutoff
provides no upper bound. Births before the start of a series can be consistent
with later registration. A birth-date cutoff applies only to the advisory
check. Generation and first-registration lookups use `period`.

When editing the table, supply an explicit cutoff as an ISO date string. For
a finite period, the cutoff must be on or after `period.endExclusive` so that
an allocation allowed by the generator can also pass the birth-date check.
For an open-ended period, omit the cutoff. When `period` is null, a documented
end of allocation can supply a cutoff for the birth-date check alone.

- The district allocation scheme ended on 28 March 1983. The department names
  `A`, `B`, `C`, `D`, `E`, `G`, `H`, `XA`, `XB` and `XC` as examples. The
  birth-date check uses the changeover as a conservative upper bound for these
  series. The earlier first-issue estimates for `A`, `B` and `E` are less certain.
  Other two-letter series need individual evidence for a cutoff.
  [Immigration Department reply on prefix allocation](https://accessinfo.hk/request/guan_yu_xiang_gang_shen_fen_zhen_2)
- For `Z`, `Y`, `S` and `N`, the transitions refer to the date the birth was
  registered. The same reply gives the start dates of the ordinary first-issue
  series `K`, `P`, `R`, `M` and `F`. Where only the transition is documented,
  the table uses the start of the successor series as the preceding cutoff.
  [Immigration Department reply on prefix allocation](https://accessinfo.hk/request/guan_yu_xiang_gang_shen_fen_zhen_2)
- The Immigration Department's report for 2011 records 30 July as the last
  day of new `R` allocations and 1 August as the first day for `M`. The table
  therefore leaves 31 July 2011 outside both allocation periods.
  [Immigration Department Annual Report 2011](https://www.immd.gov.hk/publications/a_report_2011/en/ch3/index.html)
- The `F` series closed on 27 July 2026, when the department reactivated `L`
  after its earlier use before 23 June 2003.
  [Immigration Department reply on the F-to-L transition](https://accessinfo.hk/request/guan_yu_xiang_gang_shen_fen_zhen)
- The department withdrew `T` on 1 July 1997. The arrangement under which
  children retained their `V` travel-document number for their future HKID
  ended on 1 September 2003. Newly registered workers covered by the `W` scheme
  began receiving `WX` on 2 January 2009. These transitions supply birth-date
  cutoffs for `T`, `V` and the single-letter `W`.
  [Immigration Department reply on the T series](https://accessinfo.hk/request/you_guan_xiang_gang_shen_fen_zhe_2)
  · [2017 Immigration Department reply on V numbers](https://accessinfo.hk/request/suo_qu_pi_lu_ji_lu_nei_zai_lie_d)
  · [W-to-WX announcement](https://www.info.gov.hk/gia/general/200812/31/P200812310153.htm)

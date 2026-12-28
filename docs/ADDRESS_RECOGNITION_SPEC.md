# AlamatScan: Indonesian Administrative Address Recognition

## Purpose

AlamatScan is an offline Android OCR application focused on extracting and identifying Indonesian address information from printed addresses.

The primary goal is **reliable administrative-location identification**, especially the **Kecamatan (district)**. It is not enough to transcribe every character in a street address if the administrative location cannot be identified.

## Example input

Administrative address (often printed as a separate line):

```text
Lampung/Bandar Lampung/Tanjungkarang Timur
```

Street address:

```text
JL SADEWO BAWAH NO. 42 LK II RT/RW 008 KEL. SAWAH LAMA
```

Expected administrative interpretation:

- Province: Lampung
- City/Regency: Kota Bandar Lampung
- Kecamatan: Tanjungkarang Timur
- Kelurahan/Desa: Sawah Lama

Other address details to extract when legible:

- Street: Jl. Sadewo Bawah
- House number: 42
- Locality detail: LK II
- RT/RW: RT 008 (RW not specified in this example)

The administrative line is the primary target. Street-level details are useful, but secondary to correctly identifying the administrative location.

## Recognition priorities

1. **Kecamatan** — highest-priority administrative field.
2. **Kabupaten/Kota** — essential context for resolving Kecamatan names.
3. **Provinsi** — essential context for resolving Kabupaten/Kota.
4. **Kelurahan/Desa** — useful for more precise identification and validation.
5. **Postal code** — an important independent clue for identifying possible Kecamatan/village matches.
6. Street name and house number.
7. RT/RW, lingkungan (LK), dusun and other local address details.

The administrative hierarchy is:

`Provinsi → Kabupaten/Kota → Kecamatan → Desa/Kelurahan`

## Two complementary ways to identify Kecamatan

### 1. Administrative-name matching

Recognize place names in the OCR text and match them against the offline Indonesian administrative-region database.

For example:

`Tanjungkarang Timur`

Resolve the candidate against its parent Kabupaten/Kota and Provinsi. Do not assume a district name is globally unique.

### 2. Postal-code lookup

Recognize the postal code and look it up in the offline database.

A postal code may identify one or more possible villages and their parent Kecamatan, Kabupaten/Kota and Provinsi. Postal codes are not guaranteed to map uniquely to one village or Kecamatan; preserve all valid candidates when the source data indicates ambiguity.

### Combine and validate evidence

Use both name matching and postal-code lookup as complementary evidence:

- If the administrative names and postal-code-derived hierarchy agree, confidence in the result increases.
- If they disagree, flag the conflict for review. Do not silently choose one result or rewrite the OCR text.
- If only one source of evidence is available, return the best supported candidate with an appropriate uncertainty indication.
- Validate parent-child relationships using the administrative hierarchy in the database.

## Processing concept

1. Capture an image from the camera or gallery.
2. Run OCR and retain the raw recognized text.
3. Detect candidate administrative names, postal codes and street-address components.
4. Match administrative names against the offline region database.
5. Look up recognized postal codes and retrieve all possible administrative candidates.
6. Reconcile the evidence and validate the hierarchy.
7. Present a structured address with confidence/ambiguity information for user review.

## Data integrity and user review

- Always preserve the original OCR text.
- Keep normalized or corrected values separate from raw OCR output.
- Never silently replace a recognized place name or postal code.
- Do not invent missing address components.
- Clearly identify uncertain or conflicting candidates so the user can verify them.
- Preserve the source database's actual relationships and postal-code coverage; do not assume postal codes are unique.

## Offline requirement

All administrative-name matching, postal-code lookup and hierarchy validation must work offline using the SQLite database bundled with AlamatScan. No network request should be required to identify an address.

## Design principle

**Make Kecamatan identification the central feature of AlamatScan's address intelligence.** Use Province and Kabupaten/Kota as hierarchical context, Kelurahan/Desa and postal codes as additional evidence, and retain street/house-number/RT/RW details as secondary extracted fields.


## OCR text normalization and variant matching

OCR output may contain harmless formatting differences or character-recognition errors. The matching engine must account for these differences without changing or discarding the original OCR result.

### Preserve separate representations

For every recognized value, retain:

- **Raw OCR text:** exactly what the OCR engine returned.
- **Normalized matching key:** a derived representation used only for searching and comparison.
- **Matched database value:** the canonical administrative name from the offline database.
- **Correction details:** the transformations and evidence that produced the match, including confidence/ambiguity information.

Never overwrite raw OCR text. A canonical database value may be shown as the suggested structured result, but uncertain corrections must be reviewable by the user.

### Spacing and capitalization variants

Administrative names must match regardless of capitalization and optional spaces between words. For matching purposes, standardize case and create a comparison key that ignores whitespace.

Examples:

| OCR text | Canonical database name | Matching result |
|---|---|---|
| `TANJUNG KARANG` | `Tanjungkarang` | Equivalent after spacing normalization |
| `tanjungkarang` | `Tanjungkarang` | Equivalent after case normalization |
| `TANJUNG KARANG TIMUR` | `Tanjungkarang Timur` | Equivalent after spacing normalization |
| `BANDARLAMPUNG` | `Bandar Lampung` | Equivalent after spacing normalization |

Whitespace-only differences should carry zero or negligible matching penalty. The app should display the canonical database spelling in the structured result while retaining the exact OCR spelling in the raw text.

Apply this matching behavior to Province, Kabupaten/Kota, Kecamatan and Desa/Kelurahan names.

### Character-confusion correction

OCR may confuse visually similar characters, for example:

- `9` read instead of `g`
- `0` instead of `O`
- `1` instead of `I` or `l`
- `5` instead of `S`
- `8` instead of `B`
- `rn` instead of `m`
- `vv` instead of `w`

These are candidate-generation rules, not unconditional global replacements. For example, `BAN9UN` may be considered as a candidate for `BANGUN` when matching an alphabetic name. However, a badly recognized form such as `Tan9karang` may involve omitted or merged characters, not merely a one-character `9` → `g` substitution. Use fuzzy matching against known names rather than assuming every error is a simple substitution.

### Context-sensitive safeguards

- Consider character-confusion alternatives primarily inside alphabetic tokens and administrative-name candidates.
- Preserve digits in postal codes, house numbers, RT/RW numbers and other numeric fields.
- Treat mixed alphanumeric tokens according to their field context; do not blindly convert their digits to letters.
- Keep token boundaries and OCR bounding-box information where available. Do not merge separate address fields merely to obtain a dictionary match.
- Do not apply a correction just because it produces a word; require supporting dictionary and/or address-hierarchy evidence.

### Matching and evidence rules

1. Normalize case and whitespace for administrative-name comparison.
2. Generate a bounded set of plausible character-confusion and OCR-error alternatives where appropriate.
3. Match candidates against the offline administrative database, using exact normalized matches before fuzzy matches.
4. Use a weighted edit-distance or equivalent scoring method: whitespace and capitalization differences should have no meaningful penalty; plausible OCR confusions should have a lower penalty than unrelated edits.
5. Use the administrative hierarchy (Province → Kabupaten/Kota → Kecamatan → Desa/Kelurahan) and postal-code candidates to rank and validate matches.
6. Prefer candidates supported by multiple independent clues. If evidence conflicts or multiple candidates remain plausible, show the alternatives and request user review rather than silently selecting one.
7. Record why a candidate was suggested, such as spacing normalization, a character-confusion alternative, fuzzy similarity, parent-region agreement or postal-code evidence.

The same rules apply when matching Kecamatan names, which remain the highest-priority field.

### Offline operation

Normalization, candidate generation, fuzzy matching and administrative-name lookup must work fully offline. Use the bundled SQLite region database as the source of canonical administrative names; do not require network access.

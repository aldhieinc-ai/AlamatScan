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

## Normalized output format

The final normalized address must use a consistent two-line format. When Kecamatan has been identified with sufficient evidence, the first line contains the canonical administrative hierarchy, and the second line contains the remaining address details.

### Required format

```text
Province/City-or-Regency/Kecamatan
Secondary address details
```

Example:

```text
Lampung/Bandar Lampung/Tanjungkarang Timur
JL SADEWO BAWAH NO. 42 LK II RT/RW 008 KEL. SAWAH LAMA
```

For this example, the first line represents:

- Province: Lampung
- City/Regency: Bandar Lampung (canonical administrative identity: Kota Bandar Lampung)
- Kecamatan: Tanjungkarang Timur

The second line preserves the other address details, including the street name, house number, LK/lingkungan, RT/RW and Kelurahan/Desa.

### Formatting rules

1. **First line — administrative hierarchy:** Use the canonical Province, City/Regency and Kecamatan names from the offline database, in that order, separated by forward slashes: `Province/City-or-Regency/Kecamatan`.
2. **Second line — secondary address:** Preserve the remaining recognized address details, such as street name, house number, LK/lingkungan, RT/RW and Kelurahan/Desa. Preserve the source wording and details as faithfully as possible; apply only supported normalization.
3. **Do not duplicate the hierarchy:** When Province, City/Regency or Kecamatan is represented on the first line, do not repeat those components on the second line. Kelurahan/Desa remains a secondary detail and should stay on the second line when present.
4. **Use canonical administrative names:** Resolve the first-line values through the offline database and validated parent-child relationships. The display form may omit administrative type prefixes such as `Kota` or `Kabupaten` when following the example format, but the underlying structured field must retain the correct administrative identity and type.
5. **Do not fabricate missing hierarchy:** If Kecamatan cannot be identified reliably, do not output a guessed Kecamatan or imply that the full hierarchy is confirmed. Include only the administrative components supported by the evidence and make the uncertainty clear to the user.
6. **Preserve secondary details:** Do not discard street names, house numbers, LK, RT/RW or Kelurahan/Desa merely because they are not part of the first-line hierarchy. Do not invent details that are absent from the OCR.
7. **Keep raw OCR separately:** This two-line result is the normalized display output. The original OCR text must remain available unchanged, and suggested corrections must remain traceable and reviewable.

The primary output objective is to identify Kecamatan and express its confirmed Province and City/Regency context on the first line, while keeping the rest of the address intact on the second line.

## Phone-number detection and normalization

AlamatScan must detect and normalize phone numbers separately from address components. Indonesian phone numbers may be written with a domestic leading zero, an international country code with or without a plus sign, or visual separators. Phone-number processing must be context-aware so that house numbers, postal codes, RT/RW values and other numeric address fields are not misclassified or modified.

### Detect phone-number candidates before correcting OCR

The app must identify a likely phone-number candidate before applying phone-specific OCR character corrections. Use multiple signals together:

- **Explicit labels:** `HP`, `No. HP`, `Handphone`, `WA`, `WhatsApp`, `Telp`, `Telepon` or equivalent contact labels. A nearby explicit label is a very strong signal.
- **Indonesian dialing prefixes:** candidates beginning with `08`, `62` or `+62` are strong signals, but are not proof by themselves.
- **Number-like structure:** a sufficiently long sequence of digits, possibly separated by spaces, hyphens or parentheses.
- **Contact context:** nearby words such as `Contact`, `WhatsApp` or `Telepon`.
- **OCR evidence and layout:** token confidence, bounding boxes, line grouping and visual continuity may help identify a number split across OCR tokens or lines.

Do not classify a token as a phone number based on digit count alone. A number that lacks a recognizable phone prefix or contact context must remain an uncertain numeric candidate rather than being automatically treated as a phone number. Support Indonesian mobile numbers and landlines; do not assume all Indonesian phone numbers begin with `08`.

### Preserve raw and candidate representations

For each candidate, retain:

- **Raw OCR text:** exactly as recognized, including separators and any confused characters.
- **Candidate digits:** a derived sequence after removing permitted visual separators and, where justified, resolving OCR ambiguities.
- **Normalized number:** the canonical international representation when it can be validated.
- **Correction provenance:** each character substitution, prefix transformation and validation result.
- **Confidence and alternatives:** the evidence supporting the candidate and any competing interpretations.

Never overwrite the raw OCR text or silently claim that an inferred correction is the actual subscriber's number.

### Context-specific OCR character alternatives

Only after a token has been identified as a likely phone-number candidate, generate bounded alternatives for common OCR confusions:

| OCR character | Possible digit |
|---|---|
| `O`, `o` | `0` |
| `I`, `l`, `|` | `1` |
| `g`, `q` | `9` |
| `S`, `s` | `5` |
| `B` | `8` |
| `Z` | `2` |

These are candidate substitutions, not unconditional replacements. In particular, consider `g` → `9` in a phone-number candidate, while address-name matching may consider the opposite confusion, `9` → `g`. Never apply either direction globally. Do not choose among multiple plausible corrected numbers without sufficient evidence; retain alternatives and request user verification.

### Formatting cleanup and Indonesian country-code normalization

For comparison, remove only recognized presentation separators such as spaces, hyphens and parentheses. Do not discard or invent digits.

When the number is established as an Indonesian number and its structure is valid:

- Domestic form beginning with `0`: replace only the initial `0` with `+62`. For example, `081234567890` becomes `+6281234567890`.
- International form beginning with `62` and no plus sign: add the leading plus. For example, `6281234567890` becomes `+6281234567890`.
- International form beginning with `+62`: retain the country code and normalize presentation separators.
- A number beginning with `8` alone must not automatically be assumed to be Indonesian; require supporting context and validation.
- Do not prepend `+62` to a number that already contains the country code.
- Keep extensions or separately recognized extension details separate from the main telephone number.

Use `+62` followed by the national significant number as the canonical display/storage form for validated Indonesian numbers. Preserve the original domestic or international presentation in the raw OCR field.

### Validation and safeguards

- Validate the resulting number against the applicable Indonesian numbering-plan rules, including plausible length and prefix/range structure. Use an authoritative numbering-plan reference when implementing detailed prefix validation; do not invent a complete prefix allowlist.
- A recognized prefix or plausible length alone does not prove that a number is assigned, active or reachable. The app must not claim subscriber validity.
- Do not transform numeric address fields such as postal codes, house numbers, RT/RW, building numbers or administrative codes.
- Use labels, nearby text, layout and token boundaries to distinguish phone numbers from other numeric fields.
- If a candidate is incomplete, has unresolved letters, fails structural validation or has multiple plausible OCR interpretations, preserve it as recognized and mark it for review rather than forcing normalization.
- Do not merge unrelated numeric tokens simply to create a phone-number match. Joining OCR fragments is allowed only when text order, spacing, line layout and other evidence support continuity.

### Candidate confidence and user review

Assign qualitative confidence based on combined evidence:

- **High:** an explicit phone/contact label is nearby and the candidate has a valid Indonesian number structure with no unresolved ambiguity.
- **Medium:** a recognizable Indonesian dialing prefix and plausible number structure are present, but there is no explicit phone label or some evidence is incomplete.
- **Low / needs review:** the candidate is based mainly on digit count, has OCR ambiguity, lacks reliable context or fails validation.

These confidence levels describe detection and formatting evidence only; they do not establish that the phone number belongs to a particular person or is active. Show alternatives for ambiguous corrections and let the user confirm the final number.

### Component separation and offline operation

Implement phone processing as separate responsibilities:

- `PhoneNumberDetector`: identifies likely phone-number candidates using labels, prefixes, token structure, OCR confidence and layout/context.
- `PhoneNumberNormalizer`: generates context-appropriate OCR alternatives, removes presentation separators, normalizes Indonesian country-code prefixes, validates structure and records correction provenance.

Phone detection, OCR candidate correction and normalization must work offline. Do not require a network lookup to normalize a number. Keep phone-number rules separate from administrative address matching and from general OCR text normalization.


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

## Shipping-label field extraction and contact-block association

AlamatScan's primary extraction result for a shipping label must contain four top-level information groups:

1. **Name**
2. **Contact**
3. **Main address**
4. **Second address**

The source label may place these groups in different orders and may use inconsistent wording or layout. Do not require a fixed document template.

### Main and second address

- **Main address:** the administrative hierarchy in the established normalized format: `Province/City-or-Regency/Kecamatan`.
- **Second address:** the remaining street-level and locality details, such as street, house/building number, village/kelurahan, RT/RW, postal code, LK/lingkungan, dusun, block, housing complex, landmark and other useful details.
- Do not duplicate Province, City/Regency or Kecamatan in the second address when they are already represented in the main address.
- Keep the existing two-line normalized address rules. Name and contact are separate top-level fields and must not be appended to either address line.
- Preserve useful unclassified address details instead of discarding them merely because they do not fit a predefined field.

Example source:

```text
Djintoel
6282298052193
Jawa Tengah/Kab. Tegal/Balapulang
Alamat Jl. Pisang, Desa Balapulang Wetan RT 06 RW 01 52464
```

Expected logical extraction (subject to database validation):

- Name: Djintoel
- Contact: raw `6282298052193`, normalized `+6282298052193` if structurally validated
- Main address: `Jawa Tengah/Kab. Tegal/Balapulang`
- Second address: `Jl. Pisang, Desa Balapulang Wetan RT 06 RW 01 52464`

### Name detection: use the phone number as an anchor

Personal names are unpredictable and must not be identified primarily through a personal-name dictionary or assumptions about name shape. The reliable layout constraint for the initial implementation is that a person's name is very near its associated phone number and is not separated from it by intervening words.

Use the following evidence, in descending priority:

1. **Explicit role prefix:** labels such as `PENERIMA` and `PENGIRIM` identify the recipient or sender role. Support common punctuation and spacing variants, for example `PENERIMA: Nama` and `PENGIRIM - Nama`.
2. **Phone-number anchor:** detect phone-number candidates first, then search for adjacent text in the same local contact block.
3. **Spatial proximity:** a name candidate may be immediately above, below, left or right of its associated phone number, or on the same OCR line. Use OCR bounding boxes and line grouping, not a fixed pixel distance, because image size and resolution vary.
4. **Text continuity:** the candidate must be directly adjacent or part of the same compact contact block. Do not cross intervening words or unrelated text blocks to find a name.
5. **Supporting evidence:** OCR confidence, alignment, font/line grouping and contact labels may help rank candidates. Do not require the text to match a known personal-name dictionary.

### Contact-block association rules

- Detect phone-number candidates before associating names.
- For each phone candidate, inspect text immediately above, below, left and right, plus text on the same line.
- Allow a name to occupy more than one adjacent line only when the lines form one visually continuous text block and no unrelated words intervene.
- Associate a nearby explicit `PENERIMA` or `PENGIRIM` label with the corresponding name/contact block and record the role as recipient or sender.
- If no role label is present, extract the name and contact but set the role to `unknown`; do not infer sender versus recipient from position alone.
- If multiple phone numbers and names occur, associate them using the closest supported spatial/contact-block relationship. Do not assume that all names belong to all phone numbers.
- If two or more name candidates are similarly close, the layout is unclear, or a candidate could instead be an address/detail line, retain the alternatives and request user review.
- Do not cross an intervening word or unrelated text block to associate a name with a phone number. If the name is not sufficiently near the phone number, leave the name unresolved rather than guessing.
- A phone number is an anchor for finding a nearby name; it is not proof that the nearby text is a person's name. Use the contact-block layout and explicit role labels as evidence.
- Preserve raw OCR text and bounding boxes for the name, role label and phone number. Store the selected association, confidence and reasons separately from the raw OCR.

### Suggested component responsibility

Implement a `ContactBlockDetector` that:

- consumes OCR text tokens/lines, bounding boxes and confidence values;
- uses detected phone-number candidates as spatial anchors;
- locates nearby name candidates without requiring a name dictionary;
- detects `PENERIMA` and `PENGIRIM` role prefixes;
- associates names, roles and phone numbers within compact contact blocks;
- records association evidence and ambiguity; and
- returns unresolved candidates for user review rather than forcing a match.

Keep `PhoneNumberDetector` and `PhoneNumberNormalizer` responsible for phone recognition and number normalization. `ContactBlockDetector` should consume their phone candidates and handle name/role association; these responsibilities must remain separate.

### Initial output model

Represent the extracted result as four top-level groups: `name`, `contacts`, `main_address` and `second_address`. Internally retain raw OCR, normalized values, source token/bounding-box references, confidence, correction provenance and ambiguity for each applicable field. Allow contact entries to carry a role of `sender`, `recipient` or `unknown`. The first implementation may focus on one primary recipient while keeping the data model capable of representing optional sender details and multiple contacts.

Never discard the original OCR or silently turn an uncertain name/role association into a confirmed value.


## V1 result-screen behavior

The result screen presents the original OCR and the normalized result together:

1. **Raw OCR output** appears first in a read-only text field. It preserves the original OCR text exactly and has one dedicated Copy button.
2. **Normalized output** appears below in one editable text field. It contains the four fields in this exact order, each on its own line:
   - Name
   - Contact
   - Main address
   - Second address
3. One Copy button copies the entire current normalized text field, including any manual edits.
4. Do not add separate copy buttons for the four normalized fields.
5. Editing the normalized output must never modify the raw OCR text.
6. Review warnings, such as an unidentified Kecamatan or disagreement between a place-name match and postal-code evidence, are displayed separately and are not inserted into copied address text.

## Candidate-based administrative resolution and conflict handling

Administrative resolution must be candidate-based. A region name is not a globally unique identity, and the resolver must never collapse same-named records from different parts of Indonesia into one entity.

### Typed administrative identities

Treat each database row as a distinct entity identified by its database ID and type. Preserve the database parent relationships:

`Province → Regency/City → Kecamatan → Village`

Every candidate must retain at least:
- database ID and region type (`province`, `regency/city`, `kecamatan` or `village`);
- canonical database name;
- parent ID and the complete parent hierarchy;
- the OCR source text and token/line/bounding-box reference that produced it;
- matching method (exact, spacing-normalized, OCR-confusion alternative, fuzzy, postal-code-derived, or explicit administrative label);
- match score/confidence and the evidence contributing to it.

Never merge two candidates merely because their names are identical. A Village candidate must never be treated as a Kecamatan candidate, even when their names are identical. Match each name against the correct region type and validate its parent-child relationships.

### Evidence priority: Kecamatan name before postal code

The explicit Kecamatan name is the primary evidence for identifying Kecamatan. Postal code is supporting evidence and must have lower decision weight than a credible explicit Kecamatan-name match.

Apply this precedence:
1. A credible explicit Kecamatan-name match, especially one supported by the stated Kabupaten/Kota and Provinsi hierarchy, is the leading evidence.
2. Explicit Kabupaten/Kota and Provinsi names constrain and validate the Kecamatan candidate through parent IDs.
3. Kelurahan/Desa names provide additional hierarchical evidence and can help distinguish otherwise similar candidates.
4. Postal-code lookup supplies supporting candidates and can increase confidence when it agrees with the name-based hierarchy.
5. OCR confidence, token position, labels and fuzzy-match quality help assess the reliability of each extracted name.

A postal-code match must not automatically override, replace or silently correct an explicitly stated Kecamatan. If a credible Kecamatan name and its parent hierarchy agree but the postal code points to a different Kecamatan, retain the name-based candidate as the leading candidate and return `POSTAL_CONFLICT`. Preserve the original postal code and all postal-derived candidates for review. Do not silently rewrite either value.

If the Kecamatan name is absent or too uncertain to match, postal-code evidence may propose one or more possible Kecamatan candidates, but the result must be marked as postal-derived and uncertain; it must not be presented as an explicitly recognized Kecamatan.

### Candidate generation and hierarchy narrowing

- Generate all plausible typed candidates for recognized administrative names, including same-named Kecamatan records in different Kabupaten/Kota or Provinsi.
- Match exact normalized names before generating OCR-confusion and fuzzy alternatives.
- Keep fuzzy alternatives bounded and record the transformations and similarity evidence. A fuzzy match alone must not establish a definitive result when multiple candidates remain plausible.
- Use explicitly recognized parent names to narrow candidates by database parent IDs, not by string similarity alone.
- A village name can support a Kecamatan only when the village row's actual parent Kecamatan supports that relationship.
- If a name appears as both a Kecamatan and a Village in different places, retain the typed alternatives. Use labels, hierarchy, nearby text and layout to determine which type is supported; never promote a village-name match into a Kecamatan match.
- Do not use a postal code to disambiguate between same-named Kecamatan if the postal code itself maps to multiple possible locations or conflicts with stronger explicit name/hierarchy evidence.
- Postal-code lookup must return every matching village and its parent Kecamatan, Kabupaten/Kota and Provinsi. Never stop at the first row or assume a postal code is unique.
- Keep all plausible candidates and their evidence until the complete address has been evaluated. Do not discard alternatives prematurely because one candidate has a slightly higher numeric score.

### Conflict and ambiguity handling

The resolver must explicitly represent at least these states:
- `RESOLVED`: one candidate is sufficiently supported and no material conflict remains.
- `AMBIGUOUS_NAME`: a name matches multiple plausible entities and available hierarchy/context does not distinguish them.
- `POSTAL_CONFLICT`: explicit name/hierarchy evidence and postal-code-derived evidence disagree.
- `MULTIPLE_KECAMATAN`: one address block contains two or more plausible Kecamatan names and they cannot be safely explained as separate address blocks or a type distinction.
- `INSUFFICIENT_CONTEXT`: the available text does not support a reliable administrative identity.
- `INVALID_HIERARCHY`: matched entities do not form a valid parent-child chain in the database.

A numeric score may rank candidates, but must not erase a conflict or turn unresolved evidence into a definitive answer. Do not mark a candidate `RESOLVED` merely because it has the highest score if another plausible candidate or material evidence conflict remains.

#### Two Kecamatan names in one OCR result

First determine whether the names belong to separate contact/address blocks, such as clearly labelled `PENGIRIM` and `PENERIMA` blocks. Use OCR layout, spatial grouping, labels and contact-block association. Resolve each address block independently; do not combine sender and recipient administrative evidence.

If both Kecamatan names occur within the same address block:
- check whether one occurrence is actually a Village, street/locality name or another kind of place rather than a Kecamatan;
- check whether one is part of a separate sender/recipient block using explicit labels and layout;
- validate each candidate's Kabupaten/Kota and Provinsi parent chain;
- retain both candidates if both remain plausible and return `MULTIPLE_KECAMATAN`.

Do not select the first or last occurrence, and do not assume that one is a correction of the other.

#### Postal-code disagreement

When postal-code candidates disagree with the leading Kecamatan-name candidate:
- keep the original OCR Kecamatan text and postal code unchanged;
- retain the explicit name-based candidate and all postal-derived village/Kecamatan candidates;
- return `POSTAL_CONFLICT` and explain which evidence disagrees;
- do not replace the named Kecamatan with the postal-derived Kecamatan;
- request user review.

Possible causes include an OCR error, a misprinted address, a postal-code database limitation, an address spanning locality conventions, or unrelated text being grouped into one address. The database is an offline reference source, not unquestionable proof that the printed address is correct.

### Resolution result contract

The administrative resolver must return a structured result rather than only one best-match string. It must include:
- resolution state;
- selected candidate only when resolution is genuinely unambiguous;
- all plausible typed candidates and their parent hierarchy;
- all name-based and postal-code-derived evidence;
- evidence priority/relative contribution, with Kecamatan-name evidence weighted above postal-code evidence;
- conflicts and ambiguity reasons;
- whether manual confirmation is required;
- a concise review explanation suitable for the result screen.

Keep candidate generation, evidence collection, candidate ranking and final resolution as distinct stages. The ranking stage may order alternatives, but only the resolution stage may decide whether a result is safe to present as confirmed.

### Output behavior for unresolved results

When a Kecamatan is resolved, the first normalized address line uses the canonical `Province/City-or-Regency/Kecamatan` hierarchy, following the existing two-line output rules.

When Kecamatan is unresolved or conflicting:
- do not put a guessed or postal-code-overridden Kecamatan in the first line;
- include only Province and Kabupaten/Kota components that are independently supported and hierarchically consistent;
- preserve the original uncertain place-name text and postal code in the second address line;
- show the resolution state and review explanation separately from the copyable normalized address;
- never insert warning text into the copied address.

Raw OCR must remain unchanged in every state. All candidate generation, hierarchy checks, postal-code lookups and conflict handling must operate fully offline using the bundled SQLite database.

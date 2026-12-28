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

# Archive format

The archive is what the person receives. It speaks the language of the person: categories you named, readable field
names, no table, collection, database or bucket name.

## Structure

```text
personal-data-export.zip
├── README.txt                       explains the archive in plain language
├── manifest.json                    describes the archive for programs
├── your-account/
│   ├── data.json                    every detail, related items nested
│   └── data.csv                     the main records as a table
└── documents-you-uploaded/
    ├── data.json
    ├── data.csv
    └── files/
        └── rental-agreement.pdf     the files themselves
```

- One **folder per category**. The folder name comes from the category `label`, without accents or special characters
  (`Orders & purchases` becomes `orders-purchases`).
- `files/` exists only when the category contains files (S3 and local folder sources).

## data.json

```json
{
  "category": "Your account",
  "records": [
    {
      "id": 42,
      "name": "Ada Lovelace",
      "email": "ada@example.org",
      "registered on": "2024-03-01T09:00:00.000Z",
      "orders": [
        {
          "id": 1,
          "ordered on": "2025-01-15T10:00:00.000Z",
          "total": 59.80,
          "items": [{"id": 1, "product": "Notebook", "quantity": 2}]
        }
      ]
    }
  ]
}
```

- Field names are the ones you chose with `alias`.
- Child datasets are nested under their `name`.
- Dates use the ISO 8601 format (UTC).
- For a file, the value is the relative path of the copied file, for example `files/rental-agreement.pdf`.

## data.csv

- One line per record, one column per first-level field. The columns are the union of the fields of all records.
- Standard CSV (RFC 4180): comma separator, values with commas, quotes or line breaks are quoted, `CRLF` line endings.
- Nested records are **not** in the CSV; they are in `data.json`.
- A nested value inside a field (an address, a list) is written as readable text, for example `city: London; country: UK`
  or `music, chess`.

## Attached files

- Each file is copied as is into the `files/` folder of its category.
- Names are made safe: path separators and special characters are replaced, a name never leaves its folder.
- Two files with the same name are kept side by side: `scan.jpg` and `scan-2.jpg`.

## manifest.json

```json
{
  "formatVersion": 1,
  "generatedAt": "2026-01-01T10:00:00Z",
  "categories": [
    {
      "category": "Your account",
      "records": 1,
      "files": ["your-account/data.json", "your-account/data.csv"]
    }
  ]
}
```

| Field | Meaning |
|---|---|
| `formatVersion` | Version of this format. It changes only if the format changes in an incompatible way. |
| `generatedAt` | When the archive was built. |
| `categories[].records` | Number of main records in the category. |
| `categories[].files` | Every file of the category in the archive. |

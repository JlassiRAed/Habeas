# Format de l'archive

L'archive est ce que reçoit la personne. Elle parle le langage de la personne : les catégories que vous avez nommées, des noms de champs
lisibles, aucun nom de table, de collection, de base ou de bucket.

## Structure

```text
personal-data-export.zip
├── README.txt                       explique l'archive en langage simple
├── manifest.json                    décrit l'archive pour les programmes
├── your-account/
│   ├── data.json                    tous les détails, éléments liés imbriqués
│   └── data.csv                     les enregistrements principaux sous forme de tableau
└── documents-you-uploaded/
    ├── data.json
    ├── data.csv
    └── files/
        └── rental-agreement.pdf     les fichiers eux-mêmes
```

- Un **dossier par catégorie**. Le nom du dossier vient du `label` de la catégorie, sans accents ni caractères spéciaux
  (`Orders & purchases` devient `orders-purchases`).
- `files/` n'existe que si la catégorie contient des fichiers (sources S3 et dossier local).
- Les textes générés par le service (`README.txt`, noms de fichiers) sont en anglais pour l'instant.

## data.json

```json
{
  "category": "Votre compte",
  "records": [
    {
      "id": 42,
      "nom": "Ada Lovelace",
      "email": "ada@example.org",
      "inscrit le": "2024-03-01T09:00:00.000Z",
      "orders": [
        {
          "id": 1,
          "commandée le": "2025-01-15T10:00:00.000Z",
          "total": 59.80,
          "items": [{"id": 1, "product": "Notebook", "quantity": 2}]
        }
      ]
    }
  ]
}
```

- Les noms de champs sont ceux que vous avez choisis avec `alias`.
- Les datasets enfants sont imbriqués sous leur `name`.
- Les dates utilisent le format ISO 8601 (UTC).
- Pour un fichier, la valeur est le chemin relatif du fichier copié, par exemple `files/rental-agreement.pdf`.

## data.csv

- Une ligne par enregistrement, une colonne par champ de premier niveau. Les colonnes sont l'union des champs de tous les enregistrements.
- CSV standard (RFC 4180) : séparateur virgule, valeurs avec virgules, guillemets ou retours à la ligne entre guillemets, fins de ligne `CRLF`.
- Les enregistrements imbriqués ne sont **pas** dans le CSV ; ils sont dans `data.json`.
- Une valeur imbriquée dans un champ (une adresse, une liste) est écrite en texte lisible, par exemple `city: London; country: UK`
  ou `music, chess`.

## Fichiers joints

- Chaque fichier est copié tel quel dans le dossier `files/` de sa catégorie.
- Les noms sont rendus sûrs : séparateurs de chemin et caractères spéciaux remplacés, un nom ne sort jamais de son dossier.
- Deux fichiers de même nom sont conservés côte à côte : `scan.jpg` et `scan-2.jpg`.

## manifest.json

```json
{
  "formatVersion": 1,
  "generatedAt": "2026-01-01T10:00:00Z",
  "categories": [
    {
      "category": "Votre compte",
      "records": 1,
      "files": ["votre-compte/data.json", "votre-compte/data.csv"]
    }
  ]
}
```

| Champ | Signification |
|---|---|
| `formatVersion` | Version de ce format. Elle ne change que si le format change de façon incompatible. |
| `generatedAt` | Quand l'archive a été construite. |
| `categories[].records` | Nombre d'enregistrements principaux de la catégorie. |
| `categories[].files` | Chaque fichier de la catégorie dans l'archive. |

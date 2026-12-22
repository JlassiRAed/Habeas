# API REST

Le service expose quatre points d'entrée. Chaque appel demande l'en-tête `X-Api-Key`.

```text
X-Api-Key: <votre clé>
```

Sans la bonne clé, chaque point d'entrée répond `401`. La clé se règle avec `EXPORT_API_KEY`
(voir [Exploitation](./operations.md)) ; le service refuse de démarrer sans clé.

Les erreurs sont des objets JSON au format [problem details](https://www.rfc-editor.org/rfc/rfc9457), avec un message fixe
qui ne contient aucune donnée personnelle.

## Demander un export

`POST /exports`

```bash
curl -X POST http://localhost:8080/exports \
  -H "X-Api-Key: $KEY" -H "Content-Type: application/json" \
  -d '{"subjectId":"42"}'
```

| Champ | Signification |
|---|---|
| `subjectId` | L'identifiant de la personne, tel qu'il est dans vos données. Obligatoire, non vide. |

Réponse `202 Accepted`, avec un en-tête `Location` (`/exports/<exportId>`) et l'export :

```json
{
  "exportId": "01610c87-5705-417d-811e-845230455bde",
  "status": "PENDING",
  "exportedCategories": [],
  "failedCategories": []
}
```

Si la personne a déjà un export non terminé, cet export est renvoyé au lieu d'un nouveau.

| Code | Cas |
|---|---|
| `202` | Export créé, ou export actif existant renvoyé. |
| `400` | `subjectId` absent ou vide. |
| `401` | Clé d'API absente ou incorrecte. |

## Connaître le statut d'un export

`GET /exports/{exportId}`

```json
{
  "exportId": "01610c87-5705-417d-811e-845230455bde",
  "status": "PARTIALLY_FAILED",
  "exportedCategories": ["account"],
  "failedCategories": ["notes"]
}
```

`status` vaut `PENDING`, `IN_PROGRESS`, `PARTIALLY_FAILED`, `COMPLETED`, `FAILED` ou `EXPIRED`
(voir [Concepts](./concepts.md)). `failedCategories` liste les catégories qui ont échoué et ne sont pas encore exportées.

| Code | Cas |
|---|---|
| `200` | L'export. |
| `404` | Export inconnu. |

Interrogez ce point d'entrée toutes les quelques secondes jusqu'à ce que `status` vaille `COMPLETED` ou `FAILED`.

## Télécharger l'archive

`GET /exports/{exportId}/download`

```bash
curl -H "X-Api-Key: $KEY" http://localhost:8080/exports/<exportId>/download -o export.zip
```

Réponse `200` avec `Content-Type: application/zip` et le fichier `personal-data-export.zip`.

| Code | Cas |
|---|---|
| `200` | Le ZIP. |
| `404` | Export inconnu. |
| `409` | L'export n'est pas encore `COMPLETED`. |
| `410` | L'archive n'est plus disponible (expirée ou supprimée). |

Chaque téléchargement est enregistré dans l'historique de l'export.

## Créer un lien de téléchargement temporaire

`POST /exports/{exportId}/download-link`

```bash
curl -X POST -H "X-Api-Key: $KEY" http://localhost:8080/exports/<exportId>/download-link
```

```json
{"url": "https://storage.example/exports/....zip?sig=...", "expiresAt": "2026-01-01T11:00:00Z"}
```

Le lien donne un accès en **lecture seule** à cette seule archive jusqu'à `expiresAt` (une heure par défaut). Il permet à la personne
de télécharger directement depuis le stockage, sans passer par vos serveurs. Traitez-le comme un mot de passe.

Mêmes codes d'erreur que le téléchargement.

## Déroulement type dans votre application

1. Vérifiez l'identité de la personne.
2. `POST /exports` avec son identifiant. Gardez l'`exportId`.
3. Interrogez `GET /exports/{exportId}` jusqu'à `COMPLETED`.
4. Téléchargez l'archive, ou créez un lien, et envoyez-le à la personne par votre propre canal.

import LlmPrompt from '@site/src/components/LlmPrompt';

<LlmPrompt
  title="Prompt : écrire un client pour cette API"
  copyLabel="Copier pour votre LLM"
  copiedLabel="Copié"
  prompt={`Écris un client pour le service d'export Habeas, en <ton langage>.

Tous les appels envoient l'en-tête X-Api-Key. URL de base : <ton URL>.

1. POST /exports avec le JSON {"subjectId": "<id>"} -> 202 avec {"exportId", "status", "exportedCategories", "failedCategories"}.
   Si la personne a déjà un export non terminé, le même export est renvoyé.
2. GET /exports/{exportId} -> 200 avec le même JSON. status vaut PENDING, IN_PROGRESS, PARTIALLY_FAILED,
   COMPLETED, FAILED ou EXPIRED. Interroge toutes les quelques secondes jusqu'à COMPLETED ou FAILED. 404 = export inconnu.
3. GET /exports/{exportId}/download -> 200 application/zip. 404 inconnu, 409 pas encore terminé, 410 expiré.
4. POST /exports/{exportId}/download-link -> 200 {"url", "expiresAt"} : un lien temporaire en lecture seule vers le ZIP.

Les erreurs sont en application/problem+json. 401 signifie une clé d'API absente ou incorrecte.
Ne journalise jamais la clé d'API ni les données personnelles de la personne. Prévois un délai maximum et arrête d'interroger après un temps raisonnable.`}
/>

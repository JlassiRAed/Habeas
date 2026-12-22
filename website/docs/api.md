# REST API

The service exposes four endpoints. Every call needs the header `X-Api-Key`.

```text
X-Api-Key: <your key>
```

Without the right key, every endpoint answers `401`. The key is set with `EXPORT_API_KEY`
(see [Operations](./operations.md)); the service refuses to start without one.

Errors are JSON objects in the [problem details](https://www.rfc-editor.org/rfc/rfc9457) format, with a fixed message
that contains no personal data.

## Request an export

`POST /exports`

```bash
curl -X POST http://localhost:8080/exports \
  -H "X-Api-Key: $KEY" -H "Content-Type: application/json" \
  -d '{"subjectId":"42"}'
```

| Field | Meaning |
|---|---|
| `subjectId` | The id of the person, as used in your data. Required, not blank. |

Answer `202 Accepted`, with a `Location` header (`/exports/<exportId>`) and the export:

```json
{
  "exportId": "01610c87-5705-417d-811e-845230455bde",
  "status": "PENDING",
  "exportedCategories": [],
  "failedCategories": []
}
```

If the subject already has an unfinished export, that export is returned instead of a new one.

| Code | Case |
|---|---|
| `202` | Export created, or existing active export returned. |
| `400` | `subjectId` missing or blank. |
| `401` | Missing or wrong API key. |

## Get the status of an export

`GET /exports/{exportId}`

```json
{
  "exportId": "01610c87-5705-417d-811e-845230455bde",
  "status": "PARTIALLY_FAILED",
  "exportedCategories": ["account"],
  "failedCategories": ["notes"]
}
```

`status` is one of `PENDING`, `IN_PROGRESS`, `PARTIALLY_FAILED`, `COMPLETED`, `FAILED`, `EXPIRED`
(see [Concepts](./concepts.md)). `failedCategories` lists categories that failed and are not exported yet.

| Code | Case |
|---|---|
| `200` | The export. |
| `404` | Unknown export. |

Poll this endpoint every few seconds until `status` is `COMPLETED` or `FAILED`.

## Download the archive

`GET /exports/{exportId}/download`

```bash
curl -H "X-Api-Key: $KEY" http://localhost:8080/exports/<exportId>/download -o export.zip
```

Answer `200` with `Content-Type: application/zip` and the file `personal-data-export.zip`.

| Code | Case |
|---|---|
| `200` | The ZIP. |
| `404` | Unknown export. |
| `409` | The export is not `COMPLETED` yet. |
| `410` | The archive is no longer available (expired or deleted). |

Each download is recorded in the export history.

## Create a temporary download link

`POST /exports/{exportId}/download-link`

```bash
curl -X POST -H "X-Api-Key: $KEY" http://localhost:8080/exports/<exportId>/download-link
```

```json
{"url": "https://storage.example/exports/....zip?sig=...", "expiresAt": "2026-01-01T11:00:00Z"}
```

The link gives **read-only** access to this one archive until `expiresAt` (one hour by default). It lets the person
download directly from the storage, without passing through your servers. Treat it like a password.

Same error codes as the download.

## Typical flow in your application

1. Verify the identity of the person.
2. `POST /exports` with their id. Keep the `exportId`.
3. Poll `GET /exports/{exportId}` until `COMPLETED`.
4. Download the archive, or create a link, and send it to the person through your own channel.

import LlmPrompt from '@site/src/components/LlmPrompt';

<LlmPrompt
  title="Prompt: write a client for this API"
  copyLabel="Copy for your LLM"
  copiedLabel="Copied"
  prompt={`Write a client for the Habeas export service, in <your language>.

All calls send the header X-Api-Key. Base URL: <your URL>.

1. POST /exports with JSON {"subjectId": "<id>"} -> 202 with {"exportId", "status", "exportedCategories", "failedCategories"}.
   If the subject already has an unfinished export, the same export is returned.
2. GET /exports/{exportId} -> 200 with the same JSON. status is one of PENDING, IN_PROGRESS, PARTIALLY_FAILED,
   COMPLETED, FAILED, EXPIRED. Poll every few seconds until COMPLETED or FAILED. 404 = unknown export.
3. GET /exports/{exportId}/download -> 200 application/zip. 404 unknown, 409 not completed yet, 410 expired.
4. POST /exports/{exportId}/download-link -> 200 {"url", "expiresAt"}: a read-only temporary link to the ZIP.

Errors are application/problem+json. 401 means a missing or wrong API key.
Never log the API key or the subject's personal data. Time out and stop polling after a reasonable delay.`}
/>

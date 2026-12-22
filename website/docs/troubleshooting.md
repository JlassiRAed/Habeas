# Troubleshooting

## The service does not start

The message in the logs names the problem. The common ones:

| Message contains | Cause and fix |
|---|---|
| `an API key is required` | `EXPORT_API_KEY` is not set or empty. |
| `environment variable 'X' is not set` | A `${X}` of the YAML file has no value. Set it, or remove the placeholder. |
| `unsupported type` | A source or decryptor `type` is wrong. The message lists the supported types. |
| `unknown source(s)` / `unknown decryptor(s)` | A dataset names something not declared in `sources` or `decryptors`. |
| `every child dataset needs a parent field` | A child dataset is missing `parent`. |
| `must be at least export.max-attempts` | Raise `jobrunr.jobs.default-number-of-retries` or lower `export.max-attempts`. |
| `invalid configuration` and a key name | A key is unknown or duplicated. Check spelling. |

## Calls to the API

| You get | Cause |
|---|---|
| `401` | Missing or wrong `X-Api-Key`. |
| `400` | `subjectId` missing or blank. |
| `404` | The `exportId` does not exist. |
| `409` on download | The export is not `COMPLETED` yet. Keep polling the status. |
| `410` on download | The archive expired or was deleted. Request a new export. |

## The export does not finish

| Status | Meaning and fix |
|---|---|
| `PENDING` for a long time | The job did not start. Check that the service is running and can reach its database. |
| `IN_PROGRESS` or `PARTIALLY_FAILED` | A category fails and is retried. Check that the store is reachable and the credentials are valid. The status lists `failedCategories`. |
| `FAILED` | A category failed `export.max-attempts` times. Fix the cause, then request a new export. |

The API tells you **which** categories fail. The type of error of each failure (for example `FetchException` for an
unreachable store, `DecryptionException` for a value that cannot be decrypted) is recorded in the `reason` column of the
`export_events` table of the service database. Personal data is never recorded there.

## The archive is empty or incomplete

- A category with **no records** appears with an empty `data.json`: the `match` field does not equal the subject id in
  your data. Check the field name and the format of the id.
- A field is missing: it is listed in `exclude`.
- A file is missing: check that `entity` is the right folder, with `{match}` replaced by the subject id.
- A value is still encrypted: the field is not listed in `decrypt`.

## Local demos

- Azurite must be a recent version (the examples use `3.38.0`). Older versions refuse the client with `InvalidHeaderValue`.
- Another program already uses port `8080`: stop it, or change the published port in the `docker-compose.yml`.

import LlmPrompt from '@site/src/components/LlmPrompt';

<LlmPrompt
  title="Prompt: diagnose a problem"
  copyLabel="Copy for your LLM"
  copiedLabel="Copied"
  prompt={`I run Habeas, a service that exports the personal data of one person into a ZIP (REST API, YAML configuration).

Facts you can rely on:
- Statuses: PENDING, IN_PROGRESS, PARTIALLY_FAILED (a category failed, others kept, retried), COMPLETED, FAILED (a category failed
  export.max-attempts times, default 3), EXPIRED (archive deleted after export.retention, default 7 days).
- API errors: 401 wrong or missing X-Api-Key, 400 blank subjectId, 404 unknown export, 409 archive not ready, 410 archive expired.
- The service refuses to start on: missing EXPORT_API_KEY, unset \${ENV} variable used in the YAML, unknown or duplicated YAML key,
  unknown source or decryptor, child dataset without parent, jobrunr.jobs.default-number-of-retries lower than export.max-attempts.
- A category with a decryption failure fails as a whole; the encrypted text is never exported.

My problem:
<describe what you did and what you see>

My YAML configuration (remove secrets):
<paste it>

Relevant log lines (remove personal data):
<paste them>

Tell me the most likely cause and the exact change to make.`}
/>

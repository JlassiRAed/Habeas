# Operations

How to configure and run the service.

## What you need

| Component | Role |
|---|---|
| The Habeas service | Java 23. Build the image with the `Dockerfile` at the root of the repository. |
| A **PostgreSQL database** for the service itself | Stores the export history and the job queue. It holds **no** personal data. |
| A **private archive store** | Azure Blob Storage (Azurite for local use). Archives are kept here until they expire. |
| Your data sources | Read-only access. |

## Environment variables

| Variable | Required | Default | Meaning |
|---|---|---|---|
| `EXPORT_API_KEY` | yes | | The key callers send in `X-Api-Key`. The service refuses to start without it. |
| `EXPORT_DB_URL` | yes | | JDBC URL of the service database, for example `jdbc:postgresql://db:5432/export_engine`. |
| `EXPORT_DB_USER` | yes | | User of the service database. |
| `EXPORT_DB_PASSWORD` | yes | | Password of the service database. |
| `EXPORT_AZURE_CONNECTION_STRING` | yes | | Connection string of the archive store. |
| `EXPORT_AZURE_CONTAINER` | no | `exports` | Container where archives are stored. Created if missing. |
| `EXPORT_CONFIG_FILE` | no | `/config/export.yml` | Path of the YAML configuration file. |
| `EXPORT_WORK_DIRECTORY` | no | system temp folder | Folder where archives are assembled before storage. |

The variables used inside the YAML file (`${SHOP_DB_PASSWORD}` and so on) must also be set.

## Settings

These can be overridden with environment variables (`EXPORT_RETENTION=3d`) or Spring Boot properties.

| Setting | Default | Meaning |
|---|---|---|
| `export.max-attempts` | `3` | Failed attempts allowed per category before the export is `FAILED`. |
| `export.link-validity` | `1h` | How long a temporary download link works. |
| `export.retention` | `7d` | How long an archive is kept after the export completed. |
| `export.expiry-schedule` | `0 * * * *` | When expired archives are looked for and deleted (cron, hourly by default). |
| `jobrunr.jobs.default-number-of-retries` | `10` | Retries of a background job. Must be **at least** `export.max-attempts`; otherwise the service refuses to start. |

Keep the retention as short as your legal duties allow: archives contain personal data.

## Failures and retries

- If a category fails (store unreachable, value that cannot be decrypted), the other categories are still exported.
- The job is retried with a growing delay. Only categories not yet exported are redone.
- After `export.max-attempts` failed attempts of a category, the export becomes `FAILED`.
- A request for a subject who already has an unfinished export returns that export.

## Security

- **API key**: every call needs it. Use a long random value and keep it in a secret manager. Rotate it by restarting the service with a new value.
- **Network**: expose the service only to your own application, never to the public internet.
- **Archives are private**: they are stored in a private container. Downloads go through the API, or through a temporary read-only link that gives access to a single archive.
- **No personal data in logs, jobs or history**: only subject ids, export ids and statuses.
- **Least privilege**: give the service read-only access to your data sources.
- **Identity**: Habeas does not verify who is asking. Do it before calling `POST /exports`.
- **Audit**: each request, completion, download, link creation and expiry is recorded in the export history.

## Sizing and limits

- Archives are assembled on the local disk of the service (`EXPORT_WORK_DIRECTORY`). Plan disk space for the largest export, including attached files. There is no size limit.
- With several instances of the service, give them a shared work directory, or a retry may start on an instance that does not hold the already written categories.
- Each category's records are read in memory before being written.

## Run with Docker

```bash
docker build -t habeas .
docker run -p 8080:8080 \
  -v ./export.yml:/config/export.yml:ro \
  -e EXPORT_API_KEY=... -e EXPORT_DB_URL=... -e EXPORT_DB_USER=... -e EXPORT_DB_PASSWORD=... \
  -e EXPORT_AZURE_CONNECTION_STRING=... \
  habeas
```

For a complete, working set-up with every dependency, copy one of the [examples](./examples.md).

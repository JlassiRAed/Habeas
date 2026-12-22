# Habeas

[![CI](https://github.com/JlassiRAed/Habeas/actions/workflows/ci.yml/badge.svg)](https://github.com/JlassiRAed/Habeas/actions/workflows/ci.yml)
[![Docs](https://github.com/JlassiRAed/Habeas/actions/workflows/docs.yml/badge.svg)](https://jlassiraed.github.io/Habeas/)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)

A self-hosted service that exports **all the personal data of one person** (GDPR articles 15 and 20), whatever the
store it lives in. You give it a subject id; it runs a background job, gathers the data from your databases and files,
and produces a clear ZIP (JSON, CSV and the person's files) that your application can download.

Everything is described in a YAML file. Nothing is hard-coded for a given application.

📖 **Documentation:** <https://jlassiraed.github.io/Habeas/> (English and French, light and dark theme)

## How it works

```text
 your app ── POST /exports {subjectId} ──▶ Habeas ──▶ background job
                                                        │
              PostgreSQL ◀── MongoDB ◀── S3 ◀── local files   (read, one category at a time)
                                                        │
                                       decrypt ─▶ rename ─▶ ZIP ─▶ private storage
                                                        │
 your app ◀── GET /exports/{id}/download ───────────────┘
```

- **Several sources**: PostgreSQL, MongoDB, S3-compatible storage, local files.
- **Partial failures**: a failing category does not block the others; the export can be completed later.
- **Encrypted fields**: optional decryption (AES-GCM) declared per field.
- **Readable output**: the archive speaks the language of the business (categories, labels), never table or bucket names.
- **Idempotent**: one active export per person; the request returns the existing one.
- **Private by design**: API key required, archives stored privately, expired automatically, no personal data in logs,
  job arguments or events.
- **Auditable**: the life of each export is kept as an append-only event history.

## Try it in five minutes

You need Docker with Docker Compose.

```bash
cd examples/01-relational-postgres
docker compose up -d --build

curl -s -X POST http://localhost:8080/exports \
  -H "X-Api-Key: demo-api-key" -H "Content-Type: application/json" \
  -d '{"subjectId":"42"}'
```

Then fetch the status and download the archive:

```bash
curl -s -H "X-Api-Key: demo-api-key" http://localhost:8080/exports/<exportId>
curl -s -H "X-Api-Key: demo-api-key" http://localhost:8080/exports/<exportId>/download -o export.zip
```

`demo-api-key` and the passwords in the examples are public demo values. Never reuse them.

## Examples

Each example is self-contained: its own `docker-compose.yml`, YAML configuration, demo data and README.

| Example | Shows |
|---|---|
| [01-relational-postgres](examples/01-relational-postgres) | A relational database |
| [02-nosql-mongodb](examples/02-nosql-mongodb) | A document database |
| [03-blob-storage-s3](examples/03-blob-storage-s3) | Files in S3-compatible storage |
| [04-multi-source](examples/04-multi-source) | Several stores at once, with partial failure |
| [05-encrypted-data](examples/05-encrypted-data) | Encrypted fields decrypted at export |
| [08-local-files](examples/08-local-files) | Files in a local folder |

## Configuration in one look

```yaml
sources:
  - name: shop
    type: postgres
    connection:
      url: ${SHOP_DB_URL}
      username: ${SHOP_DB_USER}
      password: ${SHOP_DB_PASSWORD}

categories:
  - name: account
    label: Your account
    dataset:
      source: shop
      entity: customers
      match: id
      exclude: [password_hash]
      alias: { full_name: name }
      children:
        - name: orders
          entity: orders
          match: customer_id
          parent: id
          exclude: [customer_id]
```

See the [configuration guide](https://jlassiraed.github.io/Habeas/configuration/datasets) for every option.

## Build and test

Requirements: Java 23, Maven 3.9+, Docker (integration tests use Testcontainers).

```bash
mvn verify
```

The build fails when coverage drops under the thresholds (JaCoCo) or when an architecture rule is broken (ArchUnit).

## Architecture

A Maven multi-module project in hexagonal architecture: `core` holds the domain and the ports and depends on nothing
external; each `adapter-*` module implements one port (JDBC, MongoDB, S3, filesystem, crypto, archive, Azure storage,
JobRunr, event store, YAML, REST); `app` wires everything with Spring Boot.

| Technology | Role |
|---|---|
| Java 23, Spring Boot 4 | Service |
| JobRunr | Background jobs |
| Azure Blob Storage (Azurite locally) | Private archive storage |
| JUnit 5, Testcontainers, ArchUnit, JaCoCo | Tests and quality gates |
| Docusaurus | Documentation site in [website/](website) |

## Contributing

Issues and pull requests are welcome. Every change comes with its unit tests and, when behavior changes, the
documentation in both languages.

## License

[Apache License 2.0](LICENSE)

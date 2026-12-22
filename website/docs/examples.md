# Examples

The repository contains complete, runnable examples in the `examples/` folder. Each one has its own `docker-compose.yml`
with everything it needs (data stores, demo data, the service), an `export-config.yml` and a README.

```bash
cd examples/<example>
docker compose up -d --build
```

Then request an export as in the [Quick start](./quick-start.md) (API key `demo-api-key`, subject `42`).
Stop with `docker compose down -v`.

| Example | Shows | Stores |
|---|---|---|
| `01-relational-postgres` | Related tables nested in the result (customer, orders, items) | PostgreSQL |
| `02-nosql-mongodb` | Documents with nested structures | MongoDB |
| `03-blob-storage-s3` | Files copied into the archive | S3 (S3Mock locally) |
| `04-multi-source` | One export built from three stores, and recovery when one is down | PostgreSQL, MongoDB, S3 |
| `05-encrypted-data` | Encrypted fields read in clear text | PostgreSQL |
| `08-local-files` | Files read from a folder | Local disk |

Each example also starts a PostgreSQL database for the service's own history and an Azure Blob Storage emulator
(Azurite) for the archives.

All examples use public demo credentials and keys. They are for learning only.

## Check an example automatically

`examples/smoke-test.sh <example>` starts an example, exports subject `42` and checks that the archive contains the expected files.

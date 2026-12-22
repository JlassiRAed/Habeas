# Quick start

You will start a complete demo with Docker and export the data of one customer. It takes about five minutes.

## Before you start

- Docker with Docker Compose.
- The repository cloned on your machine.

## 1. Start the demo

```bash
cd examples/01-relational-postgres
docker compose up -d --build
```

This starts a PostgreSQL database with demo data, an emulator of Azure Blob Storage (where archives are stored) and the
Habeas service on `http://localhost:8080`. The first start builds the service image, which takes a few minutes.

## 2. Request an export

```bash
curl -s -X POST http://localhost:8080/exports \
  -H "X-Api-Key: demo-api-key" \
  -H "Content-Type: application/json" \
  -d '{"subjectId":"42"}'
```

The answer contains an `exportId`:

```json
{"exportId":"01610c87-5705-417d-811e-845230455bde","status":"PENDING","exportedCategories":[],"failedCategories":[]}
```

## 3. Wait until it is completed

```bash
curl -s -H "X-Api-Key: demo-api-key" http://localhost:8080/exports/<exportId>
```

Repeat until `status` is `COMPLETED`. It usually takes a few seconds.

## 4. Download the archive

```bash
curl -s -H "X-Api-Key: demo-api-key" http://localhost:8080/exports/<exportId>/download -o export.zip
```

The archive contains:

```text
README.txt
manifest.json
your-account/data.json
your-account/data.csv
```

## 5. Stop the demo

```bash
docker compose down -v
```

## Next steps

- Look at the file that drove this export: `examples/01-relational-postgres/export-config.yml`, explained in [Datasets](./configuration/datasets.md).
- Try the other [examples](./examples.md): MongoDB, files, several stores at once, encrypted fields.

:::note Demo values
The API key `demo-api-key` and every password in the examples are public demo values. Never reuse them.
:::

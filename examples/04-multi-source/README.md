# 04 — Several sources in one export

One export gathers a person's data from three different stores, with a single request:

| Category in the archive | Store |
|---|---|
| Your account and orders | PostgreSQL (customers → orders → items) |
| Notes from our customer service | MongoDB |
| Documents you uploaded | S3-compatible bucket (Adobe S3Mock locally) |

The person receiving the archive cannot tell which technology holds what. See [export-config.yml](export-config.yml):
each category names its `source`, and nothing else changes. The archive itself is stored in Azurite.
The same PostgreSQL server also keeps the service's own export history and job queue, in a separate database.

> Every credential here is a public demo value. Do not reuse them outside a local demo.

## Run
```bash
docker compose up -d --build
```

## Request an export
```bash
curl -s -X POST localhost:8080/exports \
  -H "X-Api-Key: demo-api-key" -H "Content-Type: application/json" \
  -d '{"subjectId":"42"}'
curl -s -H "X-Api-Key: demo-api-key" localhost:8080/exports/<exportId>
curl -s -H "X-Api-Key: demo-api-key" localhost:8080/exports/<exportId>/download -o export.zip
```
The same id (`42`) is looked up in the three stores, using the field each one calls it
(`id`, `userId`, the folder `documents/42/`).

## Expected archive
```
README.txt
manifest.json
your-account-and-orders/data.json, data.csv
notes-from-our-customer-service/data.json, data.csv
documents-you-uploaded/data.json, data.csv
documents-you-uploaded/files/id-card-scan.txt, rental-agreement.txt
```

## Partial failure
Stop one store and request an export:
```bash
docker compose stop mongodb
curl -s -X POST localhost:8080/exports -H "X-Api-Key: demo-api-key" -H "Content-Type: application/json" -d '{"subjectId":"43"}'
```
The categories from the other stores are exported at once and the status stays `IN_PROGRESS`. The job retries the
failed category only. Start the store again and the export reaches `COMPLETED`:
```bash
docker compose start mongodb
```
If the retries run out, the export ends in `FAILED` and keeps the list of categories that did succeed.

## Stop
```bash
docker compose down -v
```

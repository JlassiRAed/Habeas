# 01 — Relational (PostgreSQL)

One PostgreSQL database (`customers → orders → order_items`) exported for a single customer.
The service runs with its archive stored in Azurite (Azure Blob Storage emulator).

> Every credential here is a public demo value. Do not reuse them outside a local demo.

## Run
```bash
cp .env.example .env        # already provided for convenience
docker compose up -d --build
```
The service listens on `http://localhost:8080`. Postgres and Azurite are not exposed on the host.

## Request an export
```bash
curl -s -X POST localhost:8080/exports \
  -H "X-Api-Key: demo-api-key" -H "Content-Type: application/json" \
  -d '{"subjectId":"42"}'
```
Poll the status with the returned `exportId` until it is `COMPLETED`:
```bash
curl -s -H "X-Api-Key: demo-api-key" localhost:8080/exports/<exportId>
```
Download the archive, or ask for a short-lived read-only link:
```bash
curl -s -H "X-Api-Key: demo-api-key" localhost:8080/exports/<exportId>/download -o export.zip
curl -s -X POST -H "X-Api-Key: demo-api-key" localhost:8080/exports/<exportId>/download-link
```
Requesting the same subject again while an export is active returns the existing export.

## Expected archive
```
README.txt
manifest.json
your-account/data.json    customer with nested orders and items
your-account/data.csv     the customer record as a table
```
The password hash is excluded, columns are renamed to readable labels, and no table or database name appears.
All of this comes from [export-config.yml](export-config.yml); the service contains nothing specific to this shop.

## Stop
```bash
docker compose down -v
```

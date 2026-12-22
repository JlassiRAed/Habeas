# 02 — NoSQL (MongoDB)

A MongoDB database (`profiles`, `notes`) exported for a single user. Documents keep their nested structure in
`data.json`; in `data.csv`, nested values are flattened into readable text.

PostgreSQL is present only because the service keeps its own export history and job queue in an SQL database.
It holds none of the user's data. The archive is stored in Azurite.

> Every credential here is a public demo value. Do not reuse them outside a local demo.

## Run
```bash
docker compose up -d --build
```
The service listens on `http://localhost:8080`. The other services are not exposed on the host.

## Request an export
```bash
curl -s -X POST localhost:8080/exports \
  -H "X-Api-Key: demo-api-key" -H "Content-Type: application/json" \
  -d '{"subjectId":"42"}'
curl -s -H "X-Api-Key: demo-api-key" localhost:8080/exports/<exportId>
curl -s -H "X-Api-Key: demo-api-key" localhost:8080/exports/<exportId>/download -o export.zip
```

## Expected archive
```
README.txt
manifest.json
your-profile/data.json                      name, email, address (nested), interests, registration date
your-profile/data.csv
notes-from-our-customer-service/data.json
notes-from-our-customer-service/data.csv
```
Internal identifiers and the internal score are excluded, and no collection or database name appears.
Everything comes from [export-config.yml](export-config.yml). For MongoDB, `match` names the document field that
holds the user id; matching `_id` also accepts the ObjectId as hex text.

## Stop
```bash
docker compose down -v
```

# 03 — Files in an S3-compatible bucket

The files a user uploaded (profile picture, documents) live in an S3 bucket. The export copies them into the ZIP,
next to a `data.json`/`data.csv` that lists them.

The local bucket is served by Adobe S3Mock, an S3 emulator (the official MinIO images are no longer published). The
same configuration works with AWS S3 or MinIO: drop `endpoint` for AWS, keep it for any other S3-compatible server.
PostgreSQL only holds the service's own export history and job queue. The archive is stored in Azurite.

> Every credential here is a public demo value. Do not reuse them outside a local demo.

## Run
```bash
docker compose up -d --build
```
A short-lived `seed-files` container uploads [seed/files](seed/files) into the `uploads` bucket before the service starts.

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
your-profile-picture/data.json, data.csv
your-profile-picture/files/avatar.png
documents-you-uploaded/data.json, data.csv
documents-you-uploaded/files/id-card-scan.txt
documents-you-uploaded/files/rental-agreement.txt
```
`data.json` gives each file's relative path, its size and its upload date. The bucket also holds files of customers
`43` and `420`: none of them appears in the export of `42`.

## How files are found
For an S3 source, `entity` is the folder where the user's files are stored, with a placeholder named by `match`:
```yaml
entity: documents/{userId}/
match: userId
```
The service refuses an `entity` without this placeholder and a user id that contains `/` or `..`, so a
configuration or request can never expose someone else's files.

## Stop
```bash
docker compose down -v
```

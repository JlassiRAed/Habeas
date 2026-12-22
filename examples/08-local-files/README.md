# 08 — Files on a local disk

The files of each user live in folders of a disk the service can read (a mounted volume, a network share).
The export copies them into the ZIP, next to a `data.json`/`data.csv` that lists them.

PostgreSQL only holds the service's own export history and job queue. The archive is stored in Azurite.

> Every credential here is a public demo value. Do not reuse them outside a local demo.

## Run
```bash
docker compose up -d --build
```
[seed/files](seed/files) is mounted read-only in the service container as `/data/files`.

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
your-profile-picture/data.json, data.csv, files/avatar.png
documents-you-uploaded/data.json, data.csv, files/id-card-scan.txt, files/rental-agreement.txt
```
The disk also holds a file of customer `420`: it never appears in the export of `42`.

## How files are found
`connection.root` is the base folder. `entity` is the user's folder under it, with a placeholder named by `match`:
```yaml
entity: documents/{userId}/
match: userId
```
Sub-folders are included, and keep their relative path in the file name.

The service refuses an `entity` without the placeholder, a user id containing `/`, `\` or `..`, and an `entity` that
leaves the root. Symbolic links are ignored, so a link cannot leak a file from elsewhere on the disk.

## Stop
```bash
docker compose down -v
```

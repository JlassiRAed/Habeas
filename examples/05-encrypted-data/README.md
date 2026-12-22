# 05 — Encrypted fields

The host application stores some columns encrypted (`national_id`, `phone`). The export returns them in clear text,
because the person is entitled to read their own data, and the archive itself is protected by the private storage and the
API key.

> Every credential and key here is a public demo value. Do not reuse them outside a local demo.

## How it works
The configuration declares a decryptor, then says which fields of a dataset use it:
```yaml
decryptors:
  - name: app-key
    type: aes-gcm
    settings:
      key: ${EXPORT_ENCRYPTION_KEY}      # Base64, 16, 24 or 32 bytes, read from the environment

categories:
  - name: account
    dataset:
      decrypt:
        national_id: app-key
        phone: app-key
```
`aes-gcm` expects each value as Base64 text (or raw bytes) made of the 12-byte IV followed by the ciphertext and its
authentication tag. It uses the JDK's standard AES-GCM implementation: nothing is invented here.

The key comes from the environment (`.env` in this demo). In production, inject it from your secret manager.

## Run
```bash
docker compose up -d --build
```
The seed data ([seed/01-init.sql](seed/01-init.sql)) holds only ciphertext for the two fields.

## Request an export
```bash
curl -s -X POST localhost:8080/exports \
  -H "X-Api-Key: demo-api-key" -H "Content-Type: application/json" \
  -d '{"subjectId":"42"}'
curl -s -H "X-Api-Key: demo-api-key" localhost:8080/exports/<exportId>
curl -s -H "X-Api-Key: demo-api-key" localhost:8080/exports/<exportId>/download -o export.zip
```
In `your-account/data.json`, `national identity number` reads `AB-123456-C` and `phone` reads `+44 20 7946 0000`.

## If the key is wrong
A value that cannot be decrypted (wrong key, altered data) makes its category fail: the ciphertext is never exported
as if it were the answer. The failure shows in the export status, which never reaches `COMPLETED`. Neither the key nor
the value appears in logs or events, only the decryptor's name.

## Stop
```bash
docker compose down -v
```

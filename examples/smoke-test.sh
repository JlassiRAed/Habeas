#!/usr/bin/env bash
# Starts one example, requests an export of subject 42 and checks that the archive holds the expected entries.
# Usage: ./smoke-test.sh 01-relational-postgres
set -euo pipefail

example="${1:?usage: smoke-test.sh <example-folder>}"
cd "$(dirname "$0")/$example"
api="http://localhost:8080"
key="demo-api-key"
work="$(mktemp -d)"
trap 'docker compose down -v >/dev/null 2>&1; rm -rf "$work"' EXIT

docker compose up -d --build

until [ "$(curl -s -o /dev/null -w '%{http_code}' -H "X-Api-Key: $key" "$api/exports/unknown")" = "404" ]; do sleep 3; done

export_id=$(curl -sf -X POST "$api/exports" -H "X-Api-Key: $key" -H "Content-Type: application/json" \
  -d '{"subjectId":"42"}' | sed -E 's/.*"exportId":"([^"]+)".*/\1/')

for _ in $(seq 1 60); do
  status=$(curl -sf -H "X-Api-Key: $key" "$api/exports/$export_id" | sed -E 's/.*"status":"([^"]+)".*/\1/')
  [ "$status" = "COMPLETED" ] || [ "$status" = "FAILED" ] && break
  sleep 2
done
[ "$status" = "COMPLETED" ] || { echo "export ended with status $status"; exit 1; }

curl -sf -H "X-Api-Key: $key" "$api/exports/$export_id/download" -o "$work/export.zip"
unzip -Z1 "$work/export.zip" | sort > "$work/actual.txt"
sort expected-entries.txt > "$work/expected.txt"
diff "$work/expected.txt" "$work/actual.txt" && echo "OK: $example"

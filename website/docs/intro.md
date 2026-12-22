---
slug: /
---

# Habeas

Habeas is a service that answers one request: **"give me all the personal data you hold about this person"**
(GDPR articles 15 and 20).

You send a user id. Habeas reads that person's data from your data stores, builds a clear ZIP archive
(JSON and CSV files, plus the files they uploaded), keeps it in a private store, and lets you download it.

## What it does

- **Reads many kinds of stores**: PostgreSQL, MongoDB, S3-compatible buckets, local folders.
- **Needs no code**: you describe your data in one YAML file.
- **Runs in the background**: the request returns at once, the export is built by a job.
- **Survives failures**: if one store is down, the other categories are still exported and only the missing ones are retried.
- **Gives a readable result**: categories named for people, not tables or databases.
- **Protects the result**: the archive is private, downloads need an API key, and archives are deleted after a retention period.
- **Decrypts fields** that your application stored encrypted.

## What it does not do

- It does **not check who is asking**. Your application must verify the identity of the person before requesting an export.
- It does **not send the archive** to the person (email, etc.). Your application downloads it, or creates a short-lived link, and delivers it.
- It exports **only what you declare** in the configuration. The export is as complete as your configuration.

## How to read this documentation

| You want to | Read |
|---|---|
| Try it in five minutes | [Quick start](./quick-start.md) |
| Understand the vocabulary | [Concepts](./concepts.md) |
| Describe your data | [Datasets](./configuration/datasets.md), [Sources](./configuration/sources.md), [Decryption](./configuration/decryption.md) |
| Call the service | [REST API](./api.md) |
| Know what the person receives | [Archive format](./archive-format.md) |
| Run it in production | [Operations](./operations.md) |
| Fix a problem | [Troubleshooting](./troubleshooting.md) |
| Use an AI assistant | [Using an LLM](./llm.md) |

> **Using an AI assistant?**
>
> Every important page has a **Copy for your LLM** block, and the whole documentation is available as plain text at
> `/llms-full.txt`. See [Using an LLM](./llm.md).

# Using an LLM

This documentation is written to be read by people **and** by AI assistants. You do not have to explain Habeas to your
assistant: give it the documentation, then ask for what you need.

## Give the whole documentation to your assistant

The full documentation is published as plain text, in each language:

| File | Content |
|---|---|
| `/llms.txt` | The list of pages, with their links. |
| `/llms-full.txt` | Every page in one file, ready to paste or to attach to a conversation. |

For French, use `/fr/llms.txt` and `/fr/llms-full.txt`.

## Copy a ready-made prompt

Pages with a **Copy for your LLM** block give a prompt that already contains the rules your assistant needs:

- [Datasets and categories](./configuration/datasets.md): generate the YAML configuration from your database schema.
- [REST API](./api.md): write a client in your language.
- [Troubleshooting](./troubleshooting.md): diagnose a problem.

## A general-purpose context block

Paste this at the start of a conversation, then ask your question.

import LlmPrompt from '@site/src/components/LlmPrompt';

<LlmPrompt
  title="Context: what Habeas is and how it works"
  copyLabel="Copy for your LLM"
  copiedLabel="Copied"
  prompt={`Habeas is a standalone service (Java, REST API, YAML configuration) that exports the personal data of one person
(GDPR art. 15 and 20) from heterogeneous stores into a ZIP archive.

Flow: POST /exports {"subjectId"} -> background job -> GET /exports/{id} until COMPLETED -> GET /exports/{id}/download (ZIP)
or POST /exports/{id}/download-link (read-only temporary link). Header X-Api-Key on every call.
Statuses: PENDING, IN_PROGRESS, PARTIALLY_FAILED, COMPLETED, FAILED, EXPIRED.

Configuration (YAML): sources (postgres, mongodb, s3, filesystem), decryptors (aes-gcm), categories. A category has a
name, a label read by the person, and a dataset: source, entity (table, collection or folder with {match}), match, parent
(children), exclude, alias, decrypt, children. \${ENV} placeholders are allowed in connection and settings values.

Archive: README.txt, manifest.json, one folder per category with data.json (nested), data.csv (first level) and files/.

Limits: Habeas does not verify the identity of the requester and does not deliver the archive. It exports only what the
configuration declares. Archives are deleted after export.retention (default 7 days).

Full documentation: /llms-full.txt`}
/>

## Good practices with an assistant

- **Never paste secrets**: no passwords, API keys or encryption keys. Use `${VARIABLE}` placeholders.
- **Never paste real personal data**: use made-up examples when you ask for help with logs or archives.
- **Check the result**: review each `exclude` list yourself. An export gives a person their own data, and only theirs.

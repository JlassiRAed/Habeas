# Concepts

## Subject

The **subject** is the person whose data is exported. You identify them with a **subject id**: the same id you use in
your own systems (a user id, a customer number). Habeas never stores personal data in its own history, only this id.

## Export

An **export** is one request for one subject. It has an `exportId` and a **status**:

| Status | Meaning |
|---|---|
| `PENDING` | Requested, nothing exported yet. |
| `IN_PROGRESS` | Some categories are exported. |
| `PARTIALLY_FAILED` | At least one category failed and will be retried. The others are kept. |
| `COMPLETED` | Every category is exported. The archive can be downloaded. |
| `FAILED` | A category failed too many times. No archive is available. |
| `EXPIRED` | The archive was deleted after the retention period. |

If you request an export for a subject who already has an unfinished export, you get the **existing** export back.
Two simultaneous requests never create two exports.

## Category

A **category** is a group of data that makes sense to the person: "Your account", "Your orders", "Documents you uploaded".
Each category becomes one folder in the archive. You define categories in the configuration.

## Dataset

A **dataset** says where the data of a category lives and how to find the rows of one subject. A dataset can have
**children** (for example orders, then the lines of each order), which are nested in the result.

## Source

A **source** is a data store Habeas can read: a PostgreSQL database, a MongoDB database, an S3 bucket, a folder on a disk.
You declare sources once, then refer to them by name from the datasets.

## Decryptor

A **decryptor** turns values your application stored encrypted back into clear text, for chosen fields.

## Life of an export

1. Your application calls `POST /exports` with the subject id. The service records the request and answers immediately.
2. A background job reads each category, one after the other, and builds the archive.
3. If a category fails (a store is unreachable, a value cannot be decrypted), the other categories are still exported.
   The job is retried; **only the missing categories** are redone.
4. When every category is exported, the archive is stored privately and the status becomes `COMPLETED`.
5. Your application downloads the archive, or asks for a short-lived link, and delivers it to the person.
6. After the retention period (7 days by default) the archive is deleted and the status becomes `EXPIRED`.

Each step is written in an append-only history (who requested, which category succeeded, when the archive was
downloaded). This history keeps only ids and statuses, never personal data.

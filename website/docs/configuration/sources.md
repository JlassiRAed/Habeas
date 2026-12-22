# Sources

A source is a data store Habeas reads. Declare each one once under `sources`, then refer to it by `name` from the datasets.

```yaml
sources:
  - name: shop
    type: postgres
    connection:
      url: ${SHOP_DB_URL}
      username: ${SHOP_DB_USER}
      password: ${SHOP_DB_PASSWORD}
```

| Key | Meaning |
|---|---|
| `name` | The name datasets use in `source`. Must be unique. |
| `type` | `postgres`, `mongodb`, `s3` or `filesystem`. |
| `connection` | Settings of the type, below. |

## Secrets and environment variables

Write `${NAME}` in a `connection` value to read it from an environment variable. Keep passwords and keys out of the file.
If a variable is not set, the service refuses to start and names the variable (never its value).

Grant the service **read-only** access to what it exports.

## PostgreSQL

```yaml
- name: shop
  type: postgres
  connection:
    url: jdbc:postgresql://db:5432/shop
    username: exporter
    password: ${SHOP_DB_PASSWORD}
```

| Setting | Required | Meaning |
|---|---|---|
| `url` | yes | JDBC URL. |
| `username` | yes | Database user. |
| `password` | yes | Password. |

In a dataset, `entity` is a **table** and `match` a **column**. The subject id is compared with the column whatever
its type (text, integer, uuid).

:::note Exotic column types
Plain types (text, numbers, dates, booleans, decimals) are exported as is. Columns of types specific to PostgreSQL
(arrays, JSON) may make the category fail. Expose such data through a view with plain types.
:::

## MongoDB

```yaml
- name: crm
  type: mongodb
  connection:
    url: mongodb://mongo:27017
    database: crm
```

| Setting | Required | Meaning |
|---|---|---|
| `url` | yes | MongoDB connection string. |
| `database` | yes | Database to read. |

`entity` is a **collection** and `match` a **field** of the documents. Nested documents and lists are kept nested in
`data.json` and flattened to text in `data.csv`. Identifiers (`ObjectId`) are exported as text. If `match` is `_id`, the
subject id may be given as the hexadecimal text of the ObjectId.

## S3-compatible bucket

```yaml
- name: uploads
  type: s3
  connection:
    region: eu-west-1
    access-key: ${UPLOADS_ACCESS_KEY}
    secret-key: ${UPLOADS_SECRET_KEY}
    bucket: user-uploads
```

| Setting | Required | Meaning |
|---|---|---|
| `region` | yes | Region of the bucket. |
| `access-key`, `secret-key` | yes | Credentials with read access. |
| `bucket` | yes | Bucket name. |
| `endpoint` | no | URL of an S3-compatible server (MinIO and others). Leave it out for Amazon S3. |

For file sources, `entity` is a **folder** that contains the placeholder `{match}`:

```yaml
dataset:
  source: uploads
  entity: documents/{userId}/
  match: userId
```

For subject `42`, every file under `documents/42/` is exported, sub-folders included. Each file becomes a record with the
fields `file` (copied into the archive), `size` and `lastModified`. See [Archive format](../archive-format.md).

## Local folder

```yaml
- name: disk
  type: filesystem
  connection:
    root: /data/files
```

| Setting | Required | Meaning |
|---|---|---|
| `root` | yes | Base folder. The service needs read access to it. |

`entity` is a folder under `root`, with the `{match}` placeholder, exactly as for S3.

## Safety rules for file sources

These rules protect people from receiving each other's files. The service enforces them; they cannot be turned off.

- `entity` **must** contain the placeholder. Without it, every subject would receive the same files.
- The subject id cannot contain `/`, `\` or `..`.
- The folder always ends with `/`, so `42` never matches `420`.
- For a local folder, a path that leaves `root` is refused and symbolic links are ignored.

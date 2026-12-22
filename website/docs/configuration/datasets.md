# Datasets and categories

The configuration file describes **what to export**. It is a YAML file read at startup. This page explains the
`categories` part; [Sources](./sources.md) explains where the data lives and [Decryption](./decryption.md) how to read encrypted fields.

## A complete example

```yaml
sources:
  - name: shop
    type: postgres
    connection:
      url: ${SHOP_DB_URL}
      username: ${SHOP_DB_USER}
      password: ${SHOP_DB_PASSWORD}

categories:
  - name: account
    label: Your account
    dataset:
      source: shop
      entity: customers
      match: id
      exclude: [password_hash]
      alias:
        full_name: name
        created_at: registered on
      children:
        - name: orders
          entity: orders
          match: customer_id
          parent: id
          exclude: [customer_id]
          children:
            - name: items
              entity: order_items
              match: order_id
              parent: id
              exclude: [order_id]
```

For subject `42`, this produces one record of the customer, with their `orders` nested inside it, and the `items` of each order nested inside each order.

## Categories

| Key | Required | Meaning |
|---|---|---|
| `name` | yes | Technical name. Appears in the export status (`exportedCategories`). |
| `label` | yes | The name the person reads. It becomes the folder name and the title in the archive. |
| `dataset` | yes | Where the data is and how to find it. |

Choose labels for people ("Your orders"), not for developers ("orders_table").

## Dataset keys

| Key | Required | Meaning |
|---|---|---|
| `source` | root: yes | Name of a source declared under `sources`. A child uses its parent's source unless it sets its own. |
| `entity` | yes | What to read in the source: a table, a collection, or a folder (see [Sources](./sources.md)). |
| `match` | yes | The field that holds the subject id. For a child: the field that points to the parent. |
| `parent` | children only | The field of the **parent** record whose value is looked up in the child's `match` field. |
| `exclude` | no | List of fields to leave out of the archive. |
| `alias` | no | Map `field: readable name`. Renames fields in the archive. |
| `decrypt` | no | Map `field: decryptor name`. See [Decryption](./decryption.md). |
| `children` | no | Datasets nested inside each record. Each child needs a `name`. |

## How records are found

- **Root dataset**: records where the `match` field equals the subject id.
- **Child dataset**: for each parent record, records where the child's `match` field equals the parent's `parent` field.

In the example, `orders` are the rows of `orders` whose `customer_id` equals the customer's `id`.

## Exclusions and aliases

- `exclude` removes sensitive or internal fields: password hashes, internal scores, technical keys.
- A field can be excluded and still be used as a join key: exclusions are applied **after** children are read.
- `alias` renames a field only in the archive. Use it to replace technical names by words the person understands.

:::warning Exclude what the person must not receive
Habeas exports **every field** of the records it reads, except those you exclude. Review each dataset and
exclude fields that are internal, or that contain data about other people.
:::

## Rules checked at startup

The service refuses to start, with a message naming the problem, when:

- a key is unknown (`exlude` instead of `exclude`) or appears twice;
- a dataset uses a source or a decryptor that is not declared;
- two sources, or two decryptors, have the same name;
- a child dataset has no `parent`;
- an environment variable used in the file is not set.

## Ask an LLM to write the configuration

import LlmPrompt from '@site/src/components/LlmPrompt';

<LlmPrompt
  title="Prompt: generate an export configuration"
  copyLabel="Copy for your LLM"
  copiedLabel="Copied"
  prompt={`You write the YAML configuration of Habeas, a service that exports the personal data of one person (GDPR art. 15 and 20).

Output only valid YAML, with these top-level keys: sources, decryptors (optional), categories.

sources: list of {name, type, connection}. Types: postgres (url, username, password), mongodb (url, database),
s3 (region, access-key, secret-key, bucket, endpoint optional), filesystem (root).
Values of connection and settings may use \${ENV_VAR}. Never write a real secret.

categories: list of {name, label, dataset}. label is a short title a non-technical person understands.
dataset keys: source (required on the root; children inherit it), entity (table, collection or folder),
match (field holding the subject id; for a child, the field pointing to the parent), parent (children only: the
parent field matched against the child's match), exclude (list), alias (map field -> readable name),
decrypt (map field -> decryptor name), children (list of datasets, each with a name).

Rules:
- Exclude password hashes, tokens, internal scores, technical flags and data about other people.
- Group tables by meaning for the person, not by table.
- For file sources (s3, filesystem), entity is a folder that contains the placeholder {match}, for example documents/{userId}/ with match: userId.
- Use only the keys listed above.

My data model:
<paste your tables, collections or folders here>`}
/>

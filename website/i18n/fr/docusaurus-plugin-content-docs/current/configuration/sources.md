# Sources

Une source est un stockage que Habeas lit. Déclarez chacune une fois sous `sources`, puis référencez-la par son `name` depuis les datasets.

```yaml
sources:
  - name: shop
    type: postgres
    connection:
      url: ${SHOP_DB_URL}
      username: ${SHOP_DB_USER}
      password: ${SHOP_DB_PASSWORD}
```

| Clé | Signification |
|---|---|
| `name` | Le nom que les datasets utilisent dans `source`. Doit être unique. |
| `type` | `postgres`, `mongodb`, `s3` ou `filesystem`. |
| `connection` | Réglages du type, ci-dessous. |

## Secrets et variables d'environnement

Écrivez `${NOM}` dans une valeur de `connection` pour la lire dans une variable d'environnement. Gardez mots de passe et clés hors du fichier.
Si une variable n'est pas définie, le service refuse de démarrer et nomme la variable (jamais sa valeur).

Donnez au service un accès en **lecture seule** à ce qu'il exporte.

## PostgreSQL

```yaml
- name: shop
  type: postgres
  connection:
    url: jdbc:postgresql://db:5432/shop
    username: exporter
    password: ${SHOP_DB_PASSWORD}
```

| Réglage | Obligatoire | Signification |
|---|---|---|
| `url` | oui | URL JDBC. |
| `username` | oui | Utilisateur de la base. |
| `password` | oui | Mot de passe. |

Dans un dataset, `entity` est une **table** et `match` une **colonne**. L'identifiant est comparé à la colonne quel que soit
son type (texte, entier, uuid).

> **Types de colonnes particuliers**
>
> Les types simples (texte, nombres, dates, booléens, décimaux) sont exportés tels quels. Les colonnes de types propres à PostgreSQL
> (tableaux, JSON) peuvent faire échouer la catégorie. Exposez ces données par une vue aux types simples.

## MongoDB

```yaml
- name: crm
  type: mongodb
  connection:
    url: mongodb://mongo:27017
    database: crm
```

| Réglage | Obligatoire | Signification |
|---|---|---|
| `url` | oui | Chaîne de connexion MongoDB. |
| `database` | oui | Base à lire. |

`entity` est une **collection** et `match` un **champ** des documents. Les documents et listes imbriqués restent imbriqués dans
`data.json` et sont aplatis en texte dans `data.csv`. Les identifiants (`ObjectId`) sont exportés en texte. Si `match` vaut `_id`,
l'identifiant de la personne peut être donné en texte hexadécimal de l'ObjectId.

## Bucket compatible S3

```yaml
- name: uploads
  type: s3
  connection:
    region: eu-west-1
    access-key: ${UPLOADS_ACCESS_KEY}
    secret-key: ${UPLOADS_SECRET_KEY}
    bucket: user-uploads
```

| Réglage | Obligatoire | Signification |
|---|---|---|
| `region` | oui | Région du bucket. |
| `access-key`, `secret-key` | oui | Identifiants avec droit de lecture. |
| `bucket` | oui | Nom du bucket. |
| `endpoint` | non | URL d'un serveur compatible S3 (MinIO et autres). Omettez-le pour Amazon S3. |

Pour les sources de fichiers, `entity` est un **dossier** qui contient le marqueur `{match}` :

```yaml
dataset:
  source: uploads
  entity: documents/{userId}/
  match: userId
```

Pour la personne `42`, tous les fichiers sous `documents/42/` sont exportés, sous-dossiers compris. Chaque fichier devient un
enregistrement avec les champs `file` (copié dans l'archive), `size` et `lastModified`. Voir [Format de l'archive](../archive-format.md).

## Dossier local

```yaml
- name: disk
  type: filesystem
  connection:
    root: /data/files
```

| Réglage | Obligatoire | Signification |
|---|---|---|
| `root` | oui | Dossier de base. Le service doit pouvoir le lire. |

`entity` est un dossier sous `root`, avec le marqueur `{match}`, exactement comme pour S3.

## Règles de sécurité des sources de fichiers

Ces règles évitent que des personnes reçoivent les fichiers les unes des autres. Le service les applique ; on ne peut pas les désactiver.

- `entity` **doit** contenir le marqueur. Sans lui, toutes les personnes recevraient les mêmes fichiers.
- L'identifiant ne peut pas contenir `/`, `\` ni `..`.
- Le dossier se termine toujours par `/`, donc `42` ne correspond jamais à `420`.
- Pour un dossier local, un chemin qui sort de `root` est refusé et les liens symboliques sont ignorés.

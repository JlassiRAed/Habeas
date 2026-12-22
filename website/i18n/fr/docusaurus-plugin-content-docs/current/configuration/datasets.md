# Datasets et catégories

Le fichier de configuration décrit **ce qu'il faut exporter**. C'est un fichier YAML lu au démarrage. Cette page explique la partie
`categories` ; [Sources](./sources.md) explique où vivent les données et [Déchiffrement](./decryption.md) comment lire les champs chiffrés.

## Un exemple complet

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
    label: Votre compte
    dataset:
      source: shop
      entity: customers
      match: id
      exclude: [password_hash]
      alias:
        full_name: nom
        created_at: inscrit le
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

Pour la personne `42`, cela produit un enregistrement du client, avec ses `orders` imbriquées dedans, et les `items` de chaque commande imbriqués dans chaque commande.

## Catégories

| Clé | Obligatoire | Signification |
|---|---|---|
| `name` | oui | Nom technique. Apparaît dans le statut de l'export (`exportedCategories`). |
| `label` | oui | Le nom que lit la personne. Il devient le nom du dossier et le titre dans l'archive. |
| `dataset` | oui | Où sont les données et comment les retrouver. |

Choisissez des libellés pour les personnes (« Vos commandes »), pas pour les développeurs (« orders_table »).

## Clés d'un dataset

| Clé | Obligatoire | Signification |
|---|---|---|
| `source` | racine : oui | Nom d'une source déclarée sous `sources`. Un enfant utilise la source de son parent sauf s'il en indique une. |
| `entity` | oui | Ce qu'il faut lire dans la source : une table, une collection ou un dossier (voir [Sources](./sources.md)). |
| `match` | oui | Le champ qui contient l'identifiant de la personne. Pour un enfant : le champ qui pointe vers le parent. |
| `parent` | enfants seulement | Le champ de l'enregistrement **parent** dont la valeur est cherchée dans le champ `match` de l'enfant. |
| `exclude` | non | Liste de champs à laisser hors de l'archive. |
| `alias` | non | Table `champ: nom lisible`. Renomme des champs dans l'archive. |
| `decrypt` | non | Table `champ: nom du déchiffreur`. Voir [Déchiffrement](./decryption.md). |
| `children` | non | Datasets imbriqués dans chaque enregistrement. Chaque enfant a besoin d'un `name`. |

## Comment les enregistrements sont retrouvés

- **Dataset racine** : les enregistrements dont le champ `match` est égal à l'identifiant de la personne.
- **Dataset enfant** : pour chaque enregistrement parent, les enregistrements dont le champ `match` est égal au champ `parent` du parent.

Dans l'exemple, les `orders` sont les lignes de `orders` dont `customer_id` est égal à l'`id` du client.

## Exclusions et alias

- `exclude` retire les champs sensibles ou internes : empreintes de mots de passe, scores internes, clés techniques.
- Un champ peut être exclu et servir quand même de clé de jointure : les exclusions sont appliquées **après** la lecture des enfants.
- `alias` renomme un champ seulement dans l'archive. Servez-vous-en pour remplacer des noms techniques par des mots que la personne comprend.

:::warning Excluez ce que la personne ne doit pas recevoir
Habeas exporte **chaque champ** des enregistrements qu'il lit, sauf ceux que vous excluez. Relisez chaque dataset et
excluez les champs internes, ou qui contiennent des données sur d'autres personnes.
:::

## Règles vérifiées au démarrage

Le service refuse de démarrer, avec un message qui nomme le problème, quand :

- une clé est inconnue (`exlude` au lieu de `exclude`) ou apparaît deux fois ;
- un dataset utilise une source ou un déchiffreur qui n'est pas déclaré ;
- deux sources, ou deux déchiffreurs, ont le même nom ;
- un dataset enfant n'a pas de `parent` ;
- une variable d'environnement utilisée dans le fichier n'est pas définie.

## Demander à un LLM d'écrire la configuration

import LlmPrompt from '@site/src/components/LlmPrompt';

<LlmPrompt
  title="Prompt : générer une configuration d'export"
  copyLabel="Copier pour votre LLM"
  copiedLabel="Copié"
  prompt={`Tu écris la configuration YAML de Habeas, un service qui exporte les données personnelles d'une personne (RGPD art. 15 et 20).

Réponds uniquement avec du YAML valide, avec ces clés de premier niveau : sources, decryptors (optionnel), categories.

sources : liste de {name, type, connection}. Types : postgres (url, username, password), mongodb (url, database),
s3 (region, access-key, secret-key, bucket, endpoint optionnel), filesystem (root).
Les valeurs de connection et de settings peuvent utiliser \${VARIABLE_ENV}. N'écris jamais de vrai secret.

categories : liste de {name, label, dataset}. label est un titre court qu'une personne non technique comprend.
Clés d'un dataset : source (obligatoire à la racine ; les enfants l'héritent), entity (table, collection ou dossier),
match (champ qui contient l'identifiant de la personne ; pour un enfant, le champ qui pointe vers le parent), parent (enfants
seulement : le champ du parent comparé au match de l'enfant), exclude (liste), alias (table champ -> nom lisible),
decrypt (table champ -> nom du déchiffreur), children (liste de datasets, chacun avec un name).

Règles :
- Exclus les empreintes de mots de passe, les jetons, les scores internes, les drapeaux techniques et les données sur d'autres personnes.
- Regroupe les tables par sens pour la personne, pas par table.
- Pour les sources de fichiers (s3, filesystem), entity est un dossier qui contient le marqueur {match}, par exemple documents/{userId}/ avec match: userId.
- N'utilise que les clés listées ci-dessus.

Mon modèle de données :
<colle ici tes tables, collections ou dossiers>`}
/>

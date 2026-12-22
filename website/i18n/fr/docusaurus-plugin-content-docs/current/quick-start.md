# Démarrage rapide

Vous allez lancer une démo complète avec Docker et exporter les données d'un client. Comptez environ cinq minutes.

## Avant de commencer

- Docker avec Docker Compose.
- Le dépôt cloné sur votre machine.

## 1. Lancer la démo

```bash
cd examples/01-relational-postgres
docker compose up -d --build
```

Cela démarre une base PostgreSQL avec des données de démo, un émulateur d'Azure Blob Storage (où les archives sont stockées) et le
service Habeas sur `http://localhost:8080`. Le premier démarrage construit l'image du service, ce qui prend quelques minutes.

## 2. Demander un export

```bash
curl -s -X POST http://localhost:8080/exports \
  -H "X-Api-Key: demo-api-key" \
  -H "Content-Type: application/json" \
  -d '{"subjectId":"42"}'
```

La réponse contient un `exportId` :

```json
{"exportId":"01610c87-5705-417d-811e-845230455bde","status":"PENDING","exportedCategories":[],"failedCategories":[]}
```

## 3. Attendre la fin

```bash
curl -s -H "X-Api-Key: demo-api-key" http://localhost:8080/exports/<exportId>
```

Recommencez jusqu'à ce que `status` vaille `COMPLETED`. Cela prend en général quelques secondes.

## 4. Télécharger l'archive

```bash
curl -s -H "X-Api-Key: demo-api-key" http://localhost:8080/exports/<exportId>/download -o export.zip
```

L'archive contient :

```text
README.txt
manifest.json
your-account/data.json
your-account/data.csv
```

## 5. Arrêter la démo

```bash
docker compose down -v
```

## Pour continuer

- Regardez le fichier qui a piloté cet export : `examples/01-relational-postgres/export-config.yml`, expliqué dans [Datasets](./configuration/datasets.md).
- Essayez les autres [exemples](./examples.md) : MongoDB, fichiers, plusieurs stockages à la fois, champs chiffrés.

:::note Valeurs de démo
La clé d'API `demo-api-key` et tous les mots de passe des exemples sont des valeurs de démo publiques. Ne les réutilisez jamais.
:::

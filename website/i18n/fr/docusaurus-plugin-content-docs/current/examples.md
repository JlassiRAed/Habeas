# Exemples

Le dépôt contient des exemples complets et exécutables dans le dossier `examples/`. Chacun a son propre `docker-compose.yml`
avec tout le nécessaire (stockages, données de démo, le service), un `export-config.yml` et un README.

```bash
cd examples/<exemple>
docker compose up -d --build
```

Demandez ensuite un export comme dans le [Démarrage rapide](./quick-start.md) (clé d'API `demo-api-key`, personne `42`).
Arrêtez avec `docker compose down -v`.

| Exemple | Montre | Stockages |
|---|---|---|
| `01-relational-postgres` | Des tables liées imbriquées dans le résultat (client, commandes, lignes) | PostgreSQL |
| `02-nosql-mongodb` | Des documents avec des structures imbriquées | MongoDB |
| `03-blob-storage-s3` | Des fichiers copiés dans l'archive | S3 (S3Mock en local) |
| `04-multi-source` | Un export construit depuis trois stockages, et la reprise quand l'un est en panne | PostgreSQL, MongoDB, S3 |
| `05-encrypted-data` | Des champs chiffrés lus en clair | PostgreSQL |
| `08-local-files` | Des fichiers lus depuis un dossier | Disque local |

Chaque exemple démarre aussi une base PostgreSQL pour l'historique du service et un émulateur Azure Blob Storage
(Azurite) pour les archives.

Tous les exemples utilisent des identifiants et clés de démo publics. Ils servent seulement à apprendre.

## Vérifier un exemple automatiquement

`examples/smoke-test.sh <exemple>` démarre un exemple, exporte la personne `42` et vérifie que l'archive contient les fichiers attendus.

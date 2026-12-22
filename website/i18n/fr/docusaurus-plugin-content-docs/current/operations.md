# Exploitation

Comment configurer et faire tourner le service.

## Ce qu'il faut

| Composant | Rôle |
|---|---|
| Le service Habeas | Java 23. Construisez l'image avec le `Dockerfile` à la racine du dépôt. |
| Une **base PostgreSQL** pour le service lui-même | Stocke l'historique des exports et la file des jobs. Elle ne contient **aucune** donnée personnelle. |
| Un **stockage privé d'archives** | Azure Blob Storage (Azurite en local). Les archives y restent jusqu'à leur expiration. |
| Vos sources de données | Accès en lecture seule. |

## Variables d'environnement

| Variable | Obligatoire | Défaut | Signification |
|---|---|---|---|
| `EXPORT_API_KEY` | oui | | La clé que les appelants envoient dans `X-Api-Key`. Le service refuse de démarrer sans elle. |
| `EXPORT_DB_URL` | oui | | URL JDBC de la base du service, par exemple `jdbc:postgresql://db:5432/export_engine`. |
| `EXPORT_DB_USER` | oui | | Utilisateur de la base du service. |
| `EXPORT_DB_PASSWORD` | oui | | Mot de passe de la base du service. |
| `EXPORT_AZURE_CONNECTION_STRING` | oui | | Chaîne de connexion du stockage d'archives. |
| `EXPORT_AZURE_CONTAINER` | non | `exports` | Conteneur où les archives sont stockées. Créé s'il manque. |
| `EXPORT_CONFIG_FILE` | non | `/config/export.yml` | Chemin du fichier de configuration YAML. |
| `EXPORT_WORK_DIRECTORY` | non | dossier temporaire du système | Dossier où les archives sont assemblées avant stockage. |

Les variables utilisées dans le fichier YAML (`${SHOP_DB_PASSWORD}` et autres) doivent aussi être définies.

## Réglages

Ils peuvent être remplacés par des variables d'environnement (`EXPORT_RETENTION=3d`) ou des propriétés Spring Boot.

| Réglage | Défaut | Signification |
|---|---|---|
| `export.max-attempts` | `3` | Tentatives échouées permises par catégorie avant que l'export soit `FAILED`. |
| `export.link-validity` | `1h` | Durée de validité d'un lien de téléchargement temporaire. |
| `export.retention` | `7d` | Durée de conservation d'une archive après la fin de l'export. |
| `export.expiry-schedule` | `0 * * * *` | Quand les archives expirées sont cherchées et supprimées (cron, toutes les heures par défaut). |
| `jobrunr.jobs.default-number-of-retries` | `10` | Nombre de reprises d'un job. Doit être **au moins** égal à `export.max-attempts` ; sinon le service refuse de démarrer. |

Gardez la conservation aussi courte que vos obligations légales le permettent : les archives contiennent des données personnelles.

## Échecs et reprises

- Si une catégorie échoue (stockage injoignable, valeur impossible à déchiffrer), les autres catégories sont quand même exportées.
- Le job est réessayé avec un délai croissant. Seules les catégories pas encore exportées sont refaites.
- Après `export.max-attempts` tentatives échouées d'une catégorie, l'export devient `FAILED`.
- Une demande pour une personne qui a déjà un export non terminé renvoie cet export.

## Sécurité

- **Clé d'API** : chaque appel la demande. Utilisez une valeur longue et aléatoire, gardée dans un gestionnaire de secrets. Changez-la en redémarrant le service avec une nouvelle valeur.
- **Réseau** : exposez le service seulement à votre propre application, jamais à l'internet public.
- **Archives privées** : elles sont dans un conteneur privé. Le téléchargement passe par l'API, ou par un lien temporaire en lecture seule qui donne accès à une seule archive.
- **Aucune donnée personnelle dans les logs, les jobs ou l'historique** : seulement des identifiants de personnes, d'exports et des statuts.
- **Moindre privilège** : donnez au service un accès en lecture seule à vos sources de données.
- **Identité** : Habeas ne vérifie pas qui demande. Faites-le avant d'appeler `POST /exports`.
- **Audit** : chaque demande, fin d'export, téléchargement, création de lien et expiration est enregistré dans l'historique des exports.

## Dimensionnement et limites

- Les archives sont assemblées sur le disque local du service (`EXPORT_WORK_DIRECTORY`). Prévoyez la place du plus gros export, fichiers joints compris. Il n'y a pas de limite de taille.
- Avec plusieurs instances du service, donnez-leur un dossier de travail partagé, sinon une reprise peut démarrer sur une instance qui n'a pas les catégories déjà écrites.
- Les enregistrements de chaque catégorie sont lus en mémoire avant d'être écrits.

## Lancer avec Docker

```bash
docker build -t habeas .
docker run -p 8080:8080 \
  -v ./export.yml:/config/export.yml:ro \
  -e EXPORT_API_KEY=... -e EXPORT_DB_URL=... -e EXPORT_DB_USER=... -e EXPORT_DB_PASSWORD=... \
  -e EXPORT_AZURE_CONNECTION_STRING=... \
  habeas
```

Pour une installation complète qui fonctionne avec toutes ses dépendances, copiez l'un des [exemples](./examples.md).

---
slug: /
---

# Habeas

Habeas est un service qui répond à une seule demande : **« donne-moi toutes les données personnelles que tu détiens sur
cette personne »** (RGPD, articles 15 et 20).

Vous envoyez un identifiant d'utilisateur. Habeas lit les données de cette personne dans vos stockages, construit une archive ZIP
claire (fichiers JSON et CSV, plus les fichiers qu'elle a déposés), la conserve dans un stockage privé et vous permet de la télécharger.

## Ce que fait Habeas

- **Lit plusieurs types de stockage** : PostgreSQL, MongoDB, buckets compatibles S3, dossiers locaux.
- **Ne demande aucun code** : vous décrivez vos données dans un seul fichier YAML.
- **Travaille en arrière-plan** : la demande répond tout de suite, l'export est construit par un job.
- **Résiste aux pannes** : si un stockage est indisponible, les autres catégories sont quand même exportées et seules les manquantes sont réessayées.
- **Produit un résultat lisible** : des catégories nommées pour les personnes, pas des tables ou des bases.
- **Protège le résultat** : l'archive est privée, le téléchargement demande une clé d'API, et les archives sont supprimées après une durée de conservation.
- **Déchiffre les champs** que votre application a stockés chiffrés.

## Ce que Habeas ne fait pas

- Il ne **vérifie pas qui demande**. Votre application doit vérifier l'identité de la personne avant de demander un export.
- Il n'**envoie pas l'archive** à la personne (email, etc.). Votre application la télécharge, ou crée un lien de courte durée, puis la remet.
- Il n'exporte **que ce que vous déclarez** dans la configuration. L'export est aussi complet que votre configuration.

## Comment lire cette documentation

| Vous voulez | Lisez |
|---|---|
| Essayer en cinq minutes | [Démarrage rapide](./quick-start.md) |
| Comprendre le vocabulaire | [Concepts](./concepts.md) |
| Décrire vos données | [Datasets](./configuration/datasets.md), [Sources](./configuration/sources.md), [Déchiffrement](./configuration/decryption.md) |
| Appeler le service | [API REST](./api.md) |
| Savoir ce que reçoit la personne | [Format de l'archive](./archive-format.md) |
| L'exploiter en production | [Exploitation](./operations.md) |
| Résoudre un problème | [Dépannage](./troubleshooting.md) |
| Utiliser un assistant IA | [Utiliser un LLM](./llm.md) |

> **Vous utilisez un assistant IA ?**
>
> Chaque page importante a un bloc **Copier pour votre LLM**, et toute la documentation est disponible en texte brut à
> `/fr/llms-full.txt`. Voir [Utiliser un LLM](./llm.md).

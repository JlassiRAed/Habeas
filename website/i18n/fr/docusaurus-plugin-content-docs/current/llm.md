# Utiliser un LLM

Cette documentation est écrite pour être lue par des personnes **et** par des assistants IA. Vous n'avez pas à expliquer Habeas à votre
assistant : donnez-lui la documentation, puis demandez ce dont vous avez besoin.

## Donner toute la documentation à votre assistant

La documentation complète est publiée en texte brut, dans chaque langue :

| Fichier | Contenu |
|---|---|
| `/fr/llms.txt` | La liste des pages, avec leurs liens. |
| `/fr/llms-full.txt` | Toutes les pages dans un seul fichier, prêt à coller ou à joindre à une conversation. |

Pour l'anglais, utilisez `/llms.txt` et `/llms-full.txt`.

## Copier un prompt prêt à l'emploi

Les pages avec un bloc **Copier pour votre LLM** donnent un prompt qui contient déjà les règles dont votre assistant a besoin :

- [Datasets et catégories](./configuration/datasets.md) : générer la configuration YAML à partir du schéma de votre base.
- [API REST](./api.md) : écrire un client dans votre langage.
- [Dépannage](./troubleshooting.md) : diagnostiquer un problème.

## Un bloc de contexte général

Collez ceci au début d'une conversation, puis posez votre question.

import LlmPrompt from '@site/src/components/LlmPrompt';

<LlmPrompt
  title="Contexte : ce qu'est Habeas et comment il fonctionne"
  copyLabel="Copier pour votre LLM"
  copiedLabel="Copié"
  prompt={`Habeas est un service autonome (Java, API REST, configuration YAML) qui exporte les données personnelles d'une personne
(RGPD art. 15 et 20) depuis des stockages hétérogènes vers une archive ZIP.

Déroulement : POST /exports {"subjectId"} -> job en arrière-plan -> GET /exports/{id} jusqu'à COMPLETED -> GET /exports/{id}/download (ZIP)
ou POST /exports/{id}/download-link (lien temporaire en lecture seule). En-tête X-Api-Key sur chaque appel.
Statuts : PENDING, IN_PROGRESS, PARTIALLY_FAILED, COMPLETED, FAILED, EXPIRED.

Configuration (YAML) : sources (postgres, mongodb, s3, filesystem), decryptors (aes-gcm), categories. Une catégorie a un
name, un label lu par la personne, et un dataset : source, entity (table, collection ou dossier avec {match}), match, parent
(enfants), exclude, alias, decrypt, children. Les marqueurs \${ENV} sont permis dans les valeurs de connection et de settings.

Archive : README.txt, manifest.json, un dossier par catégorie avec data.json (imbriqué), data.csv (premier niveau) et files/.

Limites : Habeas ne vérifie pas l'identité de la personne qui demande et ne remet pas l'archive. Il n'exporte que ce que la
configuration déclare. Les archives sont supprimées après export.retention (7 jours par défaut).

Documentation complète : /fr/llms-full.txt`}
/>

## Bonnes pratiques avec un assistant

- **Ne collez jamais de secret** : ni mot de passe, ni clé d'API, ni clé de chiffrement. Utilisez des marqueurs `${VARIABLE}`.
- **Ne collez jamais de vraies données personnelles** : utilisez des exemples inventés quand vous demandez de l'aide sur des logs ou des archives.
- **Vérifiez le résultat** : relisez vous-même chaque liste `exclude`. Un export donne à une personne ses propres données, et seulement les siennes.

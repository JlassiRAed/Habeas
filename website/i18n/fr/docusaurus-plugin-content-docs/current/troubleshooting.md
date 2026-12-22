# Dépannage

## Le service ne démarre pas

Le message dans les logs nomme le problème. Les plus courants :

| Le message contient | Cause et correction |
|---|---|
| `an API key is required` | `EXPORT_API_KEY` n'est pas définie ou est vide. |
| `environment variable 'X' is not set` | Un `${X}` du fichier YAML n'a pas de valeur. Définissez-la, ou retirez le marqueur. |
| `unsupported type` | Le `type` d'une source ou d'un déchiffreur est faux. Le message liste les types supportés. |
| `unknown source(s)` / `unknown decryptor(s)` | Un dataset nomme quelque chose qui n'est pas déclaré dans `sources` ou `decryptors`. |
| `every child dataset needs a parent field` | Il manque `parent` à un dataset enfant. |
| `must be at least export.max-attempts` | Augmentez `jobrunr.jobs.default-number-of-retries` ou baissez `export.max-attempts`. |
| `invalid configuration` et un nom de clé | Une clé est inconnue ou en double. Vérifiez l'orthographe. |

## Appels à l'API

| Vous obtenez | Cause |
|---|---|
| `401` | `X-Api-Key` absente ou incorrecte. |
| `400` | `subjectId` absent ou vide. |
| `404` | L'`exportId` n'existe pas. |
| `409` au téléchargement | L'export n'est pas encore `COMPLETED`. Continuez à interroger le statut. |
| `410` au téléchargement | L'archive a expiré ou a été supprimée. Demandez un nouvel export. |

## L'export ne se termine pas

| Statut | Signification et correction |
|---|---|
| `PENDING` longtemps | Le job n'a pas démarré. Vérifiez que le service tourne et joint sa base. |
| `IN_PROGRESS` ou `PARTIALLY_FAILED` | Une catégorie échoue et est réessayée. Vérifiez que le stockage est joignable et que les identifiants sont valides. Le statut liste les `failedCategories`. |
| `FAILED` | Une catégorie a échoué `export.max-attempts` fois. Corrigez la cause, puis demandez un nouvel export. |

L'API vous dit **quelles** catégories échouent. Le type d'erreur de chaque échec (par exemple `FetchException` pour un stockage
injoignable, `DecryptionException` pour une valeur impossible à déchiffrer) est enregistré dans la colonne `reason` de la table
`export_events` de la base du service. Aucune donnée personnelle n'y est jamais enregistrée.

## L'archive est vide ou incomplète

- Une catégorie **sans enregistrement** apparaît avec un `data.json` vide : le champ `match` n'est pas égal à l'identifiant de la personne
  dans vos données. Vérifiez le nom du champ et le format de l'identifiant.
- Un champ manque : il est listé dans `exclude`.
- Un fichier manque : vérifiez que `entity` est le bon dossier, avec `{match}` remplacé par l'identifiant.
- Une valeur est encore chiffrée : le champ n'est pas listé dans `decrypt`.

## Démos locales

- Azurite doit être une version récente (les exemples utilisent `3.38.0`). Les versions plus anciennes refusent le client avec `InvalidHeaderValue`.
- Un autre programme utilise déjà le port `8080` : arrêtez-le, ou changez le port publié dans le `docker-compose.yml`.

import LlmPrompt from '@site/src/components/LlmPrompt';

<LlmPrompt
  title="Prompt : diagnostiquer un problème"
  copyLabel="Copier pour votre LLM"
  copiedLabel="Copié"
  prompt={`J'utilise Habeas, un service qui exporte les données personnelles d'une personne dans un ZIP (API REST, configuration YAML).

Faits sur lesquels tu peux t'appuyer :
- Statuts : PENDING, IN_PROGRESS, PARTIALLY_FAILED (une catégorie a échoué, les autres sont gardées, réessai), COMPLETED, FAILED (une catégorie
  a échoué export.max-attempts fois, 3 par défaut), EXPIRED (archive supprimée après export.retention, 7 jours par défaut).
- Erreurs de l'API : 401 X-Api-Key absente ou fausse, 400 subjectId vide, 404 export inconnu, 409 archive pas prête, 410 archive expirée.
- Le service refuse de démarrer sur : EXPORT_API_KEY absente, variable \${ENV} du YAML non définie, clé YAML inconnue ou en double,
  source ou déchiffreur inconnu, dataset enfant sans parent, jobrunr.jobs.default-number-of-retries inférieur à export.max-attempts.
- Une catégorie avec un échec de déchiffrement échoue en entier ; le texte chiffré n'est jamais exporté.

Mon problème :
<décris ce que tu as fait et ce que tu vois>

Ma configuration YAML (sans les secrets) :
<colle-la>

Lignes de log utiles (sans données personnelles) :
<colle-les>

Dis-moi la cause la plus probable et la modification exacte à faire.`}
/>

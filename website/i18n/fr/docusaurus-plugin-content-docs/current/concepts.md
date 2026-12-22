# Concepts

## Personne concernée (subject)

La **personne concernée** (le *subject*) est la personne dont les données sont exportées. Vous l'identifiez par un **identifiant** :
le même que dans vos systèmes (identifiant utilisateur, numéro client). Habeas ne conserve jamais de donnée personnelle dans son propre
historique, seulement cet identifiant.

## Export

Un **export** est une demande pour une personne. Il a un `exportId` et un **statut** :

| Statut | Signification |
|---|---|
| `PENDING` | Demandé, rien n'est encore exporté. |
| `IN_PROGRESS` | Certaines catégories sont exportées. |
| `PARTIALLY_FAILED` | Au moins une catégorie a échoué et sera réessayée. Les autres sont conservées. |
| `COMPLETED` | Toutes les catégories sont exportées. L'archive peut être téléchargée. |
| `FAILED` | Une catégorie a échoué trop de fois. Aucune archive n'est disponible. |
| `EXPIRED` | L'archive a été supprimée après la durée de conservation. |

Si vous demandez un export pour une personne qui a déjà un export non terminé, vous recevez l'**export existant**.
Deux demandes simultanées ne créent jamais deux exports.

## Catégorie

Une **catégorie** est un groupe de données qui a du sens pour la personne : « Votre compte », « Vos commandes », « Documents que vous avez déposés ».
Chaque catégorie devient un dossier dans l'archive. Vous définissez les catégories dans la configuration.

## Dataset

Un **dataset** indique où se trouvent les données d'une catégorie et comment retrouver les lignes d'une personne. Un dataset peut avoir des
**enfants** (par exemple les commandes, puis les lignes de chaque commande), qui sont imbriqués dans le résultat.

## Source

Une **source** est un stockage que Habeas sait lire : une base PostgreSQL, une base MongoDB, un bucket S3, un dossier d'un disque.
Vous déclarez les sources une fois, puis vous y faites référence par leur nom depuis les datasets.

## Déchiffreur (decryptor)

Un **déchiffreur** remet en clair, pour les champs choisis, les valeurs que votre application a stockées chiffrées.

## Vie d'un export

1. Votre application appelle `POST /exports` avec l'identifiant. Le service enregistre la demande et répond immédiatement.
2. Un job en arrière-plan lit chaque catégorie, l'une après l'autre, et construit l'archive.
3. Si une catégorie échoue (stockage injoignable, valeur impossible à déchiffrer), les autres catégories sont quand même exportées.
   Le job est réessayé ; **seules les catégories manquantes** sont refaites.
4. Quand toutes les catégories sont exportées, l'archive est stockée en privé et le statut devient `COMPLETED`.
5. Votre application télécharge l'archive, ou demande un lien de courte durée, et la remet à la personne.
6. Après la durée de conservation (7 jours par défaut), l'archive est supprimée et le statut devient `EXPIRED`.

Chaque étape est écrite dans un historique en ajout seul (qui a demandé, quelle catégorie a réussi, quand l'archive a été
téléchargée). Cet historique ne garde que des identifiants et des statuts, jamais de donnée personnelle.

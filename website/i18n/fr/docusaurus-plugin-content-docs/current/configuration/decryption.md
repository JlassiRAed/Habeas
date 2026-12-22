# Déchiffrement

Votre application peut stocker certains champs chiffrés (numéro d'identité, téléphone). La personne a le droit de lire ses propres
données : Habeas peut donc déchiffrer ces champs pendant l'export. Les valeurs n'apparaissent en clair que dans l'archive.

## Déclarer un déchiffreur

```yaml
decryptors:
  - name: app-key
    type: aes-gcm
    settings:
      key: ${EXPORT_ENCRYPTION_KEY}
```

| Clé | Signification |
|---|---|
| `name` | Le nom que les datasets utilisent dans `decrypt`. Doit être unique. |
| `type` | `aes-gcm`. |
| `settings` | Réglages du type, ci-dessous. `${NOM}` lit une variable d'environnement. |

## L'utiliser dans un dataset

```yaml
dataset:
  source: shop
  entity: customers
  match: id
  decrypt:
    national_id: app-key
    phone: app-key
```

Seuls les champs listés sont déchiffrés. Une valeur `null` reste `null`. Les enfants peuvent avoir leur propre `decrypt`.

## aes-gcm

AES en mode GCM, avec l'implémentation standard de Java. Habeas n'implémente aucune cryptographie lui-même.

| Réglage | Obligatoire | Signification |
|---|---|---|
| `key` | oui | La clé, encodée en Base64. Elle doit faire 16, 24 ou 32 octets (AES-128, 192 ou 256). |

Chaque valeur chiffrée doit être stockée comme **texte Base64** (ou octets bruts) composé de :

```text
IV de 12 octets  |  données chiffrées  |  tag d'authentification de 16 octets
```

Voici comment votre application peut produire une valeur compatible en Java :

```java
byte[] iv = new byte[12];
new SecureRandom().nextBytes(iv);                       // un nouvel IV pour chaque valeur
Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

byte[] stored = ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array();
String column = Base64.getEncoder().encodeToString(stored);
```

La valeur déchiffrée est lue comme du texte UTF-8.

## Quand le déchiffrement échoue

Si une valeur ne peut pas être déchiffrée (mauvaise clé, données altérées, valeur qui n'est pas du Base64), la **catégorie entière échoue**.
Habeas n'exporte jamais le texte chiffré comme s'il était la réponse. L'échec est visible dans le statut de l'export.

Les messages d'erreur nomment le déchiffreur, jamais la clé ni la valeur.

## Clés

- Mettez la clé dans votre gestionnaire de secrets et injectez-la comme variable d'environnement.
- Ne commitez jamais une clé. Les clés des exemples sont des valeurs de démo publiques.
- Si vous changez la clé de votre application, le service a besoin de la clé qui a chiffré les données stockées.

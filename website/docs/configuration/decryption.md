# Decryption

Your application may store some fields encrypted (national id, phone number). The person has the right to read their
own data, so Habeas can decrypt these fields while exporting. The values appear in clear text in the archive only.

## Declare a decryptor

```yaml
decryptors:
  - name: app-key
    type: aes-gcm
    settings:
      key: ${EXPORT_ENCRYPTION_KEY}
```

| Key | Meaning |
|---|---|
| `name` | The name datasets use in `decrypt`. Must be unique. |
| `type` | `aes-gcm`. |
| `settings` | Settings of the type, below. `${NAME}` reads an environment variable. |

## Use it in a dataset

```yaml
dataset:
  source: shop
  entity: customers
  match: id
  decrypt:
    national_id: app-key
    phone: app-key
```

Only the listed fields are decrypted. A value that is `null` stays `null`. Children can have their own `decrypt`.

## aes-gcm

AES in GCM mode, using the standard implementation of Java. Habeas implements no cryptography of its own.

| Setting | Required | Meaning |
|---|---|---|
| `key` | yes | The key, encoded in Base64. It must be 16, 24 or 32 bytes long (AES-128, 192 or 256). |

Each encrypted value must be stored as **Base64 text** (or raw bytes) made of:

```text
12-byte IV  |  ciphertext  |  16-byte authentication tag
```

Here is how your application can produce a compatible value in Java:

```java
byte[] iv = new byte[12];
new SecureRandom().nextBytes(iv);                       // a new IV for every value
Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

byte[] stored = ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array();
String column = Base64.getEncoder().encodeToString(stored);
```

The decrypted value is read as UTF-8 text.

## When decryption fails

If a value cannot be decrypted (wrong key, altered data, a value that is not Base64), the **whole category fails**.
Habeas never exports the encrypted text as if it were the answer. The failure is visible in the export status.

Error messages name the decryptor, never the key and never the value.

## Keys

- Put the key in your secret manager and inject it as an environment variable.
- Never commit a key. The keys in the examples are public demo values.
- If you rotate your application's key, the service needs the key that encrypted the stored data.

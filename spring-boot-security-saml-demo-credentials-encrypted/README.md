[← Sample Catalog](../README.md#sample-catalog) · [Library Guide: Certificates & Key Rotation](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/how-to/certificates-and-key-rotation.md)

# Credentials Loader & Encrypted Assertions Demo (`spring-boot-security-saml-demo-credentials-encrypted`)

Demonstrates hardened credential loading via `Saml2CredentialLoader` (password-protected PKCS#8 PEM private keys and PKCS#12 keystores), key-strength & keypair-match enforcement, ECDSA-SHA256 IdP signatures, and XML-encrypted SAML 2.0 assertions (`AES-256-GCM` + `RSA-OAEP`).

- **Dependency:** `spring-boot-security-saml-starter`
- **Activation:** Automatic via starter + `saml.sso.credentials.*` properties
- **Key Files:** [`CredentialsEncryptedDemoApplication.java`](src/main/java/com/github/ulisesbocchio/demo/CredentialsEncryptedDemoApplication.java), [`application.yml`](src/main/resources/application.yml), [`CredentialsEncryptedDemoApplicationTests.java`](src/test/java/com/github/ulisesbocchio/demo/CredentialsEncryptedDemoApplicationTests.java)

## What It Demonstrates

- [`application.yml`](src/main/resources/application.yml) enforces `min-rsa-key-bits: 2048`, `min-ec-key-bits: 256`, and `verify-key-pair-match: true`.
- `VaultController` exposes `GET /vault`, reading the decrypted assertion's `clearance` attribute via `Saml2UserDetails#getFirstAttributeAsString("clearance")`.
- [`CredentialsEncryptedDemoApplicationTests`](src/test/java/com/github/ulisesbocchio/demo/CredentialsEncryptedDemoApplicationTests.java) generates ephemeral keys at runtime (zero committed keys) and verifies:
  - Loading an SP decryption credential from a passphrase-encrypted PKCS#8 PEM key + X.509 certificate via `Saml2CredentialLoader#loadDecryptionCredential(...)`
  - Loading an SP signing credential from a PKCS#12 keystore via `Saml2CredentialLoader#loadSigningCredentialFromKeyStore(...)`
  - Receiving an ECDSA-signed (`InMemorySamlTestIdp.createEc(...)`) SAML `Response` whose inner `Assertion` is encrypted with AES-256-GCM + RSA-OAEP (`EncryptedAssertion` present in raw XML, plaintext `top-secret` absent)
  - Successful decryption and authentication at `/login/saml2/sso/vault`, returning `decrypted-for:carol@example.org:top-secret` on `GET /vault`

## Running Tests

```bash
mvn -B -ntp -pl spring-boot-security-saml-demo-credentials-encrypted -am test
```

## Running Locally Against Your Own IdP

Provide your SP signing/decryption credentials and IdP metadata via Spring Boot properties or `Saml2CredentialLoader`, then start with:

```bash
mvn -pl spring-boot-security-saml-demo-credentials-encrypted spring-boot:run
```

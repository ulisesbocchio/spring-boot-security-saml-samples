[← Sample Catalog](../README.md#sample-catalog) · [Library Guide: Multi-IdP & Discovery](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/how-to/multi-idp-and-discovery.md)

# Multi-IdP Discovery Demo (`spring-boot-security-saml-demo-multi-idp`)

Demonstrates serving multiple SAML 2.0 Identity Providers from a single Service Provider with a custom discovery endpoint (`/idpselection`) and human-friendly IdP display names. Its integration test (`MultiIdpDemoApplicationTests`) also exercises wiring two IdPs behind a TTL-cached `RefreshingRelyingPartyRegistrationRepository`.

- **Dependency:** `spring-boot-security-saml-starter`
- **Activation:** Automatic via starter + `saml.sso.discovery.enabled: true`
- **Key Files:** [`MultiIdpDemoApplication.java`](src/main/java/com/github/ulisesbocchio/demo/MultiIdpDemoApplication.java), [`application.yml`](src/main/resources/application.yml), [`MultiIdpDemoApplicationTests.java`](src/test/java/com/github/ulisesbocchio/demo/MultiIdpDemoApplicationTests.java)

## What It Demonstrates

- [`application.yml`](src/main/resources/application.yml) enables discovery (`saml.sso.discovery.enabled: true`), sets `saml.sso.discovery.login-page: /idpselection`, and maps registration IDs (`okta`, `entra`) to display names (`Okta Workforce`, `Microsoft Entra ID`).
- `MultiIdpController` injects `IdpDiscoveryService` and exposes `GET /idpselection` returning `List<IdentityProviderSummary>` (each containing `registrationId`, `displayName`, `entityId`, and `loginUrl`), plus `GET /whoami` using `@SAMLUser(required = true) Saml2UserDetails`.
- [`MultiIdpDemoApplicationTests`](src/test/java/com/github/ulisesbocchio/demo/MultiIdpDemoApplicationTests.java) wires two `InMemorySamlTestIdp` instances behind a `RefreshingRelyingPartyRegistrationRepository` (30-minute TTL) and verifies:
  - Unauthenticated `GET /whoami` redirects (`302`) to `/idpselection`
  - `GET /idpselection` lists both configured IdPs with their display names and `/saml2/authenticate?registrationId=...` links
  - Complete signed SAML 2.0 SSO logins succeed through both `okta` (`okta:alice@okta.example`) and `entra` (`entra:bob@entra.example`)

## Running Tests

```bash
mvn -B -ntp -pl spring-boot-security-saml-demo-multi-idp -am test
```

## Running Locally Against Your Own IdPs

Configure two (or more) registrations under `spring.security.saml2.relyingparty.registration.<id>.*` matching your `saml.sso.discovery.display-names` keys and start with:

```bash
mvn -pl spring-boot-security-saml-demo-multi-idp spring-boot:run
```

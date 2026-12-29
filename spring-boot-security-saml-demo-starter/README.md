[← Sample Catalog](../README.md#sample-catalog) · [Library Guide: Your First SAML 2.0 App](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/tutorials/first-saml2-app.md)

# Minimal Starter Demo (`spring-boot-security-saml-demo-starter`)

Minimal zero-boilerplate integration of `spring-boot-security-saml-starter` with Spring Boot 4.2 auto-configuration and `saml.sso.*` properties.

- **Dependency:** `spring-boot-security-saml-starter`
- **Activation:** Automatic via Spring Boot `AutoConfiguration.imports` (no extra annotations required)
- **Key Files:** [`SamlStarterDemoApplication.java`](src/main/java/com/github/ulisesbocchio/demo/SamlStarterDemoApplication.java), [`application.yml`](src/main/resources/application.yml), [`SamlStarterDemoApplicationTests.java`](src/test/java/com/github/ulisesbocchio/demo/SamlStarterDemoApplicationTests.java)

## What It Demonstrates

- Adding `spring-boot-security-saml-starter` automatically registers the default SAML 2.0 `SecurityFilterChain`, SP metadata endpoint, Single Logout support, and `@SAMLUser` argument resolver whenever a `RelyingPartyRegistrationRepository` is configured.
- [`application.yml`](src/main/resources/application.yml) sets `saml.sso.default-success-url: /home` and `saml.sso.permit-all-paths: [/, /error]`.
- `DemoController` exposes an unauthenticated `GET /` and an authenticated `GET /home`.
- [`SamlStarterDemoApplicationTests`](src/test/java/com/github/ulisesbocchio/demo/SamlStarterDemoApplicationTests.java) uses `InMemorySamlTestIdp` and `Saml2MockMvcHelper` to verify:
  - `GET /` succeeds anonymously (`200 OK`)
  - `GET /home` redirects unauthenticated requests to `/saml2/authenticate?registrationId=demo`
  - Full signed OpenSAML 5 HTTP-POST SSO handshake (`/saml2/authenticate` → `/login/saml2/sso/demo` → `302 /home` → `Hello, alice@example.org`)
  - Live SP metadata XML generation at `/saml2/service-provider-metadata/demo`

## Running Tests

```bash
mvn -B -ntp -pl spring-boot-security-saml-demo-starter -am test
```

## Running Locally Against Your Own IdP

Provide your IdP metadata (or registration properties) via standard Spring Boot `spring.security.saml2.relyingparty.*` configuration and launch with `spring-boot:run`:

```bash
mvn -pl spring-boot-security-saml-demo-starter spring-boot:run \
  -Dspring-boot.run.arguments="--spring.security.saml2.relyingparty.registration.demo.assertingparty.metadata-uri=https://your-idp.example.com/metadata"
```

> Want an out-of-the-box local browser walkthrough with a built-in IdP? Run [`spring-boot-security-saml-demo-browser-e2e`](../spring-boot-security-saml-demo-browser-e2e/README.md).

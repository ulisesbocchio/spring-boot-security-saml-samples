[← Sample Catalog](../README.md#sample-catalog) · [Library Reference: Extension Points & Beans](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/reference/extension-points-and-beans.md)

# Explicit `@EnableSAMLSSO` & DSL Customizer Demo (`spring-boot-security-saml-demo-dsl`)

Demonstrates explicit opt-in activation using `@EnableSAMLSSO` (depending on the core `spring-boot-security-saml` module without the starter), custom role-based authorization rules via `SamlServiceProviderCustomizer`, `@SAMLUser` injection, and preserved CSRF protection.

- **Dependency:** `spring-boot-security-saml` (core module, no starter)
- **Activation:** Explicit `@EnableSAMLSSO` on `SamlDslDemoApplication`
- **Key Files:** [`SamlDslDemoApplication.java`](src/main/java/com/github/ulisesbocchio/demo/SamlDslDemoApplication.java), [`application.yml`](src/main/resources/application.yml), [`SamlDslDemoApplicationTests.java`](src/test/java/com/github/ulisesbocchio/demo/SamlDslDemoApplicationTests.java)

## What It Demonstrates

- Uses `@EnableSAMLSSO` directly instead of `spring-boot-security-saml-starter`.
- Registers a `SamlServiceProviderCustomizer` bean restricting `/admin/**` to `ROLE_ADMIN` while keeping the library's default SAML login/logout/metadata configuration intact.
- Maps the SAML `groups` attribute to Spring Security `ROLE_*` authorities via `saml.sso.user.authority-attributes: [groups]` and permits `/public/**` anonymously via `saml.sso.permit-all-paths`.
- Injects the authenticated principal via `@SAMLUser(required = true) Saml2UserDetails` in `/admin/panel` and `POST /action`.
- [`SamlDslDemoApplicationTests`](src/test/java/com/github/ulisesbocchio/demo/SamlDslDemoApplicationTests.java) verifies:
  - `GET /public/health` returns `200 OK` anonymously
  - A signed-in user in group `users` gets `403 Forbidden` on `GET /admin/panel`
  - A signed-in user in group `admin` accesses `GET /admin/panel` (`200 OK`)
  - `POST /action` without a CSRF token is rejected (`403 Forbidden`) and succeeds (`200 OK`) when a valid CSRF token is supplied

## Running Tests

```bash
mvn -B -ntp -pl spring-boot-security-saml-demo-dsl -am test
```

## Running Locally Against Your Own IdP

```bash
mvn -pl spring-boot-security-saml-demo-dsl spring-boot:run \
  -Dspring-boot.run.arguments="--spring.security.saml2.relyingparty.registration.dsl.assertingparty.metadata-uri=https://your-idp.example.com/metadata"
```

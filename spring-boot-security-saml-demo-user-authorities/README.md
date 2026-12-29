[← Sample Catalog](../README.md#sample-catalog) · [Library Guide: Mapping Users & Roles](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/how-to/mapping-users-and-roles.md)

# User Principal, Role Allowlisting & `UserDetailsService` Bridge Demo (`spring-boot-security-saml-demo-user-authorities`)

Demonstrates customizing the SAML principal username from an assertion attribute, mapping & allowlisting assertion groups to Spring Security authorities, merging local roles from a `UserDetailsService`, and enforcing local account-status checks (such as rejecting locked accounts).

- **Dependency:** `spring-boot-security-saml-starter`
- **Activation:** Automatic via starter + `saml.sso.user.*` properties
- **Key Files:** [`UserAuthoritiesDemoApplication.java`](src/main/java/com/github/ulisesbocchio/demo/UserAuthoritiesDemoApplication.java), [`application.yml`](src/main/resources/application.yml), [`UserAuthoritiesDemoApplicationTests.java`](src/test/java/com/github/ulisesbocchio/demo/UserAuthoritiesDemoApplicationTests.java)

## What It Demonstrates

- [`application.yml`](src/main/resources/application.yml) configures:
  - `saml.sso.user.username-attribute: email` (uses the assertion's `email` attribute as `Saml2UserDetails#getUsername()` while preserving the opaque `NameID` for Single Logout)
  - `saml.sso.user.authority-attributes: [groups]`
  - `saml.sso.user.allowed-authorities: [ROLE_ENGINEERING, ROLE_AUDITOR]` (drops untrusted IdP groups not on the allowlist)
  - `saml.sso.user.use-user-details-service: true` (bridges to the application's `UserDetailsService` bean)
  - `saml.sso.default-failure-url: /error`
- `UserAuthoritiesDemoApplication` provides an `InMemoryUserDetailsManager` with an active user (`alice@example.org` with local `ROLE_BILLING`) and a locked user (`locked@example.org`).
- [`UserAuthoritiesDemoApplicationTests`](src/test/java/com/github/ulisesbocchio/demo/UserAuthoritiesDemoApplicationTests.java) verifies:
  - For `alice@example.org`, the IdP assertion's `engineering` group is granted (`ROLE_ENGINEERING`), untrusted `superadmin` is stripped by the allowlist, and local `ROLE_BILLING` is merged (`alice@example.org|ROLE_ENGINEERING,ROLE_USER,ROLE_BILLING`)
  - For `locked@example.org`, even a validly signed IdP assertion is rejected because the local account is locked (redirecting to `/error`)

## Running Tests

```bash
mvn -B -ntp -pl spring-boot-security-saml-demo-user-authorities -am test
```

## Running Locally Against Your Own IdP

```bash
mvn -pl spring-boot-security-saml-demo-user-authorities spring-boot:run \
  -Dspring-boot.run.arguments="--spring.security.saml2.relyingparty.registration.corp.assertingparty.metadata-uri=https://your-idp.example.com/metadata"
```

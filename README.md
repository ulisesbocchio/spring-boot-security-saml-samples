[![Samples CI](https://github.com/ulisesbocchio/spring-boot-security-saml-samples/actions/workflows/test.yml/badge.svg?branch=master)](https://github.com/ulisesbocchio/spring-boot-security-saml-samples/actions/workflows/test.yml)

# spring-boot-security-saml-samples

Runnable sample applications and application-level integration test suite for [`spring-boot-security-saml`](https://github.com/ulisesbocchio/spring-boot-security-saml) `2.x` (**Spring Boot 4.2 / Spring Security 7.2 / OpenSAML 5 / Java 17+**).

All integration tests run completely offline using `spring-boot-security-saml-test`'s in-process OpenSAML 5 `InMemorySamlTestIdp` and runtime-generated ephemeral RSA/EC credentials — no external IdP accounts or committed expired keystores required.

> **Legacy `1.x` samples (Spring Boot 1.x / 2.x):** Archived on the [`1.x` branch](https://github.com/ulisesbocchio/spring-boot-security-saml-samples/tree/1.x).

## Modules

| Module | What It Exercises |
|---|---|
| `spring-boot-security-saml-demo-starter` | Zero-boilerplate starter auto-configuration, `saml.sso.*` properties, SP metadata XML, and end-to-end signed SAML 2.0 SSO. |
| `spring-boot-security-saml-demo-dsl` | Explicit `@EnableSAMLSSO` (without starter), `SamlServiceProviderCustomizer` role rules (`/admin/**`), and preserved CSRF protection on POST routes. |
| `spring-boot-security-saml-demo-multi-idp` | Multi-IdP discovery page (`/idpselection`) via `IdpDiscoveryService`, custom display names, `RefreshingRelyingPartyRegistrationRepository`, and signed SSO through multiple IdPs. |
| `spring-boot-security-saml-demo-user-authorities` | `@SAMLUser`, `username-attribute` override, attribute-to-authority allowlisting, `UserDetailsService` local role merging, and rejection of locked local accounts. |
| `spring-boot-security-saml-demo-credentials-encrypted` | `Saml2CredentialLoader` loading encrypted PKCS#8 PEM + PKCS#12 keystore credentials with EC IdP signing and AES-256-GCM + RSA-OAEP encrypted SAML assertions. |
| `spring-boot-security-saml-demo-reverse-proxy` | `saml.sso.proxy.*` trusted external `https://` base-URL resolution consistently across SP metadata XML, AuthnRequest ACS URL, and ACS response `Destination` validation. |

## Running Tests

Against a locally built sibling checkout of `spring-boot-security-saml`:

```sh
mvn -B -ntp -f ../spring-boot-security-saml/pom.xml install -DskipTests
LIBRARY_VERSION=$(mvn -q -f ../spring-boot-security-saml/pom.xml -DforceStdout help:evaluate -Dexpression=project.version)
mvn -B -ntp test "-Dspring.boot.security.saml.version=$LIBRARY_VERSION"
```

## License

Licensed under the [MIT License](LICENSE).

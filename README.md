[![Samples CI](https://github.com/ulisesbocchio/spring-boot-security-saml-samples/actions/workflows/test.yml/badge.svg?branch=master)](https://github.com/ulisesbocchio/spring-boot-security-saml-samples/actions/workflows/test.yml)

# spring-boot-security-saml-samples

Runnable sample applications and application-level integration test suite for [`spring-boot-security-saml`](https://github.com/ulisesbocchio/spring-boot-security-saml) `2.x` (**Spring Boot 4.2 / Spring Security 7.2 / OpenSAML 5 / Java 17+**).

> **Legacy `1.x` samples (Spring Boot 1.x / 2.x):** Archived on the [`1.x` branch](https://github.com/ulisesbocchio/spring-boot-security-saml-samples/tree/1.x).

## Modules

- `spring-boot-security-saml-demo-starter` — Minimal starter application using `spring-boot-security-saml-starter`, `saml.sso.*` properties, and ephemeral test credentials.

## Running Tests

Against a locally built sibling checkout of `spring-boot-security-saml`:

```sh
mvn -B -ntp -f ../spring-boot-security-saml/pom.xml install -DskipTests
LIBRARY_VERSION=$(mvn -q -f ../spring-boot-security-saml/pom.xml -DforceStdout help:evaluate -Dexpression=project.version)
mvn -B -ntp test "-Dspring.boot.security.saml.version=$LIBRARY_VERSION"
```

## License

Licensed under the [MIT License](LICENSE).

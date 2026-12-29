<div align="center">

# spring-boot-security-saml-samples

**Executable sample applications & application-level integration test suite for [`spring-boot-security-saml`](https://github.com/ulisesbocchio/spring-boot-security-saml).**

[![Samples CI](https://github.com/ulisesbocchio/spring-boot-security-saml-samples/actions/workflows/test.yml/badge.svg?branch=master)](https://github.com/ulisesbocchio/spring-boot-security-saml-samples/actions/workflows/test.yml)
[![Library Version](https://img.shields.io/badge/spring--boot--security--saml-2.1.0-blue?style=flat-square)](https://github.com/ulisesbocchio/spring-boot-security-saml/releases)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F?style=flat-square&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Java](https://img.shields.io/badge/Java-17%20%7C%2021%20%7C%2025-ED8B00?style=flat-square)](https://adoptium.net/)
[![Samples](https://img.shields.io/badge/Modules-7-informational?style=flat-square)](#sample-catalog)

[Quick Start](#quick-start) · [Choosing a Sample](#choosing-a-sample) · [Sample Catalog](#sample-catalog) · [Testing Against Local Library](#testing-against-a-local-library-checkout) · [CI & Branch Pairing](#ci--branch-pairing) · [Main Library Docs](#main-library-documentation)

</div>

---

This repository contains **7 Spring Boot 4.2 / Spring Security 7.2 / OpenSAML 5 sample applications** demonstrating real-world usage of [`spring-boot-security-saml`](https://github.com/ulisesbocchio/spring-boot-security-saml) `2.x` and serving as its coupled application-level integration test suite across Java 17, 21, and 25 — including real-Chromium Playwright end-to-end verification.

All integration tests run completely offline using `spring-boot-security-saml-test`'s in-process OpenSAML 5 `InMemorySamlTestIdp` and runtime-generated ephemeral RSA/EC credentials — no external IdP accounts or committed private keys required.

> **Legacy `1.x` samples (Spring Boot 1.x / 2.x):** Archived on the [`1.x` branch](https://github.com/ulisesbocchio/spring-boot-security-saml-samples/tree/1.x).

## Table of Contents

- [Quick Start](#quick-start)
- [Choosing a Sample](#choosing-a-sample)
- [Sample Catalog](#sample-catalog)
- [Testing Against a Local Library Checkout](#testing-against-a-local-library-checkout)
- [CI & Branch Pairing](#ci--branch-pairing)
- [Main Library Documentation](#main-library-documentation)

---

## Quick Start

**Prerequisites:** Java 17+ and Maven 3.9+. No external Identity Provider or Docker setup is required.

### Run the full 7-module integration suite

```bash
git clone https://github.com/ulisesbocchio/spring-boot-security-saml-samples.git
cd spring-boot-security-saml-samples
mvn -B -ntp test
```

By default, the parent [`pom.xml`](pom.xml) tests against the released `spring-boot-security-saml` version (`2.1.0`) and runs fast MockMvc + HTTP smoke tests across all 7 modules (excluding `@Tag("browser-e2e")`).

### Run a single sample's tests

```bash
mvn -B -ntp -pl spring-boot-security-saml-demo-starter -am test
```

### Run the real-Chromium Playwright E2E suite

Runs automatically in CI on pull requests and pushes to `master` (and in the main library's CI):

```bash
mvn -B -ntp -pl spring-boot-security-saml-demo-browser-e2e test-compile exec:java \
  -Dexec.classpathScope=test \
  -Dexec.mainClass=com.microsoft.playwright.CLI \
  -Dexec.args="install chromium"
mvn -B -ntp test -pl spring-boot-security-saml-demo-browser-e2e -Pbrowser-e2e
```

On a fresh Linux machine, pass `-Dexec.args="install --with-deps chromium"` (requires root/`sudo` to install Chromium's OS shared libraries, or provision those libraries separately).

### Click through a live SAML 2.0 login & logout in your own browser

Launch the self-contained SP (`http://127.0.0.1:8080`) + embedded loopback HTTP IdP (`http://127.0.0.1:19090`) demo:

```bash
mvn -pl spring-boot-security-saml-demo-browser-e2e spring-boot:run
```

> **Note:** The integration test suites and `spring-boot-security-saml-demo-browser-e2e` generate ephemeral credentials at runtime; running the other standalone samples via `spring-boot:run` requires supplying your own `spring.security.saml2.relyingparty.*` configuration (see each sample's `README.md`). Never deploy the embedded loopback IdP demo in production.

---

## Choosing a Sample

| If you want to… | Start here |
|---|---|
| Add `spring-boot-security-saml-starter` with minimal boilerplate | [`spring-boot-security-saml-demo-starter`](spring-boot-security-saml-demo-starter/README.md) |
| Use `@EnableSAMLSSO` explicitly with `SamlServiceProviderCustomizer` role rules & CSRF | [`spring-boot-security-saml-demo-dsl`](spring-boot-security-saml-demo-dsl/README.md) |
| Support multiple IdPs with `/idpselection` discovery and custom display names | [`spring-boot-security-saml-demo-multi-idp`](spring-boot-security-saml-demo-multi-idp/README.md) |
| Map SAML attributes to `@SAMLUser`, allowlist roles, and bridge `UserDetailsService` | [`spring-boot-security-saml-demo-user-authorities`](spring-boot-security-saml-demo-user-authorities/README.md) |
| Load encrypted PKCS#8 PEM + PKCS#12 keys and decrypt AES-256-GCM assertions | [`spring-boot-security-saml-demo-credentials-encrypted`](spring-boot-security-saml-demo-credentials-encrypted/README.md) |
| Run behind a TLS-terminating reverse proxy or load balancer | [`spring-boot-security-saml-demo-reverse-proxy`](spring-boot-security-saml-demo-reverse-proxy/README.md) |
| Click through live browser SSO/SLO or run real-Chromium Playwright E2E tests (`2.1.0` features) | [`spring-boot-security-saml-demo-browser-e2e`](spring-boot-security-saml-demo-browser-e2e/README.md) |

---

## Sample Catalog

| Sample | Dependency | What It Demonstrates | Library Guide |
|---|---|---|---|
| [`spring-boot-security-saml-demo-starter`](spring-boot-security-saml-demo-starter/README.md) | `spring-boot-security-saml-starter` | Zero-boilerplate starter auto-configuration, `saml.sso.*` defaults, SP metadata XML, and end-to-end signed SAML 2.0 SSO. | [Your First SAML 2.0 App](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/tutorials/first-saml2-app.md) |
| [`spring-boot-security-saml-demo-dsl`](spring-boot-security-saml-demo-dsl/README.md) | `spring-boot-security-saml` | Explicit `@EnableSAMLSSO` (without starter), `SamlServiceProviderCustomizer` role rules (`/admin/**`), `@SAMLUser`, and preserved CSRF protection on POST routes. | [Extension Points & Beans](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/reference/extension-points-and-beans.md) |
| [`spring-boot-security-saml-demo-multi-idp`](spring-boot-security-saml-demo-multi-idp/README.md) | `spring-boot-security-saml-starter` | Multi-IdP discovery page (`/idpselection`) via `IdpDiscoveryService` and custom display names (with `RefreshingRelyingPartyRegistrationRepository` wired in integration tests). | [Multi-IdP & Discovery](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/how-to/multi-idp-and-discovery.md) |
| [`spring-boot-security-saml-demo-user-authorities`](spring-boot-security-saml-demo-user-authorities/README.md) | `spring-boot-security-saml-starter` | `@SAMLUser`, `username-attribute` override (`email`), `allowed-authorities` allowlisting, `UserDetailsService` local role merging, and rejection of locked local accounts. | [Mapping Users & Roles](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/how-to/mapping-users-and-roles.md) |
| [`spring-boot-security-saml-demo-credentials-encrypted`](spring-boot-security-saml-demo-credentials-encrypted/README.md) | `spring-boot-security-saml-starter` | `Saml2CredentialLoader` loading encrypted PKCS#8 PEM + PKCS#12 keystore credentials with EC IdP signing and AES-256-GCM + RSA-OAEP encrypted SAML assertions. | [Certificates & Key Rotation](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/how-to/certificates-and-key-rotation.md) |
| [`spring-boot-security-saml-demo-reverse-proxy`](spring-boot-security-saml-demo-reverse-proxy/README.md) | `spring-boot-security-saml-starter` | `saml.sso.proxy.*` trusted external `https://` base-URL resolution consistently across SP metadata XML, `AuthnRequest` ACS URL, and ACS response `Destination` validation. | [Behind a Load Balancer](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/how-to/behind-load-balancer.md) |
| [`spring-boot-security-saml-demo-browser-e2e`](spring-boot-security-saml-demo-browser-e2e/README.md) | `spring-boot-security-saml-starter` + `-test` | Self-contained runnable SP + embedded loopback HTTP SAML 2.0 IdP with real-Chromium Playwright E2E tests covering selective route protection, IdP discovery, HTTP-POST & HTTP-Redirect bindings, encrypted assertions, `AuthnRequest` customization, SP `AttributeConsumingService` metadata, and Single Logout (SLO). | [Testing with the Local IdP](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/how-to/testing-with-local-idp.md) |

---

## Testing Against a Local Library Checkout

A sibling `../spring-boot-security-saml` checkout does not automatically override the released dependency pinned in [`pom.xml`](pom.xml). Install your local library build first, then pass its version via `-Dspring.boot.security.saml.version`:

```bash
mvn -B -ntp -f ../spring-boot-security-saml/pom.xml install -DskipTests
LIBRARY_VERSION=$(mvn -q -f ../spring-boot-security-saml/pom.xml -DforceStdout help:evaluate -Dexpression=project.version)
mvn -B -ntp test "-Dspring.boot.security.saml.version=$LIBRARY_VERSION"
mvn -B -ntp test -pl spring-boot-security-saml-demo-browser-e2e -Pbrowser-e2e "-Dspring.boot.security.saml.version=$LIBRARY_VERSION"
```

---

## CI & Branch Pairing

Both `spring-boot-security-saml` and `spring-boot-security-saml-samples` run Java 17, 21, and 25 on Zulu and Temurin plus a dedicated **`Browser E2E (Chromium / Java 21)`** Playwright job (`.github/workflows/test.yml`):

| Trigger in `spring-boot-security-saml-samples` | Library Version Tested by CI |
|---|---|
| Push to `master` | Checks out and builds `spring-boot-security-saml` **`master`** (fails if lookup fails). |
| PR or branch with a same-named branch in `spring-boot-security-saml` | Checks out and builds that **matching library branch** (use matching branch names for coordinated cross-repo changes). |
| PR or branch with no matching library branch | Uses `<spring.boot.security.saml.version>` pinned in [`pom.xml`](pom.xml). |

Conversely, `spring-boot-security-saml`'s own CI (`.github/workflows/maven.yml`) checks out `spring-boot-security-saml-samples` (matching branch if present, otherwise `master`), runs the full 7-module reactor across all 6 JDK legs, and runs the Chromium `browser-e2e` job against the freshly built library before marking `release-ready`.

---

## Main Library Documentation

- [Library README & Quick Start](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/README.md)
- [Your First SAML 2.0 Spring Boot App (Tutorial)](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/tutorials/first-saml2-app.md)
- **How-To Guides:** [Mapping Users & Roles](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/how-to/mapping-users-and-roles.md) · [Multi-IdP & Discovery](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/how-to/multi-idp-and-discovery.md) · [Certificates & Key Rotation](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/how-to/certificates-and-key-rotation.md) · [Behind a Load Balancer](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/how-to/behind-load-balancer.md) · [Testing with the Local IdP](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/how-to/testing-with-local-idp.md)
- [Full Diátaxis Documentation Index](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/README.md) · [Configuration Properties Reference](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/reference/configuration-properties.md) · [Extension Points & Beans](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/reference/extension-points-and-beans.md) · [Migrating from `1.x` to `2.0`](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/migration/migrating-from-1.x-to-2.0.md)

## License

Licensed under the [MIT License](LICENSE).

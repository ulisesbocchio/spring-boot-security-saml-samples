# Agent guide

## Scope and sources of truth
This repository is the application-level integration-test suite for `spring-boot-security-saml`. Its sample applications exercise real Spring Boot 4 / Spring Security 7 / OpenSAML 5 SAML 2.0 integrations, configuration flavors, and extension points. Both repositories are integral to the library's CI/CD. Preserve each sample's distinct integration coverage rather than making all modules identical.

- Read the root `pom.xml`, the target sample's POM, source, tests, and README before editing.
- `CLAUDE.md` imports this file. Keep shared instructions here.
- When the sibling library checkout is available, also read `../spring-boot-security-saml/AGENTS.md`.

## Coupled repositories and CI
- Library CI (`../spring-boot-security-saml/.github/workflows/maven.yml`) always checks out this repository: it selects a same-named samples branch if available, otherwise `master`. After verifying and installing the library, it runs this entire test reactor against that exact library version.
- This repository's CI (`.github/workflows/test.yml`) builds library `master` for samples `master`. Other branches build a matching library branch if one exists, otherwise use the release pinned in `pom.xml`. The branch is resolved to a commit SHA once and logged with its version. A failed network lookup is an error, not permission to silently fall back.
- Both workflows run Java 17, 21, and 25 on Zulu and Temurin with SHA-pinned actions and `persist-credentials: false`. In addition, `.github/workflows/test.yml` runs a dedicated `Browser E2E (Chromium / Java 21)` job executing `BrowserE2ePlaywrightTests` (`-Pbrowser-e2e`) in headless Chromium. Use matching branch names for coordinated cross-repository changes.
- Keep `.github/tests/test_library_selection.py` passing whenever editing `.github/workflows/test.yml`.

## Toolchain and dependency pairing
- Multi-module Maven build with Java release 17. Use an installed Maven (`mvn`), not a wrapper.
- Run the full default reactor (fast MockMvc + HTTP smoke tests; excludes `@Tag("browser-e2e")`):

```sh
mvn -B -ntp test
```

- Run the real-Chromium Playwright E2E test locally (installs Chromium once to `~/.cache/ms-playwright`; on Linux pass `-Dexec.args="install --with-deps chromium"` with root/`sudo` or provision Chromium's OS shared libraries separately):

```sh
mvn -B -ntp -pl spring-boot-security-saml-demo-browser-e2e test-compile exec:java \
  -Dexec.classpathScope=test \
  -Dexec.mainClass=com.microsoft.playwright.CLI \
  -Dexec.args="install chromium"
mvn -B -ntp test -pl spring-boot-security-saml-demo-browser-e2e -Pbrowser-e2e
```

- Run the interactive local browser demo (SP on `http://127.0.0.1:8080`, embedded loopback IdP on `http://127.0.0.1:19090`):

```sh
mvn -pl spring-boot-security-saml-demo-browser-e2e spring-boot:run
```

- Keep dependency versions managed in the parent POM. Override the library version when validating against a local sibling checkout (add `-Pbrowser-e2e` on `spring-boot-security-saml-demo-browser-e2e` when changing redirect/cookie/browser flows):

```sh
mvn -B -ntp -f ../spring-boot-security-saml/pom.xml install -DskipTests
LIBRARY_VERSION=$(mvn -q -f ../spring-boot-security-saml/pom.xml -DforceStdout help:evaluate -Dexpression=project.version)
mvn -B -ntp test "-Dspring.boot.security.saml.version=$LIBRARY_VERSION"
mvn -B -ntp test -pl spring-boot-security-saml-demo-browser-e2e -Pbrowser-e2e "-Dspring.boot.security.saml.version=$LIBRARY_VERSION"
```

## Sample map
There are currently 7 modules, listed in the root POM:

- `spring-boot-security-saml-demo-starter`: minimal starter integration exercising Spring Boot 4 auto-configuration, `saml.sso.*` properties, end-to-end signed SAML2 SSO, and dynamic SP metadata generation.
- `spring-boot-security-saml-demo-dsl`: explicit `@EnableSAMLSSO` without the starter, `SamlServiceProviderCustomizer` route authorization (`/admin/**`), and verified CSRF protection.
- `spring-boot-security-saml-demo-multi-idp`: multi-IdP discovery (`/idpselection`), `IdpDiscoveryService`, `RefreshingRelyingPartyRegistrationRepository`, and signed SSO through multiple IdPs.
- `spring-boot-security-saml-demo-user-authorities`: `@SAMLUser`, `username-attribute`, `allowed-authorities` allowlisting, `UserDetailsService` role merging, and locked-account rejection.
- `spring-boot-security-saml-demo-credentials-encrypted`: `Saml2CredentialLoader` (encrypted PKCS#8 PEM + PKCS#12 keystore), EC IdP signing, and AES-256-GCM + RSA-OAEP encrypted SAML 2.0 assertions.
- `spring-boot-security-saml-demo-reverse-proxy`: `saml.sso.proxy.*` trusted external base-URL resolution across SP metadata, AuthnRequest, and ACS `Destination` verification.
- `spring-boot-security-saml-demo-browser-e2e`: runnable SP + embedded loopback HTTP SAML 2.0 IdP (`LocalHttpSamlIdpServer`) with `BrowserE2eSmokeTests` (default reactor) and `BrowserE2ePlaywrightTests` (`@Tag("browser-e2e")`, `-Pbrowser-e2e`) verifying real Chromium redirects, cookies, JS form auto-submit, HTTP-POST & HTTP-Redirect bindings, encrypted assertions, `AuthnRequest` issuer/ForceAuthn, SP `AttributeConsumingService` metadata, and Single Logout (SLO).

## Testing and change discipline
- Use JUnit Jupiter, Spring Boot Test (`@SpringBootTest` + `@AutoConfigureMockMvc`, or `RANDOM_PORT` + Playwright for `@Tag("browser-e2e")`), and AssertJ.
- Never disable SAML auto-configuration just to make a test pass, and never commit real or expired private keys/keystores — generate ephemeral credentials at runtime via `spring-boot-security-saml-test`.
- Follow `.github/pull_request_template.md` and apply a primary label matching `.github/release.yml` on PRs.
- Report exact validation commands, JDK, and whether tests ran against the released or locally installed library. Never claim unrun tests passed.

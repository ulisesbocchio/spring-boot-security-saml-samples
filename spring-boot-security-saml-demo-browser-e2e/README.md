[← Sample Catalog](../README.md#sample-catalog) · [Library Guide: Testing with the Local IdP](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/how-to/testing-with-local-idp.md)

# Real-Browser Playwright E2E & Interactive Local IdP Demo (`spring-boot-security-saml-demo-browser-e2e`)

Self-contained runnable Spring Boot 4.2 Service Provider paired with an embedded loopback HTTP SAML 2.0 Identity Provider (`LocalHttpSamlIdpServer`, backed by `InMemorySamlTestIdp`). Lets you both **click through real SAML 2.0 SSO & Single Logout in your own browser** and run automated **real-Chromium Playwright E2E tests** verifying live Tomcat redirects, cookies, CSRF tokens, JS auto-submitting SAML forms, and `2.1.0` features.

- **Dependencies:** `spring-boot-security-saml-starter`, `spring-boot-security-saml-test`, and `com.microsoft.playwright:playwright` (`test` scope)
- **Activation:** Automatic via starter + `saml.sso.*` properties in `application.yml`
- **Key Files:** [`BrowserE2eDemoApplication.java`](src/main/java/com/github/ulisesbocchio/demo/BrowserE2eDemoApplication.java), [`LocalHttpSamlIdpServer.java`](src/main/java/com/github/ulisesbocchio/demo/LocalHttpSamlIdpServer.java), [`application.yml`](src/main/resources/application.yml), [`BrowserE2eSmokeTests.java`](src/test/java/com/github/ulisesbocchio/demo/BrowserE2eSmokeTests.java), [`BrowserE2ePlaywrightTests.java`](src/test/java/com/github/ulisesbocchio/demo/BrowserE2ePlaywrightTests.java)

## What It Demonstrates

1. **Selective route protection (`2.1.0`):** `saml.sso.authorize-any-request-authenticated: false` paired with a `SamlServiceProviderCustomizer` requiring authentication only on `/protected/**` and `/admin/**`, leaving `/public` open anonymously.
2. **SavedRequest + Multi-IdP discovery:** Navigating to `/protected?tab=billing` saves the query string and redirects (`302`) to `/idpselection` listing two live IdPs (`okta` and `entra`) via `IdpDiscoveryService`.
3. **HTTP-POST binding + `AuthnRequest` customization (`2.1.0`) + Encrypted & Signed Assertions:** Selecting `okta` sends a browser-auto-submitted HTTP-POST `AuthnRequest` with custom `Issuer` (`urn:demo:browser-e2e-issuer`) and `ForceAuthn="true"`; signing in returns a signed + AES-256-GCM/RSA-OAEP encrypted assertion, maps `email` to username and `groups` to `ROLE_*`, and restores `/protected?tab=billing`.
4. **SP `AttributeConsumingService` metadata (`2.1.0`):** `GET /saml2/service-provider-metadata/okta` serves downloadable XML advertising `Browser E2E SAML SP` and requested `email` (required) and `groups` attributes.
5. **Real-browser Single Logout (SLO) with opaque `NameID` preservation:** Submitting `POST /logout` (with CSRF token) sends a signed `LogoutRequest` containing `opaque-sub-42` (not `alice@example.org`) to the IdP, which verifies the `NameID` and auto-submits a signed `LogoutResponse` back to `/logout/saml2/slo`, redirecting to `/?loggedOut=true` and invalidating the browser session.
6. **HTTP-Redirect binding:** Selecting `entra` issues a `302` redirect carrying deflated `SAMLRequest` + `RelayState` query parameters and completes SSO back to `/protected?tab=billing`.

## Running Tests

### Fast HTTP smoke test (default `mvn test`, no Chromium required)

```bash
mvn -B -ntp -pl spring-boot-security-saml-demo-browser-e2e -am test
```

### Real-Chromium Playwright E2E test (`-Pbrowser-e2e`)

```bash
# One-time Chromium download (on fresh Linux, use "install --with-deps chromium" with root/sudo)
mvn -B -ntp -pl spring-boot-security-saml-demo-browser-e2e test-compile exec:java \
  -Dexec.classpathScope=test \
  -Dexec.mainClass=com.microsoft.playwright.CLI \
  -Dexec.args="install chromium"

# Run BrowserE2ePlaywrightTests in headless Chromium
mvn -B -ntp test -pl spring-boot-security-saml-demo-browser-e2e -Pbrowser-e2e
```

## Running Interactively in Your Browser

```bash
mvn -pl spring-boot-security-saml-demo-browser-e2e spring-boot:run
```

Then open **`http://127.0.0.1:8080`** (embedded loopback IdP runs on `http://127.0.0.1:19090`):

- Visit `/public` to verify anonymous access
- Click **Go to Protected Page** (`/protected?tab=billing`) → pick **Okta Demo IdP (POST + Encrypted)** or **Entra Demo IdP (Redirect)** → click **Sign in as alice@example.org**
- Download live SP metadata at `http://127.0.0.1:8080/saml2/service-provider-metadata/okta`
- Click **Single Logout** to watch the full SP → IdP → SP SLO redirect roundtrip

> **Local demo only:** `LocalHttpSamlIdpServer` binds strictly to `127.0.0.1` and uses ephemeral keys; never deploy it in production.

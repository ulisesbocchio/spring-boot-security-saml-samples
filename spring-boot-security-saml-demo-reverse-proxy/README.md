[← Sample Catalog](../README.md#sample-catalog) · [Library Guide: Behind a Load Balancer](https://github.com/ulisesbocchio/spring-boot-security-saml/blob/master/docs/how-to/behind-load-balancer.md)

# TLS-Terminating Reverse Proxy Demo (`spring-boot-security-saml-demo-reverse-proxy`)

Demonstrates running a plain-HTTP Spring Boot SAML 2.0 Service Provider behind an external TLS-terminating reverse proxy or load balancer (`https://app.example.com/portal`) using `saml.sso.proxy.*` trusted base-URL resolution and redirect-host allowlisting.

- **Dependency:** `spring-boot-security-saml-starter`
- **Activation:** Automatic via starter + `saml.sso.proxy.enabled: true`
- **Key Files:** [`ReverseProxyDemoApplication.java`](src/main/java/com/github/ulisesbocchio/demo/ReverseProxyDemoApplication.java), [`application.yml`](src/main/resources/application.yml), [`ReverseProxyDemoApplicationTests.java`](src/test/java/com/github/ulisesbocchio/demo/ReverseProxyDemoApplicationTests.java)

## What It Demonstrates

- [`application.yml`](src/main/resources/application.yml) configures:
  - `saml.sso.proxy.enabled: true`
  - `saml.sso.proxy.base-url: https://app.example.com/portal`
  - `saml.sso.proxy.allowed-redirect-hosts: [app.example.com]`
  - `saml.sso.default-success-url: https://app.example.com/portal/app`
- `ProxyController` exposes `GET /app` returning `proxied:<username>` via `@SAMLUser`.
- [`ReverseProxyDemoApplicationTests`](src/test/java/com/github/ulisesbocchio/demo/ReverseProxyDemoApplicationTests.java) verifies end-to-end URL consistency even when the internal servlet container receives plain `http://localhost` requests:
  - SP metadata XML at `/saml2/service-provider-metadata/edge` advertises `https://app.example.com/portal/saml2/service-provider-metadata/edge` and `https://app.example.com/portal/login/saml2/sso/edge`
  - Outgoing `AuthnRequest` XML embeds the external `https://app.example.com/portal/login/saml2/sso/edge` `AssertionConsumerServiceURL`
  - Incoming IdP `Response` with `Destination` and `Audience` set to the external HTTPS URLs passes OpenSAML validation and redirects to `https://app.example.com/portal/app`

## Running Tests

```bash
mvn -B -ntp -pl spring-boot-security-saml-demo-reverse-proxy -am test
```

## Running Locally Against Your Own IdP

Update `saml.sso.proxy.base-url`, `saml.sso.proxy.allowed-redirect-hosts`, and `saml.sso.default-success-url` in [`application.yml`](src/main/resources/application.yml) (or pass them via `--` arguments) to match your public proxy URL alongside your IdP metadata:

```bash
mvn -pl spring-boot-security-saml-demo-reverse-proxy spring-boot:run \
  -Dspring-boot.run.arguments="--spring.security.saml2.relyingparty.registration.edge.assertingparty.metadata-uri=https://your-idp.example.com/metadata --saml.sso.proxy.base-url=https://your-app.example.com/portal --saml.sso.proxy.allowed-redirect-hosts=your-app.example.com --saml.sso.default-success-url=https://your-app.example.com/portal/app"
```

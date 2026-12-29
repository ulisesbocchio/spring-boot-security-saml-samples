package com.github.ulisesbocchio.demo;

import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Response;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Real-Chromium Playwright end-to-end tests exercising live Tomcat HTTP redirects, cookies,
 * JS auto-submitted SAML forms, HTTP-POST and HTTP-Redirect bindings, encrypted assertions,
 * SP {@code AttributeConsumingService} metadata, and Single Logout (SLO).
 * <p>
 * Activated via {@code mvn -pl spring-boot-security-saml-demo-browser-e2e -Pbrowser-e2e test}.
 */
@Tag("browser-e2e")
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "demo.idp.port=0"
)
class BrowserE2ePlaywrightTests {

    @LocalServerPort
    private int port;

    @Autowired
    private LocalHttpSamlIdpServer idpServer;

    @Test
    void completesFullBrowserSsoMetadataAndSingleLogoutFlows() {
        idpServer.resetLastSloNameId();
        String spBase = "http://127.0.0.1:" + port;

        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
             BrowserContext context = browser.newContext()) {

            Page page = context.newPage();

            // 1. Selective route protection (#83): /public is accessible without authentication
            Response publicRes = page.navigate(spBase + "/public");
            assertThat(publicRes).isNotNull();
            assertThat(publicRes.status()).isEqualTo(200);
            assertThat(page.locator("h1").textContent()).isEqualTo("Public Unprotected Page");

            // 2. Unauthenticated /protected?tab=billing redirects to /idpselection (SavedRequest preserved)
            page.navigate(spBase + "/protected?tab=billing");
            assertThat(page.url()).isEqualTo(spBase + "/idpselection");
            assertThat(page.locator("#idp-okta").textContent()).contains("Okta Demo IdP");
            assertThat(page.locator("#idp-entra").textContent()).contains("Entra Demo IdP");

            // 3. HTTP-POST binding + AuthnRequest issuer/ForceAuthn (#56) + signed & encrypted assertion
            page.locator("#idp-okta").click();
            page.waitForURL(url -> url.equals(idpServer.baseUrl() + "/idp/okta/sso"));
            assertThat(page.locator("#binding").textContent()).isEqualTo("Binding: HTTP-POST");
            assertThat(page.locator("#req-issuer").textContent())
                    .isEqualTo("AuthnRequest Issuer: urn:demo:browser-e2e-issuer");
            assertThat(page.locator("#req-force-authn").textContent()).isEqualTo("ForceAuthn: true");
            assertThat(page.locator("#req-acs").textContent())
                    .isEqualTo("ACS URL: " + spBase + "/login/saml2/sso/okta");

            page.locator("#idp-signin-btn").click();
            page.waitForURL(url -> url.startsWith(spBase + "/protected?tab=billing"));
            assertThat(page.locator("#tab").textContent()).isEqualTo("Tab: billing");
            assertThat(page.locator("#username").textContent()).isEqualTo("Username: alice@example.org");
            assertThat(page.locator("#nameid").textContent()).isEqualTo("NameID: opaque-sub-42");
            assertThat(page.locator("#regid").textContent()).isEqualTo("RegistrationId: okta");
            assertThat(page.locator("#roles").textContent())
                    .isEqualTo("Roles: ROLE_ADMINS, ROLE_DEVELOPERS, ROLE_USER");

            // 4. Live SP metadata endpoint exposes AttributeConsumingService (#76) as downloadable XML
            APIResponse metadataRes = context.request().get(spBase + "/saml2/service-provider-metadata/okta");
            assertThat(metadataRes.status()).isEqualTo(200);
            assertThat(metadataRes.headers().get("content-disposition")).contains("attachment");
            String metadataXml = metadataRes.text();
            assertThat(metadataXml)
                    .contains("AttributeConsumingService")
                    .contains("Browser E2E SAML SP")
                    .contains("Name=\"email\"")
                    .contains("isRequired=\"true\"")
                    .contains("Name=\"groups\"");

            // 5. Real browser Single Logout (SLO) preserves opaque NameID and invalidates session
            page.locator("#logout-btn").click();
            page.waitForURL(spBase + "/?loggedOut=true");
            assertThat(idpServer.lastSloNameId()).isEqualTo("opaque-sub-42");
            assertThat(page.locator("#logout-banner").textContent()).contains("opaque-sub-42");

            // Revisiting /protected redirects back to /idpselection, proving session invalidation
            page.locator("#go-protected").click();
            page.waitForURL(spBase + "/idpselection");

            // 6. HTTP-Redirect binding (deflated SAMLRequest + RelayState query params)
            page.locator("#idp-entra").click();
            page.waitForURL(url -> url.startsWith(idpServer.baseUrl() + "/idp/entra/sso?"));
            URI redirectUri = URI.create(page.url());
            assertThat(redirectUri.getRawQuery())
                    .contains("SAMLRequest=")
                    .contains("RelayState=");
            assertThat(page.locator("#binding").textContent()).isEqualTo("Binding: HTTP-Redirect");
            assertThat(page.locator("#req-issuer").textContent())
                    .isEqualTo("AuthnRequest Issuer: urn:demo:browser-e2e-issuer");
            assertThat(page.locator("#req-force-authn").textContent()).isEqualTo("ForceAuthn: true");

            page.locator("#idp-signin-btn").click();
            page.waitForURL(url -> url.startsWith(spBase + "/protected?tab=billing"));
            assertThat(page.locator("#regid").textContent()).isEqualTo("RegistrationId: entra");
            assertThat(page.locator("#username").textContent()).isEqualTo("Username: alice@example.org");
            assertThat(page.locator("#nameid").textContent()).isEqualTo("NameID: opaque-sub-42");
        }
    }
}

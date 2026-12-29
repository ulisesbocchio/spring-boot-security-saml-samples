package com.github.ulisesbocchio.demo;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fast HTTP-level smoke test that runs on every JDK in the default {@code mvn test} build without
 * requiring a Chromium binary. Full browser tests live in {@link BrowserE2ePlaywrightTests}.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "demo.idp.port=0"
)
class BrowserE2eSmokeTests {

    @LocalServerPort
    private int port;

    private final HttpClient http = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @Test
    void servesPublicPageMetadataAndDiscoveryRedirectOverRealServletContainer() throws Exception {
        String base = "http://127.0.0.1:" + port;

        HttpResponse<String> pub = http.send(
                HttpRequest.newBuilder(URI.create(base + "/public")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(pub.statusCode()).isEqualTo(200);
        assertThat(pub.body()).contains("Public Unprotected Page");

        HttpResponse<String> protectedRes = http.send(
                HttpRequest.newBuilder(URI.create(base + "/protected?tab=billing")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(protectedRes.statusCode()).isEqualTo(302);
        assertThat(protectedRes.headers().firstValue("Location")).hasValueSatisfying(
                loc -> assertThat(loc).endsWith("/idpselection"));

        HttpResponse<String> discovery = http.send(
                HttpRequest.newBuilder(URI.create(base + "/idpselection")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(discovery.statusCode()).isEqualTo(200);
        assertThat(discovery.body())
                .contains("/saml2/authenticate?registrationId=okta")
                .contains("/saml2/authenticate?registrationId=entra");

        HttpResponse<String> metadata = http.send(
                HttpRequest.newBuilder(URI.create(base + "/saml2/service-provider-metadata/okta")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(metadata.statusCode()).isEqualTo(200);
        assertThat(metadata.body())
                .contains("AttributeConsumingService")
                .contains("Browser E2E SAML SP")
                .contains("Name=\"email\"")
                .contains("isRequired=\"true\"");
    }
}

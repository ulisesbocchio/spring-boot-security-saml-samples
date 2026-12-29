package com.github.ulisesbocchio.demo;

import com.github.ulisesbocchio.spring.boot.security.saml.annotation.SAMLUser;
import com.github.ulisesbocchio.spring.boot.security.saml.configurer.SamlServiceProviderCustomizer;
import com.github.ulisesbocchio.spring.boot.security.saml.discovery.IdentityProviderSummary;
import com.github.ulisesbocchio.spring.boot.security.saml.discovery.IdpDiscoveryService;
import com.github.ulisesbocchio.spring.boot.security.saml.test.SamlTestCredentials;
import com.github.ulisesbocchio.spring.boot.security.saml.user.Saml2UserDetails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.security.saml2.provider.service.registration.InMemoryRelyingPartyRegistrationRepository;
import org.springframework.security.saml2.provider.service.registration.RelyingPartyRegistration;
import org.springframework.security.saml2.provider.service.registration.RelyingPartyRegistrationRepository;
import org.springframework.security.saml2.provider.service.registration.Saml2MessageBinding;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.stream.Collectors;

/**
 * Self-contained runnable Spring Boot 4.2 + {@code spring-boot-security-saml-starter} demo paired
 * with an embedded loopback SAML 2.0 HTTP IdP ({@link LocalHttpSamlIdpServer}) for real-browser
 * verification of redirects, discovery, HTTP-POST &amp; HTTP-Redirect bindings, encrypted
 * assertions, SP {@code AttributeConsumingService} metadata, and Single Logout (SLO).
 */
@SpringBootApplication
public class BrowserE2eDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(BrowserE2eDemoApplication.class, args);
    }

    @Bean
    SamlTestCredentials spCredentials() {
        return SamlTestCredentials.generateRsa("CN=browser-e2e-sp");
    }

    @Bean(destroyMethod = "close")
    LocalHttpSamlIdpServer localHttpSamlIdpServer(
            @Value("${demo.idp.port:19090}") int idpPort,
            SamlTestCredentials spCredentials) throws IOException {
        return new LocalHttpSamlIdpServer(idpPort, spCredentials.certificate());
    }

    @Bean
    RelyingPartyRegistrationRepository relyingPartyRegistrationRepository(
            LocalHttpSamlIdpServer idpServer,
            SamlTestCredentials spCredentials) {
        RelyingPartyRegistration okta = RelyingPartyRegistration.withRegistrationId("okta")
                .entityId("{baseUrl}/saml2/service-provider-metadata/{registrationId}")
                .assertionConsumerServiceLocation("{baseUrl}/login/saml2/sso/{registrationId}")
                .singleLogoutServiceLocation("{baseUrl}/logout/saml2/slo")
                .singleLogoutServiceBinding(Saml2MessageBinding.POST)
                .signingX509Credentials(c -> c.add(spCredentials.signingCredential()))
                .decryptionX509Credentials(c -> c.add(spCredentials.decryptionCredential()))
                .assertingPartyMetadata(party -> party
                        .entityId(idpServer.oktaIdp().entityId())
                        .singleSignOnServiceLocation(idpServer.baseUrl() + "/idp/okta/sso")
                        .singleSignOnServiceBinding(Saml2MessageBinding.POST)
                        .singleLogoutServiceLocation(idpServer.baseUrl() + "/idp/okta/slo")
                        .singleLogoutServiceBinding(Saml2MessageBinding.POST)
                        .verificationX509Credentials(c -> c.add(idpServer.oktaIdp().credentials().verificationCredential()))
                        .wantAuthnRequestsSigned(false))
                .build();

        RelyingPartyRegistration entra = RelyingPartyRegistration.withRegistrationId("entra")
                .entityId("{baseUrl}/saml2/service-provider-metadata/{registrationId}")
                .assertionConsumerServiceLocation("{baseUrl}/login/saml2/sso/{registrationId}")
                .singleLogoutServiceLocation("{baseUrl}/logout/saml2/slo")
                .singleLogoutServiceBinding(Saml2MessageBinding.POST)
                .signingX509Credentials(c -> c.add(spCredentials.signingCredential()))
                .decryptionX509Credentials(c -> c.add(spCredentials.decryptionCredential()))
                .assertingPartyMetadata(party -> party
                        .entityId(idpServer.entraIdp().entityId())
                        .singleSignOnServiceLocation(idpServer.baseUrl() + "/idp/entra/sso")
                        .singleSignOnServiceBinding(Saml2MessageBinding.REDIRECT)
                        .singleLogoutServiceLocation(idpServer.baseUrl() + "/idp/entra/slo")
                        .singleLogoutServiceBinding(Saml2MessageBinding.POST)
                        .verificationX509Credentials(c -> c.add(idpServer.entraIdp().credentials().verificationCredential()))
                        .wantAuthnRequestsSigned(false))
                .build();

        return new InMemoryRelyingPartyRegistrationRepository(okta, entra);
    }

    @Bean
    SamlServiceProviderCustomizer selectiveRouteProtection() {
        return http -> http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/protected/**", "/admin/**").authenticated()
                .anyRequest().permitAll());
    }

    @RestController
    static class BrowserE2eController {

        private final IdpDiscoveryService discoveryService;
        private final LocalHttpSamlIdpServer idpServer;

        BrowserE2eController(IdpDiscoveryService discoveryService, LocalHttpSamlIdpServer idpServer) {
            this.discoveryService = discoveryService;
            this.idpServer = idpServer;
        }

        @GetMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
        String home(@RequestParam(name = "loggedOut", required = false) String loggedOut) {
            String banner = "true".equals(loggedOut)
                    ? "<p id='logout-banner'>Logged out via SAML Single Logout! IdP verified NameID: "
                      + LocalHttpSamlIdpServer.escapeHtml(idpServer.lastSloNameId()) + "</p>"
                    : "";
            return """
                    <!DOCTYPE html>
                    <html><body>
                    <h1>SAML 2.0 Browser E2E Home</h1>
                    %s
                    <p><a id="go-protected" href="/protected?tab=billing">Go to Protected Page</a></p>
                    <p><a id="go-public" href="/public">Go to Public Page</a></p>
                    </body></html>
                    """.formatted(banner);
        }

        @GetMapping(value = "/public", produces = MediaType.TEXT_HTML_VALUE)
        String publicPage() {
            return "<!DOCTYPE html><html><body><h1>Public Unprotected Page</h1><p>Accessible without login.</p></body></html>";
        }

        @GetMapping(value = "/idpselection", produces = MediaType.TEXT_HTML_VALUE)
        String idpSelection() {
            StringBuilder links = new StringBuilder();
            for (IdentityProviderSummary idp : discoveryService.listIdentityProviders()) {
                links.append("<li><a id='idp-").append(LocalHttpSamlIdpServer.escapeHtml(idp.registrationId()))
                        .append("' href='").append(LocalHttpSamlIdpServer.escapeHtml(idp.loginUrl())).append("'>")
                        .append(LocalHttpSamlIdpServer.escapeHtml(idp.displayName())).append("</a></li>");
            }
            return """
                    <!DOCTYPE html>
                    <html><body>
                    <h1>Select Identity Provider</h1>
                    <ul>%s</ul>
                    </body></html>
                    """.formatted(links);
        }

        @GetMapping(value = "/protected", produces = MediaType.TEXT_HTML_VALUE)
        String protectedPage(
                @SAMLUser(required = true) Saml2UserDetails user,
                @RequestParam(name = "tab", defaultValue = "overview") String tab,
                CsrfToken csrf) {
            String roles = user.getAuthorities().stream()
                    .map(Object::toString)
                    .sorted()
                    .collect(Collectors.joining(", "));
            return """
                    <!DOCTYPE html>
                    <html><body>
                    <h1>Protected SAML Page</h1>
                    <p id="tab">Tab: %s</p>
                    <p id="username">Username: %s</p>
                    <p id="nameid">NameID: %s</p>
                    <p id="regid">RegistrationId: %s</p>
                    <p id="roles">Roles: %s</p>
                    <form id="logout-form" method="post" action="/logout">
                      <input type="hidden" name="%s" value="%s"/>
                      <button id="logout-btn" type="submit">Single Logout</button>
                    </form>
                    </body></html>
                    """.formatted(
                    LocalHttpSamlIdpServer.escapeHtml(tab),
                    LocalHttpSamlIdpServer.escapeHtml(user.getUsername()),
                    LocalHttpSamlIdpServer.escapeHtml(user.getNameId()),
                    LocalHttpSamlIdpServer.escapeHtml(user.getRegistrationId()),
                    LocalHttpSamlIdpServer.escapeHtml(roles),
                    LocalHttpSamlIdpServer.escapeHtml(csrf.getParameterName()),
                    LocalHttpSamlIdpServer.escapeHtml(csrf.getToken()));
        }
    }
}

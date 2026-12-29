package com.github.ulisesbocchio.demo;

import com.github.ulisesbocchio.spring.boot.security.saml.test.InMemorySamlTestIdp;
import com.github.ulisesbocchio.spring.boot.security.saml.test.Saml2MockMvcHelper;
import com.github.ulisesbocchio.spring.boot.security.saml.test.SamlTestCredentials;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.saml2.provider.service.registration.InMemoryRelyingPartyRegistrationRepository;
import org.springframework.security.saml2.provider.service.registration.RelyingPartyRegistrationRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(ReverseProxyDemoApplicationTests.ProxyTestConfig.class)
class ReverseProxyDemoApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InMemorySamlTestIdp idp;

    @Test
    void advertisesExternalHttpsUrlsInMetadataAuthnRequestAndValidatesAcsDestination() throws Exception {
        // 1. Metadata XML advertises https://app.example.com/portal even over plain internal http://localhost
        mockMvc.perform(get("/saml2/service-provider-metadata/edge"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("https://app.example.com/portal/saml2/service-provider-metadata/edge")))
                .andExpect(content().string(containsString("https://app.example.com/portal/login/saml2/sso/edge")));

        // 2. AuthnRequest embeds the external HTTPS ACS URL & Issuer
        Saml2MockMvcHelper.AuthnRequestCapture capture = Saml2MockMvcHelper.initiatePostSso(mockMvc, "edge");
        assertThat(capture.authnRequestXml())
                .contains("AssertionConsumerServiceURL=\"https://app.example.com/portal/login/saml2/sso/edge\"")
                .contains("https://app.example.com/portal/saml2/service-provider-metadata/edge");

        // 3. IdP sends Response with Destination & Audience set to the external HTTPS URLs; ACS validates & authenticates
        String samlResponse = idp.responseBuilder()
                .nameId("dave@example.org")
                .audience("https://app.example.com/portal/saml2/service-provider-metadata/edge")
                .destination("https://app.example.com/portal/login/saml2/sso/edge")
                .inResponseTo(capture.requestId())
                .buildBase64();

        MvcResult acs = Saml2MockMvcHelper.postSamlResponse(
                mockMvc, "/login/saml2/sso/edge", samlResponse, capture.relayState(), capture.session());
        assertThat(acs.getResponse().getStatus()).isEqualTo(302);
        assertThat(acs.getResponse().getRedirectedUrl()).isEqualTo("https://app.example.com/portal/app");

        MockHttpSession session = (MockHttpSession) acs.getRequest().getSession(false);
        mockMvc.perform(get("/app").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string("proxied:dave@example.org"));
    }

    @TestConfiguration
    static class ProxyTestConfig {
        @Bean
        InMemorySamlTestIdp idp() {
            return InMemorySamlTestIdp.create("https://edge-idp.example.org");
        }

        @Bean
        RelyingPartyRegistrationRepository relyingPartyRegistrationRepository(InMemorySamlTestIdp idp) {
            SamlTestCredentials sp = SamlTestCredentials.generateRsa("CN=edge-sp");
            return new InMemoryRelyingPartyRegistrationRepository(idp.relyingPartyRegistration("edge", sp));
        }
    }
}

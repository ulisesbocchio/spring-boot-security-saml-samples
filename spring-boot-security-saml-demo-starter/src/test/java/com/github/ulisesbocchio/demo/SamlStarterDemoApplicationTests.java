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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(SamlStarterDemoApplicationTests.TestSamlConfig.class)
class SamlStarterDemoApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InMemorySamlTestIdp idp;

    @Test
    void publicEndpointIsAccessibleWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string("SAML 2.0 Service Provider Demo"));
    }

    @Test
    void protectedEndpointRedirectsUnauthenticatedUserToSaml2Sso() throws Exception {
        mockMvc.perform(get("/home"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("/saml2/authenticate?registrationId=demo")));
    }

    @Test
    void completesGenuineSignedSaml2SsoHandshakeEndToEnd() throws Exception {
        Saml2MockMvcHelper.AuthnRequestCapture capture = Saml2MockMvcHelper.initiatePostSso(mockMvc, "demo");
        String samlResponse = idp.responseBuilder()
                .nameId("alice@example.org")
                .audience("http://localhost/saml2/service-provider-metadata/demo")
                .destination("http://localhost/login/saml2/sso/demo")
                .inResponseTo(capture.requestId())
                .buildBase64();

        MvcResult acs = Saml2MockMvcHelper.postSamlResponse(
                mockMvc, "/login/saml2/sso/demo", samlResponse, capture.relayState(), capture.session());
        assertThat(acs.getResponse().getStatus()).isEqualTo(302);
        assertThat(acs.getResponse().getRedirectedUrl()).isEqualTo("/home");

        MockHttpSession session = (MockHttpSession) acs.getRequest().getSession(false);
        mockMvc.perform(get("/home").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string("Hello, alice@example.org"));
    }

    @Test
    void serviceProviderMetadataEndpointReturnsDescriptor() throws Exception {
        mockMvc.perform(get("/saml2/service-provider-metadata/demo"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("EntityDescriptor")))
                .andExpect(content().string(containsString("X509Certificate")))
                .andExpect(content().string(containsString("AssertionConsumerService")));
    }

    @TestConfiguration
    static class TestSamlConfig {
        @Bean
        InMemorySamlTestIdp inMemorySamlTestIdp() {
            return InMemorySamlTestIdp.create("https://demo-idp.example.org");
        }

        @Bean
        RelyingPartyRegistrationRepository relyingPartyRegistrationRepository(InMemorySamlTestIdp idp) {
            SamlTestCredentials sp = SamlTestCredentials.generateRsa("CN=demo-sp");
            return new InMemoryRelyingPartyRegistrationRepository(idp.relyingPartyRegistration("demo", sp));
        }
    }
}

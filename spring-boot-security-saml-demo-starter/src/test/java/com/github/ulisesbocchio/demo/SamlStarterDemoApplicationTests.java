package com.github.ulisesbocchio.demo;

import com.github.ulisesbocchio.spring.boot.security.saml.test.SamlTestCredentials;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.saml2.provider.service.registration.InMemoryRelyingPartyRegistrationRepository;
import org.springframework.security.saml2.provider.service.registration.RelyingPartyRegistrationRepository;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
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
    void protectedEndpointReturnsPrincipalWhenAuthenticatedWithSaml2() throws Exception {
        var auth = SamlTestCredentials.saml2Authentication(
                "demo", "alice@example.org", Map.of("email", List.of("alice@example.org")), List.of());

        mockMvc.perform(get("/home").with(authentication(auth)))
                .andExpect(status().isOk())
                .andExpect(content().string("Hello, alice@example.org"));
    }

    @Test
    void serviceProviderMetadataEndpointReturnsSignedDescriptor() throws Exception {
        mockMvc.perform(get("/saml2/service-provider-metadata/demo"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("EntityDescriptor")))
                .andExpect(content().string(containsString("X509Certificate")))
                .andExpect(content().string(containsString("AssertionConsumerService")));
    }

    @TestConfiguration
    static class TestSamlConfig {
        @Bean
        RelyingPartyRegistrationRepository relyingPartyRegistrationRepository() {
            SamlTestCredentials sp = SamlTestCredentials.generateRsa("CN=demo-sp");
            SamlTestCredentials idp = SamlTestCredentials.generateRsa("CN=demo-idp");
            return new InMemoryRelyingPartyRegistrationRepository(sp.relyingPartyRegistration("demo", idp));
        }
    }
}

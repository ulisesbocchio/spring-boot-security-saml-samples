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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(UserAuthoritiesDemoApplicationTests.TestSamlConfig.class)
class UserAuthoritiesDemoApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InMemorySamlTestIdp idp;

    @Test
    void mergesAllowlistedSamlGroupsWithLocalRolesAndBlocksLockedLocalAccount() throws Exception {
        // Active user: untrusted "superadmin" group is stripped by allowlist; local ROLE_BILLING is merged
        Saml2MockMvcHelper.AuthnRequestCapture capture = Saml2MockMvcHelper.initiatePostSso(mockMvc, "corp");
        String response = idp.responseBuilder()
                .nameId("opaque-sub-1")
                .audience("http://localhost/saml2/service-provider-metadata/corp")
                .destination("http://localhost/login/saml2/sso/corp")
                .inResponseTo(capture.requestId())
                .attribute("email", "alice@example.org")
                .attribute("groups", "engineering", "superadmin")
                .buildBase64();

        MvcResult acs = Saml2MockMvcHelper.postSamlResponse(
                mockMvc, "/login/saml2/sso/corp", response, capture.relayState(), capture.session());
        assertThat(acs.getResponse().getRedirectedUrl()).isEqualTo("/account");

        MockHttpSession session = (MockHttpSession) acs.getRequest().getSession(false);
        mockMvc.perform(get("/account").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string("alice@example.org|ROLE_ENGINEERING,ROLE_USER,ROLE_BILLING"));

        // Locked local account must be rejected even with a validly signed IdP assertion
        Saml2MockMvcHelper.AuthnRequestCapture lockedCapture = Saml2MockMvcHelper.initiatePostSso(mockMvc, "corp");
        String lockedResponse = idp.responseBuilder()
                .nameId("opaque-sub-2")
                .audience("http://localhost/saml2/service-provider-metadata/corp")
                .destination("http://localhost/login/saml2/sso/corp")
                .inResponseTo(lockedCapture.requestId())
                .attribute("email", "locked@example.org")
                .buildBase64();

        MvcResult lockedAcs = Saml2MockMvcHelper.postSamlResponse(
                mockMvc, "/login/saml2/sso/corp", lockedResponse, lockedCapture.relayState(), lockedCapture.session());
        assertThat(lockedAcs.getResponse().getRedirectedUrl()).isEqualTo("/error");
    }

    @TestConfiguration
    static class TestSamlConfig {
        @Bean
        InMemorySamlTestIdp idp() {
            return InMemorySamlTestIdp.create("https://corp-idp.example.org");
        }

        @Bean
        RelyingPartyRegistrationRepository relyingPartyRegistrationRepository(InMemorySamlTestIdp idp) {
            SamlTestCredentials sp = SamlTestCredentials.generateRsa("CN=user-auth-sp");
            return new InMemoryRelyingPartyRegistrationRepository(idp.relyingPartyRegistration("corp", sp));
        }
    }
}

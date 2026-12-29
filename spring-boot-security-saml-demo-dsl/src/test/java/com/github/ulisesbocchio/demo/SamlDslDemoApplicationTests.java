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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(SamlDslDemoApplicationTests.TestSamlConfig.class)
class SamlDslDemoApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InMemorySamlTestIdp idp;

    @Test
    void customizerEnforcesAdminRoleAndPreservesCsrfProtection() throws Exception {
        mockMvc.perform(get("/public/health"))
                .andExpect(status().isOk())
                .andExpect(content().string("ok"));

        // Non-admin user receives 403 on /admin/panel
        MockHttpSession regularSession = signIn("bob@example.org", "users");
        mockMvc.perform(get("/admin/panel").session(regularSession))
                .andExpect(status().isForbidden());

        // Admin user accesses /admin/panel and must provide CSRF token on POST /action
        MockHttpSession adminSession = signIn("alice@example.org", "admin");
        mockMvc.perform(get("/admin/panel").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(content().string("admin:alice@example.org"));

        mockMvc.perform(post("/action").session(adminSession))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/action").session(adminSession).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string("done:alice@example.org"));
    }

    private MockHttpSession signIn(String nameId, String group) throws Exception {
        Saml2MockMvcHelper.AuthnRequestCapture capture = Saml2MockMvcHelper.initiatePostSso(mockMvc, "dsl");
        String samlResponse = idp.responseBuilder()
                .nameId(nameId)
                .audience("http://localhost/saml2/service-provider-metadata/dsl")
                .destination("http://localhost/login/saml2/sso/dsl")
                .inResponseTo(capture.requestId())
                .attribute("groups", group)
                .buildBase64();
        MvcResult result = Saml2MockMvcHelper.postSamlResponse(
                mockMvc, "/login/saml2/sso/dsl", samlResponse, capture.relayState(), capture.session());
        assertThat(result.getResponse().getStatus()).isEqualTo(302);
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    @TestConfiguration
    static class TestSamlConfig {
        @Bean
        InMemorySamlTestIdp idp() {
            return InMemorySamlTestIdp.create("https://dsl-idp.example.org");
        }

        @Bean
        RelyingPartyRegistrationRepository relyingPartyRegistrationRepository(InMemorySamlTestIdp idp) {
            SamlTestCredentials sp = SamlTestCredentials.generateRsa("CN=dsl-sp");
            return new InMemoryRelyingPartyRegistrationRepository(idp.relyingPartyRegistration("dsl", sp));
        }
    }
}

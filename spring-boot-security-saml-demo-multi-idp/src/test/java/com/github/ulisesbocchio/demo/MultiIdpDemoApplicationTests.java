package com.github.ulisesbocchio.demo;

import com.github.ulisesbocchio.spring.boot.security.saml.metadata.RefreshingRelyingPartyRegistrationRepository;
import com.github.ulisesbocchio.spring.boot.security.saml.test.InMemorySamlTestIdp;
import com.github.ulisesbocchio.spring.boot.security.saml.test.Saml2MockMvcHelper;
import com.github.ulisesbocchio.spring.boot.security.saml.test.SamlTestCredentials;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.saml2.provider.service.registration.RelyingPartyRegistrationRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(MultiIdpDemoApplicationTests.MultiIdpTestConfig.class)
class MultiIdpDemoApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    @Qualifier("oktaIdp")
    private InMemorySamlTestIdp oktaIdp;

    @Autowired
    @Qualifier("entraIdp")
    private InMemorySamlTestIdp entraIdp;

    @Test
    void redirectsToDiscoveryPageListsBothIdpsAndSignsInThroughBoth() throws Exception {
        mockMvc.perform(get("/whoami"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("/idpselection")));

        mockMvc.perform(get("/idpselection"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Okta Workforce")))
                .andExpect(content().string(containsString("Microsoft Entra ID")))
                .andExpect(content().string(containsString("/saml2/authenticate?registrationId=okta")))
                .andExpect(content().string(containsString("/saml2/authenticate?registrationId=entra")));

        assertLogin("okta", oktaIdp, "alice@okta.example");
        assertLogin("entra", entraIdp, "bob@entra.example");
    }

    private void assertLogin(String regId, InMemorySamlTestIdp idp, String user) throws Exception {
        Saml2MockMvcHelper.AuthnRequestCapture capture = Saml2MockMvcHelper.initiatePostSso(mockMvc, regId);
        String samlResponse = idp.responseBuilder()
                .nameId(user)
                .audience("http://localhost/saml2/service-provider-metadata/" + regId)
                .destination("http://localhost/login/saml2/sso/" + regId)
                .inResponseTo(capture.requestId())
                .buildBase64();

        MvcResult acs = Saml2MockMvcHelper.postSamlResponse(
                mockMvc, "/login/saml2/sso/" + regId, samlResponse, capture.relayState(), capture.session());
        assertThat(acs.getResponse().getStatus()).isEqualTo(302);
        assertThat(acs.getResponse().getRedirectedUrl()).isEqualTo("/whoami");

        MockHttpSession session = (MockHttpSession) acs.getRequest().getSession(false);
        mockMvc.perform(get("/whoami").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(regId + ":" + user));
    }

    @TestConfiguration
    static class MultiIdpTestConfig {
        @Bean
        InMemorySamlTestIdp oktaIdp() {
            return InMemorySamlTestIdp.create("https://okta.example.org/idp");
        }

        @Bean
        InMemorySamlTestIdp entraIdp() {
            return InMemorySamlTestIdp.create("https://entra.example.org/idp");
        }

        @Bean
        RelyingPartyRegistrationRepository relyingPartyRegistrationRepository(
                @Qualifier("oktaIdp") InMemorySamlTestIdp oktaIdp,
                @Qualifier("entraIdp") InMemorySamlTestIdp entraIdp) {
            SamlTestCredentials sp = SamlTestCredentials.generateRsa("CN=multi-idp-sp");
            return new RefreshingRelyingPartyRegistrationRepository(
                    () -> List.of(
                            oktaIdp.relyingPartyRegistration("okta", sp),
                            entraIdp.relyingPartyRegistration("entra", sp)
                    ),
                    Duration.ofMinutes(30)
            );
        }
    }
}

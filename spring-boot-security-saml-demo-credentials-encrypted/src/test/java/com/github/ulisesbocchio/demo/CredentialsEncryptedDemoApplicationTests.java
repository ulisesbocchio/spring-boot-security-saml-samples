package com.github.ulisesbocchio.demo;

import com.github.ulisesbocchio.spring.boot.security.saml.credential.Saml2CredentialBundle;
import com.github.ulisesbocchio.spring.boot.security.saml.credential.Saml2CredentialLoader;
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
import org.springframework.security.saml2.provider.service.registration.RelyingPartyRegistration;
import org.springframework.security.saml2.provider.service.registration.RelyingPartyRegistrationRepository;
import org.springframework.security.saml2.provider.service.registration.Saml2MessageBinding;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.util.FileSystemUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.cert.X509Certificate;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(CredentialsEncryptedDemoApplicationTests.EncryptedCredentialsConfig.class)
class CredentialsEncryptedDemoApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InMemorySamlTestIdp idp;

    @Autowired
    private X509Certificate spDecryptionCert;

    @Test
    void decryptsAes256GcmEncryptedAssertionUsingLoadedPkcs8AndPkcs12Credentials() throws Exception {
        Saml2MockMvcHelper.AuthnRequestCapture capture = Saml2MockMvcHelper.initiatePostSso(mockMvc, "vault");
        String encryptedResponse = idp.responseBuilder()
                .nameId("carol@example.org")
                .audience("http://localhost/saml2/service-provider-metadata/vault")
                .destination("http://localhost/login/saml2/sso/vault")
                .inResponseTo(capture.requestId())
                .attribute("clearance", "top-secret")
                .encryptAssertionFor(spDecryptionCert)
                .buildBase64();

        String rawXml = new String(Base64.getDecoder().decode(encryptedResponse), StandardCharsets.UTF_8);
        assertThat(rawXml).contains("EncryptedAssertion").doesNotContain("top-secret");

        MvcResult acs = Saml2MockMvcHelper.postSamlResponse(
                mockMvc, "/login/saml2/sso/vault", encryptedResponse, capture.relayState(), capture.session());
        assertThat(acs.getResponse().getStatus()).isEqualTo(302);
        assertThat(acs.getResponse().getRedirectedUrl()).isEqualTo("/vault");

        MockHttpSession session = (MockHttpSession) acs.getRequest().getSession(false);
        mockMvc.perform(get("/vault").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string("decrypted-for:carol@example.org:top-secret"));
    }

    @TestConfiguration
    static class EncryptedCredentialsConfig {

        @Bean
        InMemorySamlTestIdp ecIdp() {
            return InMemorySamlTestIdp.createEc("https://ec-idp.example.org");
        }

        @Bean
        Saml2CredentialBundle spDecryptionBundle(Saml2CredentialLoader loader) throws Exception {
            Path dir = Files.createTempDirectory("saml-demo-creds");
            try {
                SamlTestCredentials sp = SamlTestCredentials.generateRsa("CN=vault-sp");
                char[] pass = "demo-pkcs8-pass".toCharArray();

                Path keyPath = dir.resolve("sp-encrypted.pem");
                Path certPath = dir.resolve("sp.crt");
                Files.writeString(keyPath, sp.encryptedPrivateKeyPem(pass), StandardCharsets.US_ASCII);
                Files.writeString(certPath, sp.certificatePem(), StandardCharsets.US_ASCII);

                return loader.loadDecryptionCredential(keyPath.toUri().toString(), certPath.toUri().toString(), pass);
            } finally {
                FileSystemUtils.deleteRecursively(dir);
            }
        }

        @Bean
        X509Certificate spDecryptionCert(Saml2CredentialBundle bundle) {
            return bundle.leafCertificate();
        }

        @Bean
        RelyingPartyRegistrationRepository relyingPartyRegistrationRepository(
                InMemorySamlTestIdp ecIdp,
                Saml2CredentialLoader loader,
                Saml2CredentialBundle spDecryptionBundle) throws Exception {
            Path dir = Files.createTempDirectory("saml-demo-p12");
            Saml2CredentialBundle signingBundle;
            try {
                SamlTestCredentials spSign = SamlTestCredentials.generateRsa("CN=vault-sp-sign");
                char[] ksPass = "demo-p12-pass".toCharArray();
                Path p12Path = dir.resolve("sp-sign.p12");
                Files.write(p12Path, spSign.toKeyStoreBytes("PKCS12", "sp", ksPass, ksPass));

                signingBundle = loader.loadSigningCredentialFromKeyStore(
                        p12Path.toUri().toString(), "PKCS12", ksPass, "sp", ksPass);
            } finally {
                FileSystemUtils.deleteRecursively(dir);
            }

            RelyingPartyRegistration registration = RelyingPartyRegistration.withRegistrationId("vault")
                    .entityId("{baseUrl}/saml2/service-provider-metadata/{registrationId}")
                    .assertionConsumerServiceLocation("{baseUrl}/login/saml2/sso/{registrationId}")
                    .signingX509Credentials(c -> c.add(signingBundle.credential()))
                    .decryptionX509Credentials(c -> c.add(spDecryptionBundle.credential()))
                    .assertingPartyMetadata(party -> party
                            .entityId(ecIdp.entityId())
                            .singleSignOnServiceLocation(ecIdp.entityId() + "/sso")
                            .singleSignOnServiceBinding(Saml2MessageBinding.POST)
                            .verificationX509Credentials(c -> c.add(ecIdp.credentials().verificationCredential()))
                            .wantAuthnRequestsSigned(false))
                    .build();
            return new InMemoryRelyingPartyRegistrationRepository(registration);
        }
    }
}

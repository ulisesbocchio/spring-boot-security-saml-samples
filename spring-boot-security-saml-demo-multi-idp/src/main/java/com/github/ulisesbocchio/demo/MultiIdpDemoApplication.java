package com.github.ulisesbocchio.demo;

import com.github.ulisesbocchio.spring.boot.security.saml.annotation.SAMLUser;
import com.github.ulisesbocchio.spring.boot.security.saml.discovery.IdentityProviderSummary;
import com.github.ulisesbocchio.spring.boot.security.saml.discovery.IdpDiscoveryService;
import com.github.ulisesbocchio.spring.boot.security.saml.user.Saml2UserDetails;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@SpringBootApplication
public class MultiIdpDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(MultiIdpDemoApplication.class, args);
    }

    @RestController
    static class MultiIdpController {

        private final IdpDiscoveryService discoveryService;

        MultiIdpController(IdpDiscoveryService discoveryService) {
            this.discoveryService = discoveryService;
        }

        @GetMapping("/idpselection")
        List<IdentityProviderSummary> idpSelection() {
            return discoveryService.listIdentityProviders();
        }

        @GetMapping("/whoami")
        String whoami(@SAMLUser(required = true) Saml2UserDetails user) {
            return user.getRegistrationId() + ":" + user.getUsername();
        }
    }
}

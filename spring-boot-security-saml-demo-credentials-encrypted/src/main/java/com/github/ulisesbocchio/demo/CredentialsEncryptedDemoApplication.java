package com.github.ulisesbocchio.demo;

import com.github.ulisesbocchio.spring.boot.security.saml.annotation.SAMLUser;
import com.github.ulisesbocchio.spring.boot.security.saml.user.Saml2UserDetails;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
public class CredentialsEncryptedDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(CredentialsEncryptedDemoApplication.class, args);
    }

    @RestController
    static class VaultController {
        @GetMapping("/vault")
        String vault(@SAMLUser(required = true) Saml2UserDetails user) {
            return "decrypted-for:" + user.getUsername() + ":" + user.getFirstAttributeAsString("clearance").orElse("");
        }
    }
}

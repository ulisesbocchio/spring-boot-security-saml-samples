package com.github.ulisesbocchio.demo;

import com.github.ulisesbocchio.spring.boot.security.saml.annotation.SAMLUser;
import com.github.ulisesbocchio.spring.boot.security.saml.user.Saml2UserDetails;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
public class ReverseProxyDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReverseProxyDemoApplication.class, args);
    }

    @RestController
    static class ProxyController {
        @GetMapping("/app")
        String app(@SAMLUser(required = true) Saml2UserDetails user) {
            return "proxied:" + user.getUsername();
        }
    }
}

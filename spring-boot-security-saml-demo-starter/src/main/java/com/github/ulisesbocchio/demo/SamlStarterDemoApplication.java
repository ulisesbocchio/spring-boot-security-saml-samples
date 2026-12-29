package com.github.ulisesbocchio.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
public class SamlStarterDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(SamlStarterDemoApplication.class, args);
    }

    @RestController
    static class DemoController {

        @GetMapping("/")
        String index() {
            return "SAML 2.0 Service Provider Demo";
        }

        @GetMapping("/home")
        String home(Authentication authentication) {
            return "Hello, " + (authentication != null ? authentication.getName() : "anonymous");
        }
    }
}

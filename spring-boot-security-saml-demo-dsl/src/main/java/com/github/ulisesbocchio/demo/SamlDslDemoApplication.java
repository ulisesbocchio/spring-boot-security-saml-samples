package com.github.ulisesbocchio.demo;

import com.github.ulisesbocchio.spring.boot.security.saml.annotation.EnableSAMLSSO;
import com.github.ulisesbocchio.spring.boot.security.saml.annotation.SAMLUser;
import com.github.ulisesbocchio.spring.boot.security.saml.configurer.SamlServiceProviderCustomizer;
import com.github.ulisesbocchio.spring.boot.security.saml.user.Saml2UserDetails;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
@EnableSAMLSSO
public class SamlDslDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(SamlDslDemoApplication.class, args);
    }

    @Bean
    SamlServiceProviderCustomizer adminRouteCustomizer() {
        return http -> http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/admin/**").hasRole("ADMIN")
        );
    }

    @RestController
    static class DslController {

        @GetMapping("/public/health")
        String health() {
            return "ok";
        }

        @GetMapping("/admin/panel")
        String adminPanel(@SAMLUser(required = true) Saml2UserDetails user) {
            return "admin:" + user.getUsername();
        }

        @PostMapping("/action")
        String action(@SAMLUser(required = true) Saml2UserDetails user) {
            return "done:" + user.getUsername();
        }
    }
}

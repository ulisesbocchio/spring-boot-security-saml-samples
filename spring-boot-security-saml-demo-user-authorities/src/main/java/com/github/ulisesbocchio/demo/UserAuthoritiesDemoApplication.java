package com.github.ulisesbocchio.demo;

import com.github.ulisesbocchio.spring.boot.security.saml.annotation.SAMLUser;
import com.github.ulisesbocchio.spring.boot.security.saml.user.Saml2UserDetails;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.stream.Collectors;

@SpringBootApplication
public class UserAuthoritiesDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(UserAuthoritiesDemoApplication.class, args);
    }

    @Bean
    UserDetailsService localUserDetailsService() {
        return new InMemoryUserDetailsManager(
                User.withUsername("alice@example.org").password("").roles("BILLING").build(),
                User.withUsername("locked@example.org").password("").roles("USER").accountLocked(true).build()
        );
    }

    @RestController
    static class AccountController {
        @GetMapping("/account")
        String account(@SAMLUser(required = true) Saml2UserDetails user) {
            String roles = user.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .collect(Collectors.joining(","));
            return user.getUsername() + "|" + roles;
        }
    }
}

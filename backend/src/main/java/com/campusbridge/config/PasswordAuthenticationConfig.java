package com.campusbridge.config;

import com.campusbridge.core.account.mapper.UserMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration(proxyBeanMethods = false)
public class PasswordAuthenticationConfig {
    @Bean
    AuthenticationManager authenticationManager(UserMapper users, PasswordEncoder passwords) {
        var provider = new DaoAuthenticationProvider(email -> {
            var account = users.byEmail(email);
            if (account == null) {
                throw new UsernameNotFoundException("Unknown account");
            }
            return User.withUsername(account.getId().toString()).password(account.getPasswordHash())
                    .roles(account.getRole().name()).disabled(!Integer.valueOf(1).equals(account.getEnabled())).build();
        });
        provider.setPasswordEncoder(passwords);
        return new ProviderManager(provider);
    }
}

package com.project.loveconnection.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // Tắt tính năng chặn request, cho phép truy cập tất cả
            .authorizeHttpRequests((requests) -> requests
                .anyRequest().permitAll() 
            )
            // Tắt CSRF để form đăng nhập/đăng ký không bị lỗi 403
            .csrf(csrf -> csrf.disable())
            
            // Tắt khung đăng nhập mặc định của Spring Security
            .formLogin(form -> form.disable()) 
            
            // Tắt logout mặc định 
            .logout(logout -> logout.disable()); 

        return http.build();
    }
}
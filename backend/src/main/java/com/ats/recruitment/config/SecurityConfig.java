package com.ats.recruitment.config;

import com.ats.recruitment.security.CustomUserDetailsService;
import com.ats.recruitment.security.JwtAuthenticationFilter;
import com.ats.recruitment.security.JwtService;
import com.ats.recruitment.security.RestAccessDeniedHandler;
import com.ats.recruitment.security.RestAuthenticationEntryPoint;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Stateless JWT security configuration with role-based access control (CANDIDATE, RECRUITER, ADMIN).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final RestAuthenticationEntryPoint authenticationEntryPoint;
    private final RestAccessDeniedHandler accessDeniedHandler;
    private final ObjectProvider<JwtService> jwtServiceProvider;
    private final ObjectProvider<CustomUserDetailsService> userDetailsServiceProvider;

    public SecurityConfig(
            RestAuthenticationEntryPoint authenticationEntryPoint,
            RestAccessDeniedHandler accessDeniedHandler,
            ObjectProvider<JwtService> jwtServiceProvider,
            ObjectProvider<CustomUserDetailsService> userDetailsServiceProvider
    ) {
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.accessDeniedHandler = accessDeniedHandler;
        this.jwtServiceProvider = jwtServiceProvider;
        this.userDetailsServiceProvider = userDetailsServiceProvider;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/v1/health", "/api/v1/health/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/invitations/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/invitations/*/accept").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/company-registrations").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/webhooks/email-events").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/jobs", "/api/v1/jobs/*").permitAll()
                        .requestMatchers("/api/v1/auth/me").authenticated()
                        .requestMatchers("/api/v1/pipeline/**").authenticated()
                        .requestMatchers("/api/v1/resumes/**").authenticated()
                        .requestMatchers("/api/v1/notifications/**").authenticated()
                        .requestMatchers("/api/v1/candidate/**").hasRole("CANDIDATE")
                        .requestMatchers("/api/v1/recruiter/**").hasRole("RECRUITER")
                        .requestMatchers("/api/v1/interviewer/**").hasRole("INTERVIEWER")
                        .requestMatchers("/api/v1/company-admin/**").hasRole("COMPANY_ADMIN")
                        .requestMatchers("/api/v1/super-admin/**").hasAnyRole("SUPER_ADMIN", "ADMIN")
                        .requestMatchers("/api/v1/admin/**").hasAnyRole("SUPER_ADMIN", "ADMIN")
                        .requestMatchers("/api/v1/manage/**").hasAnyRole("RECRUITER", "COMPANY_ADMIN", "SUPER_ADMIN", "ADMIN")
                        .requestMatchers("/api/v1/interviews/**").hasAnyRole("INTERVIEWER", "RECRUITER", "COMPANY_ADMIN", "SUPER_ADMIN", "ADMIN")
                        .anyRequest().authenticated()
                );

        JwtService jwtService = jwtServiceProvider.getIfAvailable();
        CustomUserDetailsService userDetailsService = userDetailsServiceProvider.getIfAvailable();
        if (jwtService != null && userDetailsService != null) {
            http.addFilterBefore(
                    new JwtAuthenticationFilter(jwtService, userDetailsService),
                    UsernamePasswordAuthenticationFilter.class
            );
        }

        return http.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}

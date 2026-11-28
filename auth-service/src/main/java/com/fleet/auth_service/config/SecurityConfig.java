
package com.fleet.auth_service.config;

import com.fleet.auth_service.service.JwtService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Configuration
public class SecurityConfig {

    private final JwtService jwtService;

    public SecurityConfig(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http.csrf(c -> c.disable())
            .authorizeHttpRequests(a -> a
                .requestMatchers(
                    "/auth/login",
                    "/auth/register",
                    "/actuator/health"
                ).permitAll()
                .requestMatchers(
                    org.springframework.http.HttpMethod.DELETE, "/**"
                ).hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .exceptionHandling(e -> e
                .authenticationEntryPoint((request, response, exception) -> {
                    response.setStatus(401);
                    response.setContentType("application/json");
                    response.getWriter().write(
                        "{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Authentication required\"}"
                    );
                })
                .accessDeniedHandler((request, response, exception) -> {
                    response.setStatus(403);
                    response.setContentType("application/json");
                    response.getWriter().write(
                        "{\"status\":403,\"error\":\"Forbidden\",\"message\":\"Administrator role required\"}"
                    );
                })
            )
            .addFilterBefore(new OncePerRequestFilter() {

                @Override
                protected void doFilterInternal(
                        HttpServletRequest request,
                        HttpServletResponse response,
                        FilterChain chain)
                        throws IOException, jakarta.servlet.ServletException {

                    String header = request.getHeader("Authorization");

                    if (header != null && header.startsWith("Bearer ")) {
                        try {
                            String token = header.substring(7);
                            String username = jwtService.getUsername(token);
                            String role = jwtService.getRole(token);

                            SecurityContextHolder.getContext()
                                .setAuthentication(
                                    new UsernamePasswordAuthenticationToken(
                                        username,
                                        null,
                                        List.of(
                                            new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                                "ROLE_" + role
                                            )
                                        )
                                    )
                                );

                        } catch (RuntimeException exception) {
                            SecurityContextHolder.clearContext();
                        }
                    }

                    chain.doFilter(request, response);
                }

            }, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}

package com.fleet.maintenance_service.config;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.io.IOException;
import java.util.List;

@Configuration
public class ApiSecurityConfig {
    private final SecretKey key;
    public ApiSecurityConfig(@Value("${security.jwt.secret-base64}") String secret) { key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret)); }
    @Bean CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration cors = new CorsConfiguration(); cors.setAllowedOrigins(List.of("http://localhost:5173"));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")); cors.setAllowedHeaders(List.of("Authorization", "Content-Type")); cors.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource(); source.registerCorsConfiguration("/**", cors); return source;
    }
    @Bean SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(c -> c.disable()).cors(c -> {}).authorizeHttpRequests(a -> a.requestMatchers("/actuator/health").permitAll()
                .requestMatchers(org.springframework.http.HttpMethod.DELETE, "/maintenance/**").hasRole("ADMIN").anyRequest().authenticated())
            .exceptionHandling(e -> e.accessDeniedHandler((req, res, ex) -> { res.setStatus(403); res.setContentType("application/json"); res.getWriter().write("{\"status\":403,\"error\":\"Forbidden\",\"message\":\"Administrator role required\"}"); }))
            .addFilterBefore(new OncePerRequestFilter() {
                @Override protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain) throws IOException, jakarta.servlet.ServletException {
                    String auth = req.getHeader("Authorization");
                    if (auth == null || !auth.startsWith("Bearer ")) { reject(res, "Bearer token required"); return; }
                    try {
                        var claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(auth.substring(7)).getPayload();
                        String user = claims.getSubject();
                        Object rawRole = claims.get("role");
                        String role = rawRole == null ? "USER" : rawRole.toString().trim().toUpperCase();
                        if (role.startsWith("ROLE_")) role = role.substring(5);
                        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null,
                                List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + role))));
                    } catch (RuntimeException ex) { SecurityContextHolder.clearContext(); reject(res, "Token is invalid or expired"); return; }
                    chain.doFilter(req, res);
                }
                private void reject(HttpServletResponse res, String message) throws IOException { res.setStatus(401); res.setContentType("application/json"); res.getWriter().write("{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"" + message + "\"}"); }
            }, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}

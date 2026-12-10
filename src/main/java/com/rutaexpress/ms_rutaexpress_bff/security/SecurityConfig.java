package com.rutaexpress.ms_rutaexpress_bff.security;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.SupplierJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            JwtAuthenticationConverter roles,
                                            BearerTokenResolver bearerTokenResolver,
                                            @Qualifier("corsConfigurationSource") CorsConfigurationSource cors) throws Exception {
        return http
                .cors(config -> config.configurationSource(cors))
                .csrf(config -> config.disable())
                .sessionManagement(config -> config.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()

                        // Catalog
                        .requestMatchers(HttpMethod.GET, "/api/catalog/services")
                        .hasAnyRole("CLIENT", "DISPATCHER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/catalog/services")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/catalog/services/*")
                        .hasRole("ADMIN")

                        // Shipments & GPS Simulation
                        .requestMatchers(HttpMethod.POST, "/api/shipments")
                        .hasAnyRole("CLIENT", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/shipments/*/gps/simulate")
                        .hasAnyRole("DISPATCHER", "ADMIN", "CLIENT")
                        .requestMatchers(HttpMethod.PUT, "/api/shipments/*/status")
                        .hasAnyRole("DISPATCHER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/shipments", "/api/shipments/*")
                        .hasAnyRole("ADMIN", "DISPATCHER", "CLIENT", "AUDITOR")

                        // Realtime SSE & Notifications
                        .requestMatchers(HttpMethod.GET, "/api/realtime/**")
                        .hasAnyRole("ADMIN", "DISPATCHER", "CLIENT", "AUDITOR")

                        // Analytics & Audit (Kafka)
                        .requestMatchers(HttpMethod.GET, "/api/analytics/**", "/api/kafka/**")
                        .hasAnyRole("ADMIN", "AUDITOR", "DISPATCHER", "CLIENT")
                        .requestMatchers(HttpMethod.POST, "/api/kafka/topics")
                        .hasAnyRole("ADMIN", "AUDITOR")
                        .requestMatchers(HttpMethod.DELETE, "/api/kafka/topics/*")
                        .hasAnyRole("ADMIN", "AUDITOR")

                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth
                        .bearerTokenResolver(bearerTokenResolver)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(roles)))
                .build();
    }

    @Bean
    BearerTokenResolver bearerTokenResolver() {
        DefaultBearerTokenResolver resolver = new DefaultBearerTokenResolver();
        resolver.setAllowUriQueryParameter(true);
        return resolver;
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        var authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("roles");
        authorities.setAuthorityPrefix("ROLE_");
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    @Bean
    JwtDecoder jwtDecoder(
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuer,
            @Value("${rutaexpress.security.audience}") String audience) {
        if (issuer.isBlank() || audience.isBlank()) {
            throw new IllegalArgumentException("AZURE_ISSUER_URI and AZURE_AUDIENCE are required");
        }
        return new SupplierJwtDecoder(() -> {
            var decoder = NimbusJwtDecoder.withIssuerLocation(issuer).build();
            decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    JwtValidators.createDefaultWithIssuer(issuer), audienceValidator(audience)));
            return decoder;
        });
    }

    static OAuth2TokenValidator<Jwt> audienceValidator(String audience) {
        return token -> token.getAudience() != null && token.getAudience().contains(audience)
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token",
                "Token audience does not match this API", null));
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${rutaexpress.cors.allowed-origins:http://localhost:4200}") String allowedOrigins) {
        if (allowedOrigins == null || allowedOrigins.isBlank() || allowedOrigins.contains("*")) {
            throw new IllegalArgumentException("CORS requires explicit allowed origins");
        }

        var origins = new ArrayList<>(Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .toList());

        if (origins.isEmpty()) {
            throw new IllegalArgumentException("CORS requires explicit allowed origins");
        }

        if (!origins.contains("https://development.dg7gy8jk7nc8g.amplifyapp.com")) {
            origins.add("https://development.dg7gy8jk7nc8g.amplifyapp.com");
        }

        var config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("ETag", "Retry-After"));
        config.setAllowCredentials(false);
        config.setMaxAge(3600L);

        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
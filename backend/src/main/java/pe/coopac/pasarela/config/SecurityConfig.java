package pe.coopac.pasarela.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    private static final String METADATA = "/.well-known/oauth-protected-resource";

    @Bean
    SecurityFilterChain api(HttpSecurity http, PasarelaProperties properties) throws Exception {
        String challenge = "Bearer resource_metadata=\"" + properties.publicUrl() + METADATA + "\"";
        return http
                // Sin cookies ni sesión: el token viaja en la cabecera, así que CSRF no aplica.
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/actuator/health", METADATA, METADATA + "/mcp", "/demo/**").permitAll()
                        .requestMatchers("/mcp").hasAnyRole("ANALISTA_CREDITO", "JEFE_RIESGOS", "AGENTE_TI", "SUPERVISOR_TI")
                        .requestMatchers("/api/approvals/**").hasRole("SUPERVISOR_TI")
                        .requestMatchers(HttpMethod.GET, "/api/**").hasAnyRole("ADMIN_PASARELA", "AUDITOR")
                        .requestMatchers("/api/**").hasRole("ADMIN_PASARELA")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(o -> o
                        // RFC 9728: indica al cliente MCP qué proveedor de identidad usar.
                        .protectedResourceMetadata(p -> p.protectedResourceMetadataCustomizer(m -> m
                                .resource(properties.publicUrl() + "/mcp").authorizationServer(properties.identity().issuer())
                                .tlsClientCertificateBoundAccessTokens(false)))
                        .jwt(j -> j.jwtAuthenticationConverter(jwt -> CallerAuthentication.from(jwt, properties.identity())))
                        .authenticationEntryPoint((request, response, error) -> {
                            response.setHeader("WWW-Authenticate", challenge);
                            response.setStatus(HttpStatus.UNAUTHORIZED.value());
                        }))
                .build();
    }
}

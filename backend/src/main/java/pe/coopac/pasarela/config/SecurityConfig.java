package pe.coopac.pasarela.config;

import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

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
                        .jwt(j -> j.jwtAuthenticationConverter(jwt -> CallerAuthentication.from(jwt, properties.identity())))
                        .authenticationEntryPoint((request, response, error) -> {
                            response.setHeader("WWW-Authenticate", challenge);
                            response.setStatus(HttpStatus.UNAUTHORIZED.value());
                        }))
                .build();
    }

    /** RFC 9728: indica al cliente MCP qué proveedor de identidad usar. */
    @RestController
    static class ResourceMetadata {
        private final PasarelaProperties properties;

        ResourceMetadata(PasarelaProperties properties) {
            this.properties = properties;
        }

        @GetMapping({METADATA, METADATA + "/mcp"})
        Map<String, Object> metadata() {
            return Map.of("resource", properties.publicUrl() + "/mcp", "authorization_servers", List.of(properties.identity().issuer()));
        }
    }
}

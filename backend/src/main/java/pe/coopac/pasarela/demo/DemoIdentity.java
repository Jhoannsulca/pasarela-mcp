package pe.coopac.pasarela.demo;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.JOSEException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pe.coopac.pasarela.config.IdentityConfig;

/** SOLO DEMOSTRACIÓN: entrega tokens sin contraseña. No existe fuera del perfil `demo`. */
@Configuration
@Profile("demo")
class DemoIdentity {

    private static final String ISSUER = "http://demo.pasarela.local";
    private static final String AUDIENCE = "pasarela-mcp";

    private final RSAKey key = generate();

    DemoIdentity() {
        LoggerFactory.getLogger(DemoIdentity.class).warn("Perfil demo activo: cualquiera puede pedir un token. No lo uses en producción.");
    }

    @Bean
    JwtDecoder jwtDecoder() throws JOSEException {
        return IdentityConfig.validated(NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey()).build(), ISSUER, AUDIENCE);
    }

    @Bean
    JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
    }

    private static RSAKey generate() {
        try {
            return new RSAKeyGenerator(2048).keyID("demo").generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    record User(String usuario, String rol, String agencia, String descripcion) {}

    @RestController
    @RequestMapping("/demo")
    @Profile("demo")
    static class DemoController {

        private static final Map<String, User> USERS = Map.of(
                "ana", new User("ana", "ANALISTA_CREDITO", "Centro", "Analista de crédito, agencia Centro"),
                "nora", new User("nora", "ANALISTA_CREDITO", "Norte", "Analista de crédito, agencia Norte"),
                "raul", new User("raul", "JEFE_RIESGOS", "Central", "Jefatura de riesgos, todas las agencias"),
                "tomas", new User("tomas", "AGENTE_TI", "Central", "Agente de TI"),
                "sonia", new User("sonia", "SUPERVISOR_TI", "Central", "Supervisión de TI, aprueba tickets"),
                "elena", new User("elena", "AUDITOR", "Central", "Auditoría, solo lectura"),
                "admin", new User("admin", "ADMIN_PASARELA", "Central", "Administración de la pasarela"));

        private final JwtEncoder encoder;

        DemoController(JwtEncoder encoder) {
            this.encoder = encoder;
        }

        @GetMapping("/users")
        List<User> users() {
            return USERS.values().stream().sorted(java.util.Comparator.comparing(User::rol).thenComparing(User::usuario)).toList();
        }

        @PostMapping("/token")
        Map<String, Object> token(@RequestParam String usuario) {
            User user = USERS.get(usuario);
            if (user == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
            Duration life = Duration.ofHours(1);
            Instant now = Instant.now();
            var claims = JwtClaimsSet.builder().issuer(ISSUER).audience(List.of(AUDIENCE)).subject(user.usuario())
                    .issuedAt(now).expiresAt(now.plus(life)).claim("roles", List.of(user.rol())).claim("agencia", user.agencia()).build();
            return Map.of("access_token", encoder.encode(JwtEncoderParameters.from(claims)).getTokenValue(),
                    "token_type", "Bearer", "expires_in", life.toSeconds(), "usuario", user);
        }
    }
}

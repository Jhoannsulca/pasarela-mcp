package pe.coopac.pasarela.config;

import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.core.io.Resource;

@ConfigurationProperties("pasarela")
public record PasarelaProperties(ZoneId zone, Duration approvalTtl, @DefaultValue("120") int maxCallsPerMinute, String publicUrl, List<String> allowedOrigins,
                                 Identity identity, Intranet intranet) {

    /**
     * Adapta el JWT de la intranet o de un proveedor como Keycloak. Se indica `jwkSetUri` o `publicKey`; si faltan ambos,
     * las claves se descubren desde `issuer`. `rolesClaim` admite ruta: `realm_access.roles`. `roleMap` traduce sus roles a los de la pasarela.
     * Un rol sin traducción se descarta, salvo que el mapa esté vacío.
     */
    public record Identity(String issuer, String audience, String jwkSetUri, Resource publicKey, String rolesClaim, String agencyClaim, @DefaultValue Map<String, String> roleMap) {}

    public record Intranet(String baseUrl, String serviceToken) {}
}

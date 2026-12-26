package pe.coopac.pasarela.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/**
 * Validación del JWT. Cambiar de emisor es configuración, no código.
 * No se admite HS256: con una clave compartida, la pasarela también podría fabricar tokens de la intranet.
 */
@Configuration
public class IdentityConfig {

    @Bean
    @Profile("!demo")
    JwtDecoder jwtDecoder(PasarelaProperties properties) throws IOException {
        var identity = properties.identity();
        NimbusJwtDecoder decoder;
        if (identity.jwkSetUri() != null && !identity.jwkSetUri().isBlank()) {
            decoder = NimbusJwtDecoder.withJwkSetUri(identity.jwkSetUri()).build();
        } else if (identity.publicKey() != null) {
            try (InputStream pem = identity.publicKey().getInputStream()) {
                decoder = NimbusJwtDecoder.withPublicKey(RsaKeyConverters.x509().convert(pem)).build();
            }
        } else {
            decoder = NimbusJwtDecoder.withIssuerLocation(identity.issuer()).build();
        }
        return validated(decoder, identity.issuer(), identity.audience());
    }

    /** Exige emisor, audiencia, vencimiento y persona, además de la firma. */
    public static JwtDecoder validated(NimbusJwtDecoder decoder, String issuer, String audience) {
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer),
                new JwtClaimValidator<>(JwtClaimNames.EXP, exp -> exp != null),
                new JwtClaimValidator<String>(JwtClaimNames.SUB, sub -> sub != null && !sub.isBlank()),
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD, aud -> aud != null && aud.contains(audience))));
        return decoder;
    }
}

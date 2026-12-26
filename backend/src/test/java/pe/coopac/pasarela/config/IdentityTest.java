package pe.coopac.pasarela.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import pe.coopac.pasarela.config.PasarelaProperties.Identity;

/** El JWT de la intranet y el de Keycloak se adaptan solo con configuración. */
class IdentityTest {

    private static RSAKey key;
    private static JwtDecoder decoder;

    @BeforeAll
    static void prepare() throws Exception {
        key = new RSAKeyGenerator(2048).generate();
        String pem = "-----BEGIN PUBLIC KEY-----\n" + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(key.toRSAPublicKey().getEncoded())
                + "\n-----END PUBLIC KEY-----\n";
        var identity = new Identity("https://intranet.example", "pasarela-mcp", "", new ByteArrayResource(pem.getBytes()), "roles", "agencia", Map.of());
        decoder = new IdentityConfig().jwtDecoder(new PasarelaProperties(null, null, 0, null, null, identity, null));
    }

    private static JWTClaimsSet.Builder claims() {
        return new JWTClaimsSet.Builder().issuer("https://intranet.example").audience("pasarela-mcp").subject("ana")
                .expirationTime(Date.from(Instant.now().plusSeconds(600)));
    }

    private static String sign(JWTClaimsSet.Builder claims, RSAKey with) throws Exception {
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims.build());
        jwt.sign(new RSASSASigner(with));
        return jwt.serialize();
    }

    @Test
    void traduceRolesDeLaIntranet() throws Exception {
        var jwt = decoder.decode(sign(claims().claim("perfiles", List.of("CREDITOS", "OTRO_MODULO")).claim("sede", "Centro"), key));
        var identity = new Identity(null, null, null, null, "perfiles", "sede", Map.of("CREDITOS", "ANALISTA_CREDITO"));
        var caller = CallerAuthentication.caller(CallerAuthentication.from(jwt, identity));
        assertThat(caller.roles()).containsExactly("ANALISTA_CREDITO");
        assertThat(caller.agency()).isEqualTo("Centro");
    }

    @Test
    void leeRolesAnidadosDeKeycloak() throws Exception {
        var jwt = decoder.decode(sign(claims().claim("realm_access", Map.of("roles", List.of("AGENTE_TI"))), key));
        var identity = new Identity(null, null, null, null, "realm_access.roles", "agencia", Map.of());
        assertThat(CallerAuthentication.caller(CallerAuthentication.from(jwt, identity)).roles()).containsExactly("AGENTE_TI");
    }

    @Test
    void rechazaTokensAjenos() throws Exception {
        String otherAudience = sign(claims().audience("otra-app"), key);
        String otherIssuer = sign(claims().issuer("https://otro.example"), key);
        String expired = sign(claims().expirationTime(Date.from(Instant.now().minusSeconds(600))), key);
        String noExpiry = sign(claims().expirationTime(null), key);
        String noSubject = sign(claims().subject(null), key);
        var hs256 = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims().build());
        hs256.sign(new MACSigner(key.toRSAPublicKey().getEncoded()));
        String otherKey = sign(claims(), new RSAKeyGenerator(2048).generate());
        for (String token : List.of(otherAudience, otherIssuer, expired, noExpiry, noSubject, hs256.serialize(), otherKey)) {
            assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
        }
    }
}

package pe.coopac.pasarela.config;

import java.security.Principal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import pe.coopac.pasarela.gateway.Caller;

/** JWT validado, ya traducido a los roles de la pasarela. */
public final class CallerAuthentication extends JwtAuthenticationToken {

    private final transient Caller caller;

    private CallerAuthentication(Jwt jwt, Caller caller) {
        super(jwt, caller.roles().stream().map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList(), caller.subject());
        this.caller = caller;
    }

    static CallerAuthentication from(Jwt jwt, PasarelaProperties.Identity identity) {
        List<String> claimed = claim(jwt.getClaims(), identity.rolesClaim());
        Map<String, String> map = identity.roleMap();
        Set<String> roles = claimed.stream().map(r -> map.isEmpty() ? r : map.get(r)).filter(Objects::nonNull)
                .collect(Collectors.toCollection(TreeSet::new));
        return new CallerAuthentication(jwt, new Caller(jwt.getSubject(), roles, jwt.getClaimAsString(identity.agencyClaim())));
    }

    private static List<String> claim(Map<?, ?> claims, String path) {
        Object value = claims;
        for (String part : path.split("\\.")) {
            value = value instanceof Map<?, ?> map ? map.get(part) : null;
        }
        return value instanceof Collection<?> items ? items.stream().map(String::valueOf).toList()
                : value instanceof String text ? List.of(text) : List.of();
    }

    public static Caller caller(Principal principal) {
        if (principal instanceof CallerAuthentication authentication) {
            return authentication.caller;
        }
        throw new IllegalStateException("Falta una identidad validada");
    }
}

package pe.coopac.pasarela.gateway;

import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import pe.coopac.pasarela.config.PasarelaProperties;
import pe.coopac.pasarela.gateway.GatewayException.Code;

/** RBAC, horario y límites. Lee la base en cada llamada, para que un cambio valga de inmediato. */
@Service
class PolicyService {

    record Decision(boolean allAgencies, int maxPerMinute, int maxPerHour) {}

    private record Grant(String agencyScope, boolean onTime, int maxPerMinute, int maxPerHour) {}

    private final JdbcClient db;
    private final PasarelaProperties properties;

    PolicyService(JdbcClient db, PasarelaProperties properties) {
        this.db = db;
        this.properties = properties;
    }

    Set<String> visibleTools(Caller caller) {
        if (caller.roles().isEmpty()) {
            return Set.of();
        }
        return db.sql("""
                SELECT DISTINCT t.name FROM gw.tool t JOIN gw.tool_grant g ON g.tool = t.name
                WHERE t.enabled AND g.enabled AND g.role IN (:roles)""")
                .param("roles", caller.roles()).query(String.class).set();
    }

    Decision authorize(Caller caller, String tool) {
        List<Grant> grants = caller.roles().isEmpty() ? List.of() : db.sql("""
                SELECT g.agency_scope,
                       (now() AT TIME ZONE :zone)::time >= g.allowed_from
                         AND (now() AT TIME ZONE :zone)::time < g.allowed_to AS on_time,
                       t.max_per_minute, t.max_per_hour
                FROM gw.tool t JOIN gw.tool_grant g ON g.tool = t.name
                WHERE t.name = :tool AND t.enabled AND g.enabled AND g.role IN (:roles)""")
                .param("zone", properties.zone().getId()).param("tool", tool).param("roles", caller.roles())
                .query(Grant.class).list();
        if (grants.isEmpty()) {
            throw new GatewayException(Code.NO_AUTORIZADO, "SIN_PERMISO_O_APAGADA");
        }
        List<Grant> active = grants.stream().filter(Grant::onTime).toList();
        if (active.isEmpty()) {
            throw new GatewayException(Code.FUERA_DE_HORARIO, "FUERA_DE_HORARIO");
        }
        boolean all = active.stream().anyMatch(g -> g.agencyScope().equals("ALL"));
        return new Decision(all, active.getFirst().maxPerMinute(), active.getFirst().maxPerHour());
    }

    /**
     * Límite de la persona sumando todas las llamadas, también las rechazadas. Sin él, repetir llamadas
     * inválidas llenaría la auditoría. Devuelve cuántas van por encima del máximo.
     */
    int overGeneralLimit(Caller caller) {
        return hit(caller, "*", "MINUTE") - properties.maxCallsPerMinute();
    }

    void consume(Caller caller, String tool, Decision decision) {
        if (hit(caller, tool, "MINUTE") > decision.maxPerMinute()) {
            throw new GatewayException(Code.LIMITE_SUPERADO, "LIMITE_POR_MINUTO");
        }
        if (hit(caller, tool, "HOUR") > decision.maxPerHour()) {
            throw new GatewayException(Code.LIMITE_SUPERADO, "LIMITE_POR_HORA");
        }
    }

    private int hit(Caller caller, String tool, String period) {
        return db.sql("""
                INSERT INTO gw.rate_counter AS c (subject, tool, period, window_start, hits)
                VALUES (:subject, :tool, :period, date_trunc(:period, now()), 1)
                ON CONFLICT (subject, tool, period, window_start) DO UPDATE SET hits = c.hits + 1
                RETURNING hits""")
                .param("subject", caller.subject()).param("tool", tool).param("period", period)
                .query(Integer.class).single();
    }

    @org.springframework.scheduling.annotation.Scheduled(fixedDelayString = "PT1H")
    void purgeCounters() {
        db.sql("DELETE FROM gw.rate_counter WHERE window_start < now() - interval '2 hours'").update();
    }
}

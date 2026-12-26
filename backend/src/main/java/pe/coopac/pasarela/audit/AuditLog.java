package pe.coopac.pasarela.audit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import pe.coopac.pasarela.gateway.Caller;

/** Escribe y lee la auditoría. El número, la hora y el hash los pone PostgreSQL. */
@Service
public class AuditLog {

    private static final Logger log = LoggerFactory.getLogger(AuditLog.class);

    public enum Type {
        AUTORIZADA, DENEGADA, COMPLETADA, ERROR,
        APROBACION_SOLICITADA, APROBACION_DECIDIDA, APROBACION_EJECUTADA, CONFIGURACION
    }

    public record Event(UUID trace, Caller caller, Type type, String tool, String reason, JsonNode details, Integer durationMs) {}

    public record Row(long id, OffsetDateTime occurredAt, UUID traceId, String actor, String roles, String eventType,
                      String tool, String reason, JsonNode details, Integer durationMs, String hash) {}

    public record Verification(boolean intact, long total, Long firstBadId, String headHash) {}

    private final JdbcClient db;
    private final ObjectMapper json;

    AuditLog(JdbcClient db, ObjectMapper json) {
        this.db = db;
        this.json = json;
    }

    public void append(Event e) {
        // id, occurred_at, prev_hash y hash son provisionales: el disparador event_seal los reemplaza.
        db.sql("""
                INSERT INTO audit.event (id, occurred_at, trace_id, actor, roles, event_type, tool, reason, details, duration_ms, prev_hash, hash)
                VALUES (0, now(), :trace, :actor, :roles, :type, :tool, :reason, :details::jsonb, :duration, '', '')""")
                .param("trace", e.trace()).param("actor", e.caller().subject()).param("roles", String.join(",", e.caller().roles()))
                .param("type", e.type().name()).param("tool", e.tool()).param("reason", e.reason())
                .param("details", e.details() == null ? "{}" : e.details().toString()).param("duration", e.durationMs())
                .update();
    }

    public List<Row> search(Long before, String actor, String type, UUID trace, int limit) {
        return db.sql("""
                SELECT *, encode(hash, 'hex') AS hash_hex FROM audit.event
                WHERE (:before::bigint IS NULL OR id < :before) AND (:actor::text IS NULL OR actor = :actor)
                  AND (:type::text IS NULL OR event_type = :type) AND (:trace::uuid IS NULL OR trace_id = :trace)
                ORDER BY id DESC LIMIT :limit""")
                .param("before", before).param("actor", actor).param("type", type).param("trace", trace).param("limit", limit)
                .query(this::row).list();
    }

    public Verification verify() {
        return db.sql("SELECT * FROM audit.verify_chain()").query(Verification.class).single();
    }

    /** Ancla la cadena. Un SIEM debe recoger la línea AUDIT_CHECKPOINT y guardarla fuera de esta base. */
    @Scheduled(cron = "${pasarela.checkpoint-cron:0 0 * * * *}")
    public void checkpoint() {
        db.sql("""
                INSERT INTO audit.checkpoint (event_id, head_hash)
                SELECT id, hash FROM audit.event e
                WHERE id = (SELECT max(id) FROM audit.event)
                  AND NOT EXISTS (SELECT 1 FROM audit.checkpoint c WHERE c.event_id = e.id)
                RETURNING event_id, encode(head_hash, 'hex') AS head""")
                .query((rs, n) -> "AUDIT_CHECKPOINT evento=%d hash=%s".formatted(rs.getLong("event_id"), rs.getString("head")))
                .optional().ifPresent(log::info);
    }

    private Row row(ResultSet rs, int n) throws SQLException {
        try {
            return new Row(rs.getLong("id"), rs.getObject("occurred_at", OffsetDateTime.class), rs.getObject("trace_id", UUID.class),
                    rs.getString("actor"), rs.getString("roles"), rs.getString("event_type"), rs.getString("tool"), rs.getString("reason"),
                    json.readTree(rs.getString("details")), rs.getObject("duration_ms", Integer.class), rs.getString("hash_hex"));
        } catch (JsonProcessingException e) {
            throw new SQLException("Detalle de auditoría ilegible", e);
        }
    }
}

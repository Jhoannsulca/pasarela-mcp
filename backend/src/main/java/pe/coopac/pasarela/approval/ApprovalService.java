package pe.coopac.pasarela.approval;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import pe.coopac.pasarela.audit.AuditLog;
import pe.coopac.pasarela.audit.AuditLog.Event;
import pe.coopac.pasarela.audit.AuditLog.Type;
import pe.coopac.pasarela.config.PasarelaProperties;
import pe.coopac.pasarela.gateway.Caller;
import pe.coopac.pasarela.gateway.PiiMasker;

@Service
public class ApprovalService {

    private static final Logger log = LoggerFactory.getLogger(ApprovalService.class);

    public record Request(UUID id, String tool, JsonNode arguments, String requestedBy, OffsetDateTime requestedAt,
                          OffsetDateTime expiresAt, String status, String decidedBy, OffsetDateTime decidedAt,
                          String comment, String resultRef) {}

    /** Respuesta para el asistente. */
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Status(String solicitudId, String estado, String vence, String ticket, String siguientePaso) {}

    /** La solicitud no admite la acción pedida. El mensaje se puede mostrar. */
    public static class ConflictException extends RuntimeException {
        ConflictException(String message) {
            super(message);
        }
    }

    private static final String SELECT = """
            SELECT id, tool, arguments, requested_by, requested_at, expires_at,
                   CASE WHEN status = 'PENDIENTE' AND expires_at <= now() THEN 'VENCIDA' ELSE status END AS status,
                   decided_by, decided_at, comment, result_ref
            FROM gw.approval_request""";

    private final JdbcClient db;
    private final TransactionTemplate transaction;
    private final AuditLog audit;
    private final ObjectMapper json;
    private final PasarelaProperties properties;
    private final Map<String, ApprovableAction> actions;

    ApprovalService(JdbcClient db, TransactionTemplate transaction, AuditLog audit, ObjectMapper json,
                    PasarelaProperties properties, List<ApprovableAction> actions) {
        this.db = db;
        this.transaction = transaction;
        this.audit = audit;
        this.json = json;
        this.properties = properties;
        this.actions = actions.stream().collect(Collectors.toMap(ApprovableAction::tool, Function.identity()));
    }

    /** `arguments` debe llegar redactado: es lo que verá quien aprueba y lo que se ejecutará. */
    public Status submit(UUID trace, Caller caller, String tool, JsonNode arguments) {
        UUID id = UUID.randomUUID();
        transaction.executeWithoutResult(tx -> {
            db.sql("""
                    INSERT INTO gw.approval_request (id, tool, arguments, requested_by, expires_at)
                    VALUES (:id, :tool, :arguments::jsonb, :by, now() + make_interval(secs => :ttl))""")
                    .param("id", id).param("tool", tool).param("arguments", arguments.toString())
                    .param("by", caller.subject()).param("ttl", properties.approvalTtl().toSeconds()).update();
            audit.append(new Event(trace, caller, Type.APROBACION_SOLICITADA, tool, null, reference(id), null));
        });
        return status(find(id).orElseThrow());
    }

    public Optional<Status> statusFor(Caller caller, UUID id) {
        return find(id).filter(r -> r.requestedBy().equals(caller.subject())).map(this::status);
    }

    public List<Request> list() {
        return db.sql(SELECT + " ORDER BY (status = 'PENDIENTE' AND expires_at > now()) DESC, requested_at DESC LIMIT 100").query(this::map).list();
    }

    public Request decide(Caller caller, UUID id, boolean approve, String comment) {
        UUID trace = UUID.randomUUID();
        transaction.executeWithoutResult(tx -> {
            Request request = db.sql(SELECT + " WHERE id = :id FOR UPDATE").param("id", id).query(this::map).optional()
                    .orElseThrow(() -> new ConflictException("La solicitud no existe"));
            if (request.requestedBy().equals(caller.subject())) {
                throw new ConflictException("No puedes decidir tu propia solicitud");
            }
            if (!request.status().equals("PENDIENTE")) {
                throw new ConflictException("La solicitud ya está " + request.status().toLowerCase());
            }
            if (approve) {
                requireEnabled(request.tool());
            }
            String decision = approve ? "APROBADA" : "RECHAZADA";
            db.sql("""
                    UPDATE gw.approval_request SET status = :status, decided_by = :by, decided_at = now(), comment = :comment
                    WHERE id = :id""")
                    .param("status", decision).param("by", caller.subject()).param("id", id)
                    .param("comment", comment == null ? null : PiiMasker.text(comment)).update();
            audit.append(new Event(trace, caller, Type.APROBACION_DECIDIDA, request.tool(), decision, reference(id), null));
        });
        return approve ? execute(trace, caller, id) : find(id).orElseThrow();
    }

    /** Reintenta una solicitud aprobada cuya ejecución falló o quedó a medias. */
    public Request retry(Caller caller, UUID id) {
        return execute(UUID.randomUUID(), caller, id);
    }

    private Request execute(UUID trace, Caller caller, UUID id) {
        Request request = find(id).orElseThrow(() -> new ConflictException("La solicitud no existe"));
        if (!request.status().equals("APROBADA") && !request.status().equals("FALLIDA")) {
            throw new ConflictException("La solicitud no está lista para ejecutarse");
        }
        if (request.requestedBy().equals(caller.subject())) {
            throw new ConflictException("No puedes ejecutar tu propia solicitud");
        }
        requireEnabled(request.tool());
        String reference = null;
        try {
            reference = actions.get(request.tool()).execute(id, request.requestedBy(), request.arguments());
        } catch (RuntimeException e) {
            log.error("Traza {}: falló la ejecución de la solicitud {}", trace, id, e);
        }
        String status = reference == null ? "FALLIDA" : "EJECUTADA";
        String result = reference;
        transaction.executeWithoutResult(tx -> {
            // Si otro reintento terminó antes, su resultado se conserva.
            int updated = db.sql("""
                    UPDATE gw.approval_request SET status = :status, result_ref = :ref
                    WHERE id = :id AND status IN ('APROBADA', 'FALLIDA')""")
                    .param("status", status).param("ref", result).param("id", id).update();
            if (updated == 0) {
                return;
            }
            audit.append(new Event(trace, caller, Type.APROBACION_EJECUTADA, request.tool(), status, reference(id), null));
        });
        return find(id).orElseThrow();
    }

    /** Apagar una herramienta también detiene lo que ya estaba pedido o aprobado. Rechazar sigue permitido. */
    private void requireEnabled(String tool) {
        if (!db.sql("SELECT enabled FROM gw.tool WHERE name = :tool").param("tool", tool).query(Boolean.class).single()) {
            throw new ConflictException("La herramienta está apagada. La solicitud no se puede ejecutar hasta que la administración la encienda");
        }
    }

    private Optional<Request> find(UUID id) {
        return db.sql(SELECT + " WHERE id = :id").param("id", id).query(this::map).optional();
    }

    private Status status(Request r) {
        String next = switch (r.status()) {
            case "PENDIENTE" -> "El ticket todavía no existe. Otra persona debe aprobar la solicitud en el panel.";
            case "EJECUTADA" -> "El ticket ya fue creado.";
            case "RECHAZADA" -> "La solicitud fue rechazada. No se creó el ticket.";
            case "VENCIDA" -> "La solicitud venció sin decisión. Crea otra si aún hace falta.";
            default -> "La solicitud fue aprobada, pero el ticket aún no se creó. Avisa a la supervisión de TI.";
        };
        return new Status(r.id().toString(), r.status(), r.expiresAt().atZoneSameInstant(properties.zone()).toOffsetDateTime().toString(), r.resultRef(), next);
    }

    private static JsonNode reference(UUID id) {
        return JsonNodeFactory.instance.objectNode().put("solicitud", id.toString());
    }

    private Request map(ResultSet rs, int n) throws SQLException {
        try {
            return new Request(rs.getObject("id", UUID.class), rs.getString("tool"), json.readTree(rs.getString("arguments")),
                    rs.getString("requested_by"), rs.getObject("requested_at", OffsetDateTime.class),
                    rs.getObject("expires_at", OffsetDateTime.class), rs.getString("status"), rs.getString("decided_by"),
                    rs.getObject("decided_at", OffsetDateTime.class), rs.getString("comment"), rs.getString("result_ref"));
        } catch (JsonProcessingException e) {
            throw new SQLException("Argumentos ilegibles", e);
        }
    }
}

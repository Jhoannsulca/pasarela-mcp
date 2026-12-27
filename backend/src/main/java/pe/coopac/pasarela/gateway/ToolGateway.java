package pe.coopac.pasarela.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import pe.coopac.pasarela.approval.ApprovalService;
import pe.coopac.pasarela.audit.AuditLog;
import pe.coopac.pasarela.audit.AuditLog.Event;
import pe.coopac.pasarela.audit.AuditLog.Type;
import pe.coopac.pasarela.gateway.GatewayException.Code;
import pe.coopac.pasarela.gateway.ToolHandler.ToolCall;

/** Cadena de control por la que pasa toda llamada. El orden está explicado en docs/01-arquitectura.md. */
@Service
public class ToolGateway {

    private static final Logger log = LoggerFactory.getLogger(ToolGateway.class);

    /** `content` es la salida de la herramienta, o nulo si hubo error. */
    public record Outcome(JsonNode content, String error) {}

    private final ToolRegistry registry;
    private final PolicyService policy;
    private final SchemaValidator schemas;
    private final AuditLog audit;
    private final ApprovalService approvals;
    private final ObjectMapper json;

    ToolGateway(ToolRegistry registry, PolicyService policy, SchemaValidator schemas, AuditLog audit,
                ApprovalService approvals, ObjectMapper json) {
        this.registry = registry;
        this.policy = policy;
        this.schemas = schemas;
        this.audit = audit;
        this.approvals = approvals;
        this.json = json;
    }

    public List<ToolManifest> visibleTools(Caller caller) {
        var visible = policy.visibleTools(caller);
        return registry.all().stream().filter(t -> visible.contains(t.name())).toList();
    }

    public Outcome call(Caller caller, String tool, Map<String, Object> rawArguments) {
        UUID trace = UUID.randomUUID();
        long start = System.nanoTime();
        // Lo que llega del cliente se redacta antes de tocar la auditoría.
        String auditedName = shorten(PiiMasker.text(tool), 80);
        JsonNode arguments = json.valueToTree(rawArguments == null ? Map.of() : rawArguments);
        JsonNode auditedArguments = auditable(arguments);
        boolean authorized = false;
        try {
            int excess = policy.overGeneralLimit(caller);
            if (excess > 0) {
                var limit = new GatewayException(Code.LIMITE_SUPERADO, "LIMITE_GENERAL");
                // Se audita solo la primera de cada minuto.
                return excess == 1 ? fail(trace, caller, auditedName, false, limit, auditedArguments, start)
                        : error(trace, limit);
            }
            ToolManifest manifest = registry.find(tool)
                    .orElseThrow(() -> new GatewayException(Code.NO_AUTORIZADO, "NO_REGISTRADA"));
            var decision = policy.authorize(caller, tool);
            policy.consume(caller, tool, decision);
            List<String> problems = schemas.problems(manifest.inputSchema(), arguments);
            if (!problems.isEmpty()) {
                String detail = String.join("; ", problems);
                throw new GatewayException(Code.ENTRADA_INVALIDA, PiiMasker.text(detail), "ESQUEMA_DE_ENTRADA");
            }

            // Si esto falla no se ejecuta nada: sin registro no hay acceso.
            audit.append(new Event(trace, caller, Type.AUTORIZADA, auditedName, null, auditedArguments, null));
            authorized = true;

            Object result = manifest.requiresApproval()
                    ? approvals.submit(trace, caller, tool, PiiMasker.json(arguments, false))
                    : registry.handler(tool).call(new ToolCall(caller, decision.allAgencies(), arguments));
            JsonNode output = PiiMasker.json(json.valueToTree(result), false);

            problems = schemas.problems(manifest.outputSchema(), output);
            if (!problems.isEmpty()) {
                log.error("Traza {}: la salida de {} no cumple su contrato: {}", trace, tool, problems);
                throw new GatewayException(Code.ERROR_INTERNO, "ESQUEMA_DE_SALIDA");
            }
            audit.append(new Event(trace, caller, Type.COMPLETADA, auditedName, null, null, elapsed(start)));
            return new Outcome(output, null);
        } catch (GatewayException e) {
            return fail(trace, caller, auditedName, authorized, e, authorized ? null : auditedArguments, start);
        } catch (RuntimeException e) {
            log.error("Traza {}: falla en {}", trace, auditedName, e);
            return fail(trace, caller, auditedName, authorized,
                    new GatewayException(Code.ERROR_INTERNO, e.getClass().getSimpleName()), authorized ? null : auditedArguments, start);
        }
    }

    private Outcome fail(UUID trace, Caller caller, String tool, boolean authorized, GatewayException e, JsonNode details, long start) {
        Code code = e.code();
        try {
            // Pedir un dato ajeno o inexistente es un rechazo, no una falla: así aparece al buscar DENEGADA.
            boolean failure = code == Code.ERROR_INTERNO || code == Code.SERVICIO_NO_DISPONIBLE;
            Type type = failure || authorized && code != Code.NO_ENCONTRADO ? Type.ERROR : Type.DENEGADA;
            audit.append(new Event(trace, caller, type, tool, code + ":" + e.auditReason(), details, elapsed(start)));
        } catch (RuntimeException auditFailure) {
            log.error("Traza {}: no se pudo auditar un rechazo", trace, auditFailure);
        }
        return error(trace, e);
    }

    private static Outcome error(UUID trace, GatewayException e) {
        return new Outcome(null, "%s: %s (traza %s)".formatted(e.code(), e.publicMessage(), trace));
    }

    private JsonNode auditable(JsonNode arguments) {
        JsonNode masked = PiiMasker.json(arguments, true);
        return masked.toString().length() <= 4000 ? masked
                : JsonNodeFactory.instance.objectNode().put("omitido", "Los argumentos superan 4000 caracteres");
    }

    private static String shorten(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    private static int elapsed(long start) {
        return (int) ((System.nanoTime() - start) / 1_000_000);
    }
}

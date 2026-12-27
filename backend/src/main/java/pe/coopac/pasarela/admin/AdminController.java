package pe.coopac.pasarela.admin;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import pe.coopac.pasarela.approval.ApprovalService;
import pe.coopac.pasarela.audit.AuditLog;
import pe.coopac.pasarela.audit.AuditLog.Event;
import pe.coopac.pasarela.audit.AuditLog.Type;
import pe.coopac.pasarela.config.CallerAuthentication;
import pe.coopac.pasarela.gateway.ToolRegistry;

/** API del panel. Los roles por ruta están en SecurityConfig. Cada cambio se audita en la misma transacción. */
@RestController
@RequestMapping("/api")
class AdminController {

    record ToolState(String name, boolean enabled, int maxPerMinute, int maxPerHour, String updatedBy, OffsetDateTime updatedAt) {}

    record ToolView(String name, String title, String domain, String access, boolean requiresApproval, String description,
                    boolean enabled, int maxPerMinute, int maxPerHour, String updatedBy, OffsetDateTime updatedAt) {}

    record ToolUpdate(@NotNull Boolean enabled, @NotNull @Min(1) @Max(1000) Integer maxPerMinute,
                      @NotNull @Min(1) @Max(20000) Integer maxPerHour) {}

    record Grant(String tool, String role, String agencyScope, String allowedFrom, String allowedTo, boolean enabled,
                 String updatedBy, OffsetDateTime updatedAt) {}

    private static final String GRANT_VALUES = """
            agency_scope, to_char(allowed_from, 'HH24:MI') AS allowed_from,
            CASE allowed_to WHEN '24:00' THEN '24:00' ELSE to_char(allowed_to, 'HH24:MI') END AS allowed_to, enabled""";

    /** Parámetros que son una proporción: entre 0 y 1. */
    private static final Set<String> FRACTIONS = Set.of("RATIO_MAXIMO", "FRACCION_ALERTA", "FACTOR_CONVERSION");
    private static final Set<String> WHOLE = Set.of("PLAZO_MERCADO_MESES", "MAX_ENTIDADES");

    private static final String TIME = "^([01]\\d|2[0-3]):[0-5]\\d$|^24:00$";

    record GrantUpdate(@NotNull @Pattern(regexp = "OWN|ALL") String agencyScope, @NotNull @Pattern(regexp = TIME) String allowedFrom,
                       @NotNull @Pattern(regexp = TIME) String allowedTo, @NotNull Boolean enabled) {}

    record RiskParameter(String code, String creditType, BigDecimal value, String legalRef, String updatedBy, OffsetDateTime updatedAt) {}

    record RiskParameterUpdate(@NotNull @DecimalMin("0") @Max(1000) BigDecimal value) {}

    /** PostgreSQL no admite el carácter nulo. */
    private static final String NO_NULL = "[^\\x00]*";

    record Decision(@NotNull Boolean approve, @Size(max = 500) @Pattern(regexp = NO_NULL) String comment) {}

    private final JdbcClient db;
    private final ToolRegistry registry;
    private final AuditLog audit;
    private final ApprovalService approvals;
    private final ObjectMapper json;

    AdminController(JdbcClient db, ToolRegistry registry, AuditLog audit, ApprovalService approvals, ObjectMapper json) {
        this.db = db;
        this.registry = registry;
        this.audit = audit;
        this.approvals = approvals;
        this.json = json;
    }

    @GetMapping("/tools")
    List<ToolView> tools() {
        Map<String, ToolState> states = db.sql("SELECT * FROM gw.tool").query(ToolState.class).list().stream()
                .collect(Collectors.toMap(ToolState::name, Function.identity()));
        return registry.all().stream().map(t -> {
            ToolState s = states.get(t.name());
            return new ToolView(t.name(), t.title(), t.domain().name(), t.access().name(), t.requiresApproval(), t.description(),
                    s.enabled(), s.maxPerMinute(), s.maxPerHour(), s.updatedBy(), s.updatedAt());
        }).toList();
    }

    @PutMapping("/tools/{name}")
    @Transactional
    public void updateTool(@PathVariable String name, @Valid @RequestBody ToolUpdate u, Principal principal) {
        var before = current(db.sql("SELECT enabled, max_per_minute, max_per_hour FROM gw.tool WHERE name = :name FOR UPDATE")
                .param("name", name).query(ToolUpdate.class));
        db.sql("""
                UPDATE gw.tool SET enabled = :enabled, max_per_minute = :minute, max_per_hour = :hour, updated_by = :by, updated_at = now()
                WHERE name = :name""").param("enabled", u.enabled()).param("minute", u.maxPerMinute()).param("hour", u.maxPerHour())
                .param("by", principal.getName()).param("name", name).update();
        record(principal, name, "HERRAMIENTA", before, u);
    }

    @GetMapping("/grants")
    List<Grant> grants() {
        return db.sql("SELECT tool, role, " + GRANT_VALUES + ", updated_by, updated_at FROM gw.tool_grant ORDER BY tool, role")
                .query(Grant.class).list();
    }

    @PutMapping("/grants/{tool}/{role}")
    @Transactional
    public void updateGrant(@PathVariable String tool, @PathVariable String role, @Valid @RequestBody GrantUpdate u, Principal principal) {
        if (u.allowedFrom().compareTo(u.allowedTo()) >= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La hora de inicio debe ser anterior a la de fin");
        }
        var before = current(db.sql("SELECT " + GRANT_VALUES + " FROM gw.tool_grant WHERE tool = :tool AND role = :role FOR UPDATE")
                .param("tool", tool).param("role", role).query(GrantUpdate.class));
        db.sql("""
                UPDATE gw.tool_grant SET agency_scope = :scope, allowed_from = :from::time, allowed_to = :to::time, enabled = :enabled,
                       updated_by = :by, updated_at = now() WHERE tool = :tool AND role = :role""")
                .param("scope", u.agencyScope()).param("from", u.allowedFrom()).param("to", u.allowedTo()).param("enabled", u.enabled())
                .param("by", principal.getName()).param("tool", tool).param("role", role).update();
        record(principal, tool, "PERMISO:" + role, before, u);
    }

    @GetMapping("/risk-parameters")
    List<RiskParameter> riskParameters() {
        return db.sql("SELECT * FROM gw.risk_parameter ORDER BY code, credit_type").query(RiskParameter.class).list();
    }

    @PutMapping("/risk-parameters/{code}/{creditType}")
    @Transactional
    public void updateRiskParameter(@PathVariable String code, @PathVariable String creditType,
                                    @Valid @RequestBody RiskParameterUpdate u, Principal principal) {
        if (FRACTIONS.contains(code) && (u.value().signum() == 0 || u.value().compareTo(BigDecimal.ONE) > 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Debe ser mayor que 0 y no pasar de 1. Por ejemplo, 0.45 equivale a 45 %");
        }
        if (WHOLE.contains(code) && (u.value().signum() == 0 || u.value().stripTrailingZeros().scale() > 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Debe ser un número entero mayor que 0");
        }
        var before = current(db.sql("SELECT trim_scale(value) AS value FROM gw.risk_parameter WHERE code = :code AND credit_type = :type FOR UPDATE")
                .param("code", code).param("type", creditType).query(RiskParameterUpdate.class));
        db.sql("UPDATE gw.risk_parameter SET value = :value, updated_by = :by, updated_at = now() WHERE code = :code AND credit_type = :type")
                .param("value", u.value()).param("by", principal.getName()).param("code", code).param("type", creditType).update();
        record(principal, null, "PARAMETRO_DE_RIESGO:" + code + ":" + creditType, before, u);
    }

    @GetMapping("/approvals")
    List<ApprovalService.Request> approvals() {
        return approvals.list();
    }

    @PostMapping("/approvals/{id}/decision")
    ApprovalService.Request decide(@PathVariable UUID id, @Valid @RequestBody Decision d, Principal principal) {
        return approvals.decide(CallerAuthentication.caller(principal), id, d.approve(), d.comment());
    }

    @PostMapping("/approvals/{id}/retry")
    ApprovalService.Request retry(@PathVariable UUID id, Principal principal) {
        return approvals.retry(CallerAuthentication.caller(principal), id);
    }

    @GetMapping("/audit")
    List<AuditLog.Row> audit(@RequestParam(required = false) Long before, @RequestParam(required = false) @Pattern(regexp = NO_NULL) String actor,
                             @RequestParam(required = false) @Pattern(regexp = NO_NULL) String type, @RequestParam(required = false) UUID trace,
                             @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return audit.search(before, blank(actor), blank(type), trace, limit);
    }

    @GetMapping("/audit/verify")
    AuditLog.Verification verify() {
        return audit.verify();
    }

    @ExceptionHandler(ApprovalService.ConflictException.class)
    ProblemDetail conflict(ApprovalService.ConflictException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ProblemDetail invalid(Exception e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Hay un valor que no es válido. Revisa los números y las horas (HH:MM).");
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail status(ResponseStatusException e) {
        return ProblemDetail.forStatusAndDetail(e.getStatusCode(), e.getReason() == null ? "Solicitud no válida" : e.getReason());
    }

    private void record(Principal principal, String tool, String what, Object before, Object after) {
        audit.append(new Event(UUID.randomUUID(), CallerAuthentication.caller(principal), Type.CONFIGURACION, tool, what,
                json.valueToTree(Map.of("antes", before, "despues", after)), null));
    }

    /** Valor vigente, bloqueado hasta terminar el cambio. */
    private static <T> T current(JdbcClient.MappedQuerySpec<T> query) {
        return query.optional().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe"));
    }

    private static String blank(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}

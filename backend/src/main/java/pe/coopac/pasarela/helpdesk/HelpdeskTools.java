package pe.coopac.pasarela.helpdesk;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.coopac.pasarela.approval.ApprovableAction;
import pe.coopac.pasarela.approval.ApprovalService;
import pe.coopac.pasarela.gateway.GatewayException;
import pe.coopac.pasarela.gateway.GatewayException.Code;
import pe.coopac.pasarela.gateway.ToolHandler;
import pe.coopac.pasarela.helpdesk.ItsmPort.NewTicket;
import tools.jackson.databind.JsonNode;

/** Herramientas de la mesa de servicios. La única escritura es CreateTicket, y pasa por aprobación. */
@Configuration
class HelpdeskTools {

    /** Áreas que atiende esta versión. Para sumar otra hay que ampliar también los contratos y los permisos. */
    private static final Set<String> AREAS = Set.of("TI");

    @Bean
    ToolHandler searchKnowledge(KnowledgePort knowledge) {
        return ToolHandler.of("ti_buscar_conocimiento", call -> Map.of("resultados",
                knowledge.search(call.text("consulta"), call.integer("maximo", 3)).stream().map(a -> Map.of(
                        "codigo", a.code(), "titulo", a.title(), "categoria", a.category(), "contenido", a.content(),
                        "actualizado", a.updatedOn().toString())).toList()));
    }

    @Bean
    ToolHandler listTickets(ItsmPort itsm) {
        return ToolHandler.of("servicios_listar_tickets", call -> {
            String area = area(call.arguments());
            // Se filtra otra vez aquí, por si la API externa ignora el parámetro.
            var tickets = itsm.list(area, call.text("estado")).stream().filter(t -> t.area().equals(area))
                    .sorted(Comparator.comparingInt((ItsmPort.Ticket t) -> List.of("ALTA", "MEDIA", "BAJA").indexOf(t.priority()))
                            .thenComparing(ItsmPort.Ticket::createdAt)).toList();
            return Map.of("total", tickets.size(), "tickets", tickets.stream().limit(call.integer("maximo", 10)).map(t -> Map.of(
                    "codigo", t.code(), "area", t.area(), "estado", t.status(), "prioridad", t.priority(), "categoria", t.category(),
                    "asunto_no_confiable", t.subject())).toList());
        });
    }

    @Bean
    ToolHandler getTicket(ItsmPort itsm) {
        return ToolHandler.of("servicios_consultar_ticket", call -> itsm.find(call.text("ticket")).filter(t -> AREAS.contains(t.area())).map(t -> Map.of(
                        "codigo", t.code(), "area", t.area(), "estado", t.status(), "prioridad", t.priority(), "categoria", t.category(),
                        "solicitante", t.requester(), "creado", t.createdAt().truncatedTo(ChronoUnit.SECONDS).toString(),
                        "texto_no_confiable", Map.of("asunto", t.subject(), "descripcion", t.description())))
                .orElseThrow(() -> new GatewayException(Code.NO_ENCONTRADO, "TICKET_INEXISTENTE_O_DE_OTRA_AREA")));
    }

    @Bean
    ToolHandler getRequest(ApprovalService approvals) {
        return ToolHandler.of("servicios_consultar_solicitud", call -> approvals.statusFor(call.caller(), uuid(call.text("solicitud_id")))
                .orElseThrow(() -> new GatewayException(Code.NO_ENCONTRADO, "SOLICITUD_AJENA_O_INEXISTENTE")));
    }

    @Bean
    ToolHandler serviceStatus(ServiceStatusPort services) {
        return ToolHandler.of("ti_estado_servicios", call -> {
            String wanted = call.text("servicio");
            var found = services.current().stream().filter(s -> wanted == null || s.name().equalsIgnoreCase(wanted.trim())).toList();
            if (wanted != null && found.isEmpty()) {
                throw new GatewayException(Code.NO_ENCONTRADO, "SERVICIO_INEXISTENTE");
            }
            return Map.of("consultado", OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString(),
                    "servicios", found.stream().map(s -> Map.of("nombre", s.name(), "estado", s.status(), "detalle", s.detail(),
                            "desde", s.since().truncatedTo(ChronoUnit.SECONDS).toString())).toList());
        });
    }

    @Bean
    ApprovableAction createTicket(ItsmPort itsm) {
        return new ApprovableAction() {
            @Override
            public String tool() {
                return "servicios_crear_ticket";
            }

            @Override
            public String execute(UUID requestId, String requestedBy, JsonNode a) {
                return itsm.create(requestId, new NewTicket(area(a), requestedBy, a.get("asunto").asString(), a.get("descripcion").asString(),
                        a.get("categoria").asString(), a.get("prioridad").asString()));
            }
        };
    }

    private static String area(JsonNode arguments) {
        return arguments.path("area").asString("TI");
    }

    private static UUID uuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            throw new GatewayException(Code.NO_ENCONTRADO, "SOLICITUD_MAL_FORMADA");
        }
    }
}

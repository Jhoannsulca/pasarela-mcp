package pe.coopac.asistente;

import com.fasterxml.jackson.databind.JsonNode;
import io.modelcontextprotocol.client.transport.McpHttpClientTransportAuthorizationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Une el chat, el modelo y la pasarela. No tiene permisos propios ni valida el token: lo reenvía, y es la
 * pasarela quien decide con la identidad de la persona.
 */
@RestController
class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);
    /** Evita que un modelo repita llamadas sin fin. */
    private static final int MAX_CALLS = 4;

    record Line(@NotBlank String author, @NotNull @Size(max = 4000) String text) {}

    enum Engine { SIMULADA, OLLAMA }

    /** Sin `engine` responde la IA simulada. */
    record Question(@NotBlank @Size(max = 1000) String text, @NotNull @Size(max = 20) List<@Valid Line> history, Engine engine) {}

    record ToolName(String name, String title) {}

    /** Una llamada a la pasarela, tal como la muestra la pantalla. */
    record Step(String tool, Map<String, Object> arguments, JsonNode result, String error, long millis) {}

    record Reply(String text, boolean simulated, List<ToolName> tools, List<Step> steps) {}

    private final SimulatedModel simulated;
    private final OllamaModel ollama;
    private final GatewayClient gateway;

    ChatController(SimulatedModel simulated, OllamaModel ollama, GatewayClient gateway) {
        this.simulated = simulated;
        this.ollama = ollama;
        this.gateway = gateway;
    }

    @GetMapping("/asistente-api/ollama")
    OllamaModel.Status ollama() {
        return ollama.status();
    }

    @PostMapping("/asistente-api/mensajes")
    Reply ask(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization, @Valid @RequestBody Question question) {
        Model model = question.engine() == Engine.OLLAMA ? ollama : simulated;
        var history = question.history().stream().map(l -> new Model.Message(l.author(), l.text())).toList();
        try (var session = gateway.open(authorization)) {
            List<Model.Tool> tools = session.tools();
            var names = tools.stream().map(t -> new ToolName(t.name(), t.title())).toList();
            var steps = new ArrayList<Step>();
            var observations = new ArrayList<Model.Observation>();
            while (true) {
                Model.Decision decision;
                try {
                    decision = model.next(new Model.Turn(session.instructions(), history, question.text(), tools, List.copyOf(observations)));
                } catch (Model.UnavailableException e) {
                    if (steps.isEmpty()) {
                        throw e;
                    }
                    // Lo consultado ya ocurrió: se muestra, para que nadie repita, por ejemplo, la creación de un ticket.
                    log.warn("El modelo falló después de consultar la pasarela", e);
                    decision = new Model.Answer(e.getMessage() + " La pasarela sí respondió: mira abajo qué pasó por detrás.");
                }
                switch (decision) {
                    case Model.Answer answer -> {
                        return new Reply(answer.text(), model.simulated(), names, steps);
                    }
                    case Model.UseTool use when steps.size() < MAX_CALLS -> {
                        long start = System.nanoTime();
                        var observation = session.call(use);
                        observations.add(observation);
                        steps.add(new Step(use.name(), use.arguments(), observation.content(), observation.error(),
                                (System.nanoTime() - start) / 1_000_000));
                    }
                    case Model.UseTool ignored -> {
                        return new Reply("Hice varias consultas y no llegué a una respuesta. Prueba con una pregunta más concreta.",
                                model.simulated(), names, steps);
                    }
                }
            }
        }
    }

    @ExceptionHandler(Model.UnavailableException.class)
    ProblemDetail unavailable(Model.UnavailableException e) {
        log.warn("El modelo no está disponible", e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail unreadable(HttpMessageNotReadableException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "No se pudo leer la pregunta.");
    }

    @ExceptionHandler(RuntimeException.class)
    ProblemDetail failure(RuntimeException e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof McpHttpClientTransportAuthorizationException denied) {
                return ProblemDetail.forStatusAndDetail(HttpStatus.valueOf(denied.getResponseInfo().statusCode()),
                        "La pasarela no aceptó tu sesión o tu rol.");
            }
        }
        log.error("No se pudo consultar la pasarela", e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "El asistente no pudo comunicarse con la pasarela.");
    }
}

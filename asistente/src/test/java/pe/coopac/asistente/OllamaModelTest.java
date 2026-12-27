package pe.coopac.asistente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import pe.coopac.asistente.Model.Answer;
import pe.coopac.asistente.Model.Message;
import pe.coopac.asistente.Model.Observation;
import pe.coopac.asistente.Model.Tool;
import pe.coopac.asistente.Model.Turn;
import pe.coopac.asistente.Model.UseTool;

/** Prueba el diálogo con Ollama contra un servidor HTTP de mentira. */
class OllamaModelTest {

    private final ObjectMapper json = new ObjectMapper();
    private HttpServer server;
    private OllamaModel model;
    private volatile int status = 200;
    private volatile String reply = "{}";
    private volatile String tags = "{\"models\":[{\"name\":\"prueba:4b\"}]}";
    private volatile JsonNode received;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/chat", exchange -> {
            received = json.readTree(exchange.getRequestBody());
            send(exchange, status, reply);
        });
        server.createContext("/api/tags", exchange -> send(exchange, 200, tags));
        server.start();
        model = new OllamaModel(RestClient.builder(), json, "http://127.0.0.1:" + server.getAddress().getPort(), "prueba:4b", Duration.ofSeconds(5));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private static void send(com.sun.net.httpserver.HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static Turn turn(Observation... observations) {
        return new Turn("Decide el analista.", List.of(new Message("persona", "Hola"), new Message("asistente", "Dime")), "Evalúa a S-0002",
                List.of(new Tool("riesgo_evaluar_reglas", "Evaluar", "Evalúa a un socio", Map.of("type", "object"))), List.of(observations));
    }

    @Test
    void pideLaHerramientaQueEligeElModelo() {
        reply = "{\"message\":{\"content\":\"\",\"tool_calls\":[{\"function\":{\"name\":\"riesgo_evaluar_reglas\",\"arguments\":{\"socio\":\"S-0002\"}}}]}}";
        assertThat(model.next(turn())).isEqualTo(new UseTool("riesgo_evaluar_reglas", Map.of("socio", "S-0002")));
        assertThat(received.at("/tools/0/function/name").asText()).isEqualTo("riesgo_evaluar_reglas");
        assertThat(received.at("/messages/0/content").asText()).contains("Decide el analista.");
        assertThat(received.get("messages")).extracting(m -> m.get("role").asText()).containsExactly("system", "user", "assistant", "user");
    }

    @Test
    void devuelveAlModeloElResultadoYSuRechazo() {
        reply = "{\"message\":{\"content\":\" Listo. \"}}";
        var arguments = Map.<String, Object>of("socio", "S-0002");
        var decision = model.next(turn(new Observation("riesgo_evaluar_reglas", arguments, json.createObjectNode().put("estado", "ALERTA"), null),
                new Observation("riesgo_evaluar_reglas", arguments, null, "NO_ENCONTRADO: x")));
        assertThat(decision).isEqualTo(new Answer("Listo."));
        assertThat(received.at("/messages/4/tool_calls/0/function/arguments/socio").asText()).isEqualTo("S-0002");
        assertThat(received.at("/messages/5/tool_name").asText()).isEqualTo("riesgo_evaluar_reglas");
        assertThat(received.at("/messages/5/content").asText()).contains("ALERTA");
        assertThat(received.at("/messages/7/content").asText()).startsWith("ERROR NO_ENCONTRADO");
    }

    @Test
    void explicaQueHacerSiNoEstaListo() {
        assertThat(model.status().ready()).isTrue();
        status = 500;
        assertThatThrownBy(() -> model.next(turn())).isInstanceOf(Model.UnavailableException.class).hasMessageContaining("no terminó");
        status = 404;
        tags = "{\"models\":[]}";
        assertThat(model.status().detail()).contains("ollama pull prueba:4b");
        assertThatThrownBy(() -> model.next(turn())).isInstanceOf(Model.UnavailableException.class).hasMessageContaining("ollama pull prueba:4b");
        server.stop(0);
        assertThat(model.status().detail()).contains("Ollama no responde");
        assertThatThrownBy(() -> model.next(turn())).isInstanceOf(Model.UnavailableException.class).hasMessageContaining("Ollama no responde");
    }
}

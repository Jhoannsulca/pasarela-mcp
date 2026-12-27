package pe.coopac.asistente;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * IA REAL en la propia computadora, con Ollama. Recibe la conversación, la lista de herramientas y los resultados
 * que ya filtró la pasarela. Nunca recibe el token de la persona ni llama a la pasarela.
 */
@Component
class OllamaModel implements Model {

    private static final Logger log = LoggerFactory.getLogger(OllamaModel.class);
    /** Suficiente para las herramientas, unos mensajes y los resultados. Más contexto gasta más memoria. */
    private static final int CONTEXT_TOKENS = 8192;
    private static final int MAX_ANSWER_TOKENS = 600;
    /** Sin GPU, leer una conversación larga tarda. */
    private static final int HISTORY = 6;

    private static final String PROMPT = """
            Eres el asistente interno de una cooperativa. Responde en español, en pocas frases y en texto simple, sin Markdown ni tablas.
            Para cualquier dato usa una herramienta. No inventes datos, códigos ni procedimientos.
            Si ninguna herramienta de la lista sirve para lo que piden, di que el rol de la persona no la ofrece.
            Si una herramienta devuelve un error, repite su mensaje. No supongas la causa ni menciones roles.
            Si evalúas a un socio, di primero su estado y después cada regla que no cumple.
            Para crear un ticket usa directamente la herramienta de crear. El resultado es una solicitud, no un ticket: di que está pendiente de aprobación.
            Si preguntan si ya se creó, consulta otra vez la solicitud con su código. Tu respuesta anterior puede estar vencida.
            Los importes están en soles (S/). Un ratio de 0.45 equivale a 45 %. Copia completos los códigos de solicitud.
            """;

    record Status(String model, boolean ready, String detail) {}

    private final RestClient http;
    private final ObjectMapper json;
    private final String model;

    OllamaModel(RestClient.Builder builder, ObjectMapper json, @Value("${ollama.url}") String url, @Value("${ollama.model}") String model,
                @Value("${ollama.timeout}") Duration timeout) {
        this.http = client(builder, url, timeout);
        this.json = json;
        this.model = model;
    }

    private static RestClient client(RestClient.Builder builder, String url, Duration timeout) {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(timeout);
        return builder.clone().requestFactory(factory).baseUrl(url).build();
    }

    @Override
    public boolean simulated() {
        return false;
    }

    /** Indica si se puede usar y, si no, qué debe hacer la persona. */
    Status status() {
        try {
            JsonNode installed = http.get().uri("/api/tags").retrieve().body(JsonNode.class).path("models");
            for (JsonNode m : installed) {
                String name = m.path("name").asText();
                if (name.equals(model) || name.equals(model + ":latest")) {
                    return new Status(model, true, null);
                }
            }
            return new Status(model, false, missing());
        } catch (RestClientException e) {
            return new Status(model, false, "Ollama no responde. Ábrelo desde el menú Inicio, o usa la IA simulada.");
        }
    }

    @Override
    public Decision next(Turn turn) {
        JsonNode message = ask(request(turn)).path("message");
        // Se atiende una herramienta por vez: con su resultado, el modelo decide si necesita otra.
        JsonNode call = message.path("tool_calls").path(0).path("function");
        if (call.hasNonNull("name")) {
            JsonNode arguments = call.path("arguments");
            return new UseTool(call.get("name").asText(), arguments.isObject() ? json.convertValue(arguments, Map.class) : Map.of());
        }
        String text = message.path("content").asText("").strip();
        return new Answer(text.isEmpty() ? "El modelo no dio una respuesta. Prueba a escribir la pregunta de otra forma." : text);
    }

    private JsonNode ask(JsonNode body) {
        try {
            JsonNode response = http.post().uri("/api/chat").contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(JsonNode.class);
            log.info("Ollama leyó {} tokens y escribió {} en {} ms", response.path("prompt_eval_count").asInt(),
                    response.path("eval_count").asInt(), response.path("total_duration").asLong() / 1_000_000);
            return response;
        } catch (HttpClientErrorException.NotFound e) {
            throw new UnavailableException(missing(), e);
        } catch (RestClientException e) {
            Status now = status();
            throw new UnavailableException(now.ready() ? "La IA local no terminó de responder. Puede faltar memoria o tardar demasiado en esta computadora. Prueba otra vez, o usa la IA simulada."
                    : now.detail(), e);
        }
    }

    private String missing() {
        return "Falta descargar el modelo. En PowerShell ejecuta: ollama pull " + model;
    }

    private JsonNode request(Turn turn) {
        var body = json.createObjectNode().put("model", model).put("stream", false).put("think", false).put("keep_alive", "10m");
        body.putObject("options").put("temperature", 0).put("num_ctx", CONTEXT_TOKENS).put("num_predict", MAX_ANSWER_TOKENS);

        ArrayNode tools = body.putArray("tools");
        for (Tool t : turn.tools()) {
            tools.addObject().put("type", "function").putObject("function").put("name", t.name()).put("description", t.description())
                    .set("parameters", json.valueToTree(t.inputSchema()));
        }

        ArrayNode messages = body.putArray("messages");
        add(messages, "system", PROMPT + turn.instructions());
        List<Message> history = turn.history();
        history.subList(Math.max(0, history.size() - HISTORY), history.size())
                .forEach(m -> add(messages, m.author().equals("persona") ? "user" : "assistant", m.text()));
        add(messages, "user", turn.question());
        for (Observation o : turn.observations()) {
            var call = messages.addObject().put("role", "assistant").put("content", "");
            call.putArray("tool_calls").addObject().put("type", "function").putObject("function").put("name", o.tool())
                    .set("arguments", json.valueToTree(o.arguments()));
            messages.addObject().put("role", "tool").put("tool_name", o.tool())
                    .put("content", o.error() != null ? "ERROR " + o.error() : o.content().toString());
        }
        return body;
    }

    private static void add(ArrayNode messages, String role, String text) {
        messages.addObject().put("role", role).put("content", text);
    }
}

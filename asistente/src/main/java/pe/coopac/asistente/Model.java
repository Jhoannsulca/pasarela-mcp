package pe.coopac.asistente;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;

/**
 * El modelo de lenguaje. En cada turno pide usar una herramienta o da la respuesta final.
 * `SimulatedModel` usa reglas fijas y `OllamaModel`, una IA local. Para otra IA se escribe otra implementación.
 */
public interface Model {

    Decision next(Turn turn);

    /** `simulated` avisa a la pantalla que las respuestas no salen de una IA. */
    boolean simulated();

    /** El modelo no se puede usar ahora. El mensaje se muestra a la persona. */
    class UnavailableException extends RuntimeException {
        UnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /**
     * `instructions` son las reglas de uso que publica la pasarela. `observations`, los resultados de las herramientas
     * ya usadas para esta pregunta.
     */
    record Turn(String instructions, List<Message> history, String question, List<Tool> tools, List<Observation> observations) {}

    record Message(String author, String text) {}

    record Tool(String name, String title, String description, Map<String, Object> inputSchema) {}

    /** `content` es nulo si la pasarela rechazó la llamada; el motivo está en `error`. */
    record Observation(String tool, Map<String, Object> arguments, JsonNode content, String error) {}

    sealed interface Decision {}

    record UseTool(String name, Map<String, Object> arguments) implements Decision {}

    record Answer(String text) implements Decision {}
}

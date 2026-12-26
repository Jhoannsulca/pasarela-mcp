package pe.coopac.asistente;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;

/**
 * El modelo de lenguaje. En cada turno pide usar una herramienta o da la respuesta final.
 * Para usar una IA real se escribe otra implementación que llame a su API; el resto no cambia.
 */
public interface Model {

    Decision next(Turn turn);

    /** `simulated` avisa a la pantalla que las respuestas no salen de una IA. */
    boolean simulated();

    /** `observations` son los resultados de las herramientas ya usadas para esta pregunta. */
    record Turn(List<Message> history, String question, List<Tool> tools, List<Observation> observations) {}

    record Message(String author, String text) {}

    record Tool(String name, String title, String description, Map<String, Object> inputSchema) {}

    /** `content` es nulo si la pasarela rechazó la llamada; el motivo está en `error`. */
    record Observation(String tool, JsonNode content, String error) {}

    sealed interface Decision {}

    record UseTool(String name, Map<String, Object> arguments) implements Decision {}

    record Answer(String text) implements Decision {}
}

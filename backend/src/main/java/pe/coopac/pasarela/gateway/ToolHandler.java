package pe.coopac.pasarela.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.function.Function;

/** Implementación de una herramienta. Recibe argumentos ya validados y a una persona ya autorizada. */
public interface ToolHandler {

    String name();

    Object call(ToolCall call);

    static ToolHandler of(String name, Function<ToolCall, Object> body) {
        return new ToolHandler() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public Object call(ToolCall call) {
                return body.apply(call);
            }
        };
    }

    /** `allAgencies` indica si el permiso alcanza a todas las agencias (ABAC). */
    record ToolCall(Caller caller, boolean allAgencies, JsonNode arguments) {
        public String text(String field) {
            return arguments.path(field).asText(null);
        }

        public int integer(String field, int fallback) {
            return arguments.path(field).asInt(fallback);
        }
    }
}

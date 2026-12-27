package pe.coopac.pasarela.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
class SchemaValidator {

    private static final Map<String, String> MESSAGES = Map.of(
            "required", "falta un campo obligatorio", "additionalProperties", "tiene un campo que no está permitido",
            "type", "tiene un tipo incorrecto", "pattern", "no tiene el formato esperado", "enum", "no es una opción válida",
            "minLength", "es demasiado corto", "maxLength", "es demasiado largo", "minimum", "es demasiado bajo",
            "exclusiveMinimum", "es demasiado bajo", "maximum", "es demasiado alto");

    private final SchemaRegistry registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
    private final Map<JsonNode, Schema> cache = new ConcurrentHashMap<>();

    /** Devuelve los problemas sin repetir los valores recibidos, que pueden contener datos personales. */
    List<String> problems(JsonNode schema, JsonNode value) {
        if (value.toString().contains("\\u0000")) {
            return List.of("La entrada tiene un carácter que no está permitido");
        }
        return cache.computeIfAbsent(schema, registry::getSchema).validate(value).stream()
                .map(SchemaValidator::describe).distinct().sorted().toList();
    }

    private static String describe(Error error) {
        String path = error.getInstanceLocation().toString();
        String where = path.isEmpty() || path.equals("/") ? "La entrada" : "`" + path.replaceFirst("^/", "") + "`";
        return where + " " + MESSAGES.getOrDefault(error.getKeyword(), "no cumple el contrato");
    }
}

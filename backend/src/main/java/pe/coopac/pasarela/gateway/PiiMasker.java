package pe.coopac.pasarela.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Oculta datos personales. Los campos conocidos se enmascaran al construir la respuesta; los textos
 * libres se revisan por patrón. Los nombres propios dentro de un texto libre no se detectan.
 */
public final class PiiMasker {

    private static final Pattern UUID = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");
    private static final Map<Pattern, String> PATTERNS = new LinkedHashMap<>();

    static {
        PATTERNS.put(Pattern.compile("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+"), "[correo oculto]");
        PATTERNS.put(Pattern.compile("(?<!\\d)(?:\\d[ -]?){12,19}\\d(?!\\d)"), "[cuenta oculta]");
        // RUC (el de una persona natural contiene su DNI) y cuentas cortas. Sin separadores, para no tocar fechas.
        PATTERNS.put(Pattern.compile("(?<!\\d)(?!51\\d{9}(?!\\d))\\d{10,12}(?!\\d)"), "[número oculto]");
        PATTERNS.put(Pattern.compile("(?<!\\d)(?:\\+?51[ -]?)?9\\d{2}[ -]?\\d{3}[ -]?\\d{3}(?!\\d)"), "[teléfono oculto]");
        PATTERNS.put(Pattern.compile("(?<!\\d)\\d{8}(?!\\d)"), "[DNI oculto]");
    }

    private PiiMasker() {}

    /** "María Prueba" -> "M. P." */
    public static String initials(String fullName) {
        return Arrays.stream(fullName.trim().split("\\s+"))
                .map(p -> p.substring(0, p.offsetByCodePoints(0, 1)) + ".").collect(Collectors.joining(" "));
    }

    public static String lastFour(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= 4 ? "****" : "****" + value.substring(value.length() - 4);
    }

    /** También reemplaza el carácter nulo: PostgreSQL no lo admite y la llamada quedaría sin auditar. */
    public static String text(String value) {
        value = value.replace('\0', '\uFFFD');
        if (UUID.matcher(value).matches()) {
            return value;
        }
        for (var entry : PATTERNS.entrySet()) {
            value = entry.getKey().matcher(value).replaceAll(entry.getValue());
        }
        return value;
    }

    /** Revisa todos los textos y claves de un JSON. Con `numbers`, también los números enteros. */
    public static JsonNode json(JsonNode node, boolean numbers) {
        var factory = JsonNodeFactory.instance;
        if (node.isTextual()) {
            return factory.textNode(text(node.textValue()));
        }
        if (numbers && node.isIntegralNumber()) {
            String masked = text(node.asText());
            return masked.equals(node.asText()) ? node : factory.textNode(masked);
        }
        if (node.isArray()) {
            var array = factory.arrayNode();
            node.forEach(item -> array.add(json(item, numbers)));
            return array;
        }
        if (node.isObject()) {
            var object = factory.objectNode();
            node.properties().forEach(e -> object.set(text(e.getKey()), json(e.getValue(), numbers)));
            return object;
        }
        return node;
    }
}

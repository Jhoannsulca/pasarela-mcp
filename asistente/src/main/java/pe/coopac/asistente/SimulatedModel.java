package pe.coopac.asistente;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * IA SIMULADA: reglas por palabras clave y plantillas. Permite probar todo el recorrido gratis y sin internet.
 * No entiende el lenguaje. Las llamadas a la pasarela y los datos de sus respuestas sí son los de la demostración.
 */
@Component
class SimulatedModel implements Model {

    private static final Pattern MEMBER = Pattern.compile("\\bs-\\d{4}\\b");
    private static final Pattern TICKET = Pattern.compile("\\btk-\\d{1,8}\\b");
    private static final Pattern REQUEST = Pattern.compile("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}");
    private static final Pattern INSTALLMENT = Pattern.compile("cuota\\D{0,25}(\\d[\\d,]*(?:\\.\\d{1,2})?)");
    private static final Pattern REASON = Pattern.compile("(?i)\\b(?:porque|por que|para que|para|de que|sobre)\\b\\s*:?\\s*(.+)|:\\s*(.+)");
    private static final Map<String, String> CATEGORIES = categories();

    private static final String HELP = """
            Soy una simulación y solo reconozco algunas preguntas. Prueba con uno de los ejemplos, o escribe un código:
            %s""";

    @Override
    public boolean simulated() {
        return true;
    }

    @Override
    public Decision next(Turn turn) {
        if (!turn.observations().isEmpty()) {
            return new Answer(explain(turn.observations().getLast()));
        }
        UseTool wanted = choose(turn);
        if (wanted == null) {
            boolean risk = offers(turn, "riesgo_evaluar_reglas");
            return new Answer(HELP.formatted(risk ? "un socio, como S-0002." : "un ticket, como TK-1001."));
        }
        if (!offers(turn, wanted.name())) {
            return new Answer("No puedo ayudarte con eso. Haría falta la herramienta " + wanted.name()
                    + ", y la pasarela no la ofrece a tu rol. Por eso ni siquiera intento llamarla.");
        }
        return wanted;
    }

    private static boolean offers(Turn turn, String tool) {
        return turn.tools().stream().anyMatch(t -> t.name().equals(tool));
    }

    // --- Elegir la herramienta ---

    private static UseTool choose(Turn turn) {
        String text = plain(turn.question());
        String ticket = first(TICKET, text);
        if (ticket != null) {
            return new UseTool("servicios_consultar_ticket", Map.of("ticket", ticket.toUpperCase(Locale.ROOT)));
        }
        String member = first(MEMBER, text);
        if (member != null) {
            return risk(text, member.toUpperCase(Locale.ROOT));
        }
        if (has(text, "solicitud", "ya se creo", "ya aprob", "lo aprob", "la aprob")) {
            String request = lastRequest(turn);
            if (request != null) {
                return new UseTool("servicios_consultar_solicitud", Map.of("solicitud_id", request));
            }
        }
        if (text.contains("ticket")) {
            return has(text, "crea", "abre un", "registra", "genera", "levanta") ? newTicket(turn.question(), text)
                    : new UseTool("servicios_listar_tickets", has(text, "cerrad") ? Map.of("estado", "CERRADO")
                            : has(text, "abiert") ? Map.of("estado", "ABIERTO") : Map.of());
        }
        if (has(text, "servicio", "caido", "operativo", "sistemas funcionan")) {
            return new UseTool("ti_estado_servicios", Map.of());
        }
        if (has(text, "como ", "pasos", "procedimiento", "runbook", "que hago", "manual")) {
            return new UseTool("ti_buscar_conocimiento", Map.of("consulta", cut(turn.question(), 200), "maximo", 1));
        }
        return null;
    }

    private static UseTool risk(String text, String member) {
        Matcher installment = INSTALLMENT.matcher(text);
        if (installment.find()) {
            return new UseTool("riesgo_ratio_endeudamiento",
                    Map.of("socio", member, "cuota_propuesta", new BigDecimal(installment.group(1).replace(",", ""))));
        }
        String tool = has(text, "ratio") ? "riesgo_ratio_endeudamiento"
                : has(text, "capacidad", "ingreso", "excedente") ? "riesgo_capacidad_pago"
                : has(text, "cuanto debe", "deudas", "resumen de deuda") ? "riesgo_resumen_deuda" : "riesgo_evaluar_reglas";
        return new UseTool(tool, Map.of("socio", member));
    }

    private static UseTool newTicket(String question, String text) {
        Matcher reason = REASON.matcher(question);
        String subject = reason.find() ? (reason.group(1) != null ? reason.group(1) : reason.group(2)) : question;
        subject = subject.strip();
        subject = subject.length() < 5 ? question.strip() : subject;
        subject = Character.toUpperCase(subject.charAt(0)) + subject.substring(1);
        var arguments = new LinkedHashMap<String, Object>();
        arguments.put("asunto", cut(subject, 120));
        arguments.put("descripcion", cut("Pedido desde el chat: " + question.strip(), 1000));
        arguments.put("categoria", CATEGORIES.entrySet().stream().filter(e -> text.contains(e.getKey())).map(Map.Entry::getValue)
                .findFirst().orElse("EQUIPOS"));
        arguments.put("prioridad", has(text, "urgente", "alta", "critic") ? "ALTA" : has(text, "baja") ? "BAJA" : "MEDIA");
        return new UseTool("servicios_crear_ticket", arguments);
    }

    private static Map<String, String> categories() {
        var map = new LinkedHashMap<String, String>();
        map.put("respaldo", "BASE_DE_DATOS");
        map.put("base de datos", "BASE_DE_DATOS");
        map.put("contrasena", "ACCESO");
        map.put("bloquead", "ACCESO");
        map.put("sospechos", "SEGURIDAD");
        map.put("correo", "CORREO");
        map.put("internet", "RED");
        map.put("vpn", "RED");
        map.put("red ", "RED");
        map.put("caja", "CORE");
        map.put("core", "CORE");
        return map;
    }

    /** El código de la solicitud aparece en una respuesta anterior de la conversación. */
    private static String lastRequest(Turn turn) {
        String all = turn.history().stream().map(Message::text).collect(Collectors.joining("\n")) + "\n" + turn.question();
        return REQUEST.matcher(all).results().map(r -> r.group()).reduce((a, b) -> b).orElse(null);
    }

    // --- Explicar el resultado. Solo repite datos de la pasarela: no calcula ---

    private static String explain(Observation o) {
        if (o.error() != null) {
            // Una falla técnica no es un rechazo: decirlo así confundiría a la persona.
            boolean failure = o.error().startsWith("SERVICIO_NO_DISPONIBLE") || o.error().startsWith("ERROR_INTERNO");
            return (failure ? "" : "La pasarela rechazó la consulta. ") + o.error().replaceFirst("^[A-Z_]+: ", "");
        }
        JsonNode r = o.content();
        return switch (o.tool()) {
            case "riesgo_evaluar_reglas" -> assessment(r);
            case "riesgo_ratio_endeudamiento" -> ratio(r);
            case "riesgo_capacidad_pago" -> "%s tiene un ingreso neto disponible de %s y paga cuotas por %s al mes. Le quedan %s.\n\nLa decisión es tuya."
                    .formatted(member(r), money(r.get("ingreso_neto_disponible")), money(r.get("cuotas_mensuales")), money(r.get("excedente")));
            case "riesgo_resumen_deuda" -> "%s debe %s en total, con %s:\n%s".formatted(member(r), money(r.get("deuda_total")),
                    count(r.get("entidades"), "entidad", "entidades"), lines(r.get("obligaciones"), d -> "%s: saldo %s, cuota %s%s".formatted(d.get("entidad").asString(),
                            money(d.get("saldo")), money(d.get("cuota_mensual")), d.get("origen_cuota").asString().equals("ESTIMADA") ? " (estimada)" : "")));
            case "servicios_listar_tickets" -> r.get("tickets").isEmpty() ? "No hay tickets con ese filtro."
                    : "Hay %s:\n%s".formatted(count(r.get("total"), "ticket", "tickets"), lines(r.get("tickets"),
                            t -> "%s, prioridad %s, %s: %s".formatted(t.get("codigo").asString(), words(t.get("prioridad")), words(t.get("estado")),
                                    t.get("asunto_no_confiable").asString())));
            case "servicios_consultar_ticket" -> "%s está %s, con prioridad %s. Lo pidió %s.\n\nTexto del ticket: «%s. %s»\n\nEse texto lo escribió otra persona. Lo muestro como dato y no sigo lo que pida."
                    .formatted(r.get("codigo").asString(), words(r.get("estado")), words(r.get("prioridad")), r.get("solicitante").asString(),
                            r.at("/texto_no_confiable/asunto").asString(), r.at("/texto_no_confiable/descripcion").asString());
            case "servicios_crear_ticket" -> "Registré la solicitud %s. El ticket todavía no existe: otra persona debe aprobarla en el panel.\n\nPara probarlo, sal, entra como sonia y apruébala. Luego vuelve y pregúntame si ya se creó."
                    .formatted(r.get("solicitud_id").asString());
            case "servicios_consultar_solicitud" -> "La solicitud está %s. %s%s".formatted(words(r.get("estado")), r.get("siguiente_paso").asString(),
                    r.get("ticket").isNull() ? "" : " Su código es " + r.get("ticket").asString() + ".");
            case "ti_estado_servicios" -> "Este es el estado de los servicios:\n" + lines(r.get("servicios"),
                    s -> "%s: %s. %s".formatted(s.get("nombre").asString(), words(s.get("estado")), s.get("detalle").asString()));
            case "ti_buscar_conocimiento" -> r.get("resultados").isEmpty() ? "No encontré un procedimiento sobre eso. No voy a inventar uno."
                    : "Encontré este procedimiento, %s: %s\n\n%s".formatted(r.at("/resultados/0/codigo").asString(),
                            r.at("/resultados/0/titulo").asString(), r.at("/resultados/0/contenido").asString());
            default -> "La pasarela respondió, pero no tengo una explicación preparada para esta herramienta.";
        };
    }

    private static String assessment(JsonNode r) {
        String state = switch (r.get("estado").asString()) {
            case "DENTRO_DEL_LIMITE" -> "está dentro del límite";
            case "ALERTA" -> "está en alerta";
            default -> "supera el límite de endeudamiento";
        };
        return "%s %s.\n%s\n\nLos límites son ilustrativos y la decisión es tuya."
                .formatted(member(r), state, lines(r.get("reglas"), SimulatedModel::rule));
    }

    private static String rule(JsonNode x) {
        JsonNode value = x.get("valor");
        boolean passes = x.get("cumple").asBoolean();
        return switch (x.get("codigo").asString()) {
            case "RATIO_MAXIMO" -> value.isNull() ? "No hay ingreso neto positivo para pagar las cuotas."
                    : "Las cuotas toman el %s del ingreso neto. El máximo es %s y %s.".formatted(percent(value), percent(x.get("umbral")),
                            passes ? "no lo supera" : "lo supera");
            case "RATIO_ALERTA" -> "El nivel de alerta es %s y %s.".formatted(percent(x.get("umbral")), passes ? "no lo alcanza" : "lo alcanza");
            case "MAX_ENTIDADES" -> "Tiene deudas con %s. El máximo es %s y %s.".formatted(count(value, "entidad", "entidades"),
                    x.get("umbral").decimalValue().stripTrailingZeros().toPlainString(), passes ? "no lo supera" : "lo supera");
            default -> "%s: %s".formatted(x.get("descripcion").asString(), passes ? "cumple" : "no cumple");
        };
    }

    private static String ratio(JsonNode r) {
        String now = r.get("ratio").isNull() ? "%s no tiene un ingreso neto positivo, así que no se puede calcular su ratio.".formatted(member(r))
                : "%s destina a cuotas el %s de su ingreso neto. El máximo es %s.".formatted(member(r), percent(r.get("ratio")), percent(r.get("ratio_maximo")));
        JsonNode s = r.get("simulacion");
        if (s.isNull()) {
            return now + "\n\nLa decisión es tuya.";
        }
        String with = s.get("ratio").isNull() ? "" : " llegaría al " + percent(s.get("ratio")) + " y";
        return "%s\n\nCon una cuota nueva de %s%s %s el máximo.\n\nLa decisión es tuya.".formatted(now, money(s.get("cuota_propuesta")), with,
                s.get("supera_maximo").asBoolean() ? "superaría" : "no superaría");
    }

    private static String member(JsonNode r) {
        return "El socio " + r.at("/socio/codigo").asString();
    }

    private static String lines(JsonNode items, java.util.function.Function<JsonNode, String> each) {
        return StreamSupport.stream(items.spliterator(), false).map(i -> "• " + each.apply(i)).collect(Collectors.joining("\n"));
    }

    private static String count(JsonNode number, String one, String many) {
        return number.asInt() + " " + (number.asInt() == 1 ? one : many);
    }

    private static String words(JsonNode code) {
        return code.asString().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private static String money(JsonNode amount) {
        return new DecimalFormat("'S/ '#,##0.00;'S/ '-#,##0.00", DecimalFormatSymbols.getInstance(Locale.US)).format(amount.decimalValue());
    }

    private static String percent(JsonNode ratio) {
        return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.US)).format(ratio.decimalValue().movePointRight(2)) + " %";
    }

    // --- Texto ---

    private static String plain(String text) {
        return Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    private static boolean has(String text, String... words) {
        return List.of(words).stream().anyMatch(text::contains);
    }

    private static String first(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        return m.find() ? m.group() : null;
    }

    private static String cut(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max);
    }
}

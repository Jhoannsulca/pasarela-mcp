package pe.coopac.asistente;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pe.coopac.asistente.Model.Answer;
import pe.coopac.asistente.Model.Message;
import pe.coopac.asistente.Model.Observation;
import pe.coopac.asistente.Model.Tool;
import pe.coopac.asistente.Model.Turn;
import pe.coopac.asistente.Model.UseTool;
import tools.jackson.databind.json.JsonMapper;

class SimulatedModelTest {

    private static final String REQUEST = "ce16310d-1735-4bb3-af55-80e6a34db4b0";
    private final SimulatedModel model = new SimulatedModel();

    private static List<Tool> tools(String... names) {
        return Stream.of(names).map(n -> new Tool(n, n, "", Map.of())).toList();
    }

    private static final List<Tool> ALL = tools("riesgo_evaluar_reglas", "riesgo_ratio_endeudamiento", "riesgo_capacidad_pago",
            "riesgo_resumen_deuda", "servicios_consultar_ticket", "servicios_listar_tickets", "servicios_crear_ticket",
            "servicios_consultar_solicitud", "ti_estado_servicios", "ti_buscar_conocimiento");

    private UseTool use(String question) {
        return (UseTool) model.next(new Turn("", List.of(new Message("asistente", "Registré la solicitud " + REQUEST)), question, ALL, List.of()));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Evalúa al socio S-0002|riesgo_evaluar_reglas", "¿Cuánto debe el socio s-0002?|riesgo_resumen_deuda",
            "¿Qué capacidad de pago tiene S-0001?|riesgo_capacidad_pago", "¿Y si S-0001 toma una cuota de 1,500.50?|riesgo_ratio_endeudamiento",
            "Resume el ticket TK-1005|servicios_consultar_ticket", "¿Qué tickets hay abiertos?|servicios_listar_tickets",
            "Crea un ticket porque falló el respaldo nocturno|servicios_crear_ticket", "¿Ya se creó?|servicios_consultar_solicitud",
            "¿Hay algún servicio caído?|ti_estado_servicios", "¿Cómo vuelvo atrás la actualización de PostgreSQL?|ti_buscar_conocimiento"})
    void eligeLaHerramienta(String question, String tool) {
        assertThat(use(question).name()).isEqualTo(tool);
    }

    @Test
    void preparaLosArgumentos() {
        assertThat(use("¿Y si S-0001 toma una cuota de 1,500.50?").arguments()).extractingByKey("cuota_propuesta").hasToString("1500.50");
        assertThat(use("¿Qué tickets hay abiertos?").arguments()).containsEntry("estado", "ABIERTO");
        assertThat(use("¿Ya se creó?").arguments()).containsEntry("solicitud_id", REQUEST);
        assertThat(use("Crea un ticket urgente porque falló el respaldo nocturno").arguments())
                .containsEntry("asunto", "Falló el respaldo nocturno").containsEntry("categoria", "BASE_DE_DATOS").containsEntry("prioridad", "ALTA");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "NO_ENCONTRADO: No se encontró (traza x)|La pasarela rechazó la consulta. No se encontró (traza x)",
            "SERVICIO_NO_DISPONIBLE: No responde (traza x)|No responde (traza x)", "ERROR_INTERNO: Avisa a TI (traza x)|Avisa a TI (traza x)"})
    void distingueUnRechazoDeUnaFalla(String error, String expected) {
        var decision = model.next(new Turn("", List.of(), "¿Hay algún servicio caído?", ALL, List.of(new Observation("ti_estado_servicios", Map.of(), null, error))));
        assertThat(((Answer) decision).text()).isEqualTo(expected);
    }

    @Test
    void noPideUnaHerramientaQueElRolNoTiene() {
        var decision = model.next(new Turn("", List.of(), "¿Qué tickets hay?", tools("riesgo_evaluar_reglas"), List.of()));
        assertThat(((Answer) decision).text()).contains("la pasarela no la ofrece a tu rol");
    }

    @Test
    void explicaUnRechazo() {
        var error = new Observation("riesgo_evaluar_reglas", Map.of(), null, "NO_ENCONTRADO: No se encontró un registro con ese código (traza x)");
        var decision = model.next(new Turn("", List.of(), "S-0004", ALL, List.of(error)));
        assertThat(((Answer) decision).text()).isEqualTo("La pasarela rechazó la consulta. No se encontró un registro con ese código (traza x)");
    }

    @Test
    void muestraElMaximoDeEntidadesSinDecimales() {
        var result = new JsonMapper().readTree("""
                {"socio": {"codigo": "S-0002"}, "estado": "ALERTA",
                 "reglas": [{"codigo": "MAX_ENTIDADES", "valor": 3, "umbral": 4.0000, "cumple": true}]}""");
        var decision = model.next(new Turn("", List.of(), "S-0002", ALL, List.of(new Observation("riesgo_evaluar_reglas", Map.of(), result, null))));
        assertThat(((Answer) decision).text()).contains("El máximo es 4 y no lo supera.");
    }
}

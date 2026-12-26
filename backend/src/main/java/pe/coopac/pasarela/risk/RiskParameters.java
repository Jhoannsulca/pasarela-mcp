package pe.coopac.pasarela.risk;

import java.math.BigDecimal;
import java.util.Map;

/** Reglas vigentes para un tipo de crédito, tal como están en gw.risk_parameter. */
public record RiskParameters(Map<String, Parameter> values) {

    public record Parameter(String code, BigDecimal value, String legalRef) {}

    public Parameter get(String code) {
        Parameter parameter = values.get(code);
        if (parameter == null) {
            throw new IllegalStateException("Falta el parámetro de riesgo " + code);
        }
        return parameter;
    }

    public BigDecimal value(String code) {
        return get(code).value();
    }
}

package pe.coopac.pasarela.risk;

import static java.math.BigDecimal.ZERO;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.coopac.pasarela.gateway.PiiMasker;
import pe.coopac.pasarela.gateway.ToolHandler;
import pe.coopac.pasarela.risk.CorePort.Member;
import pe.coopac.pasarela.risk.Obligation.Kind;
import pe.coopac.pasarela.risk.RiskCalculator.Line;
import pe.coopac.pasarela.risk.RiskCalculator.Rule;

/** Herramientas de riesgo. Todas son de lectura y ninguna decide un crédito. */
@Configuration
class RiskTools {

    private static final String NOTICE = "Cálculo automático con límites ilustrativos. La decisión es del analista.";

    private final RiskService risk;

    RiskTools(RiskService risk) {
        this.risk = risk;
    }

    @Bean
    ToolHandler debtSummary() {
        return ToolHandler.of("riesgo_resumen_deuda", call -> {
            var r = risk.assess(call);
            List<Line> lines = r.assessment().lines();
            return fields("socio", member(r.member()),
                    "deuda_interna", sum(lines, l -> l.internal() && l.obligation().kind() == Kind.DIRECTA),
                    "deuda_externa_directa", sum(lines, l -> !l.internal() && l.obligation().kind() == Kind.DIRECTA),
                    "deuda_potencial", sum(lines, l -> l.obligation().kind() == Kind.POTENCIAL),
                    "deuda_total", r.assessment().totalDebt(),
                    "entidades", r.assessment().entities(),
                    "obligaciones", lines.stream().map(RiskTools::line).toList(),
                    "aviso", NOTICE);
        });
    }

    @Bean
    ToolHandler paymentCapacity() {
        return ToolHandler.of("riesgo_capacidad_pago", call -> {
            var r = risk.assess(call);
            Member m = r.member();
            var a = r.assessment();
            return fields("socio", member(m), "ingreso_socio", m.income(), "ingreso_conyuge", m.spouseIncome(),
                    "descuentos_ley", m.legalDeductions(), "gastos_familiares", m.familyExpenses(), "costos_negocio", m.businessCosts(),
                    "ingreso_neto_disponible", a.netIncome(), "cuotas_mensuales", a.installments(),
                    "excedente", a.netIncome().subtract(a.installments()), "incluye_conyuge", a.includesSpouse(), "aviso", NOTICE);
        });
    }

    @Bean
    ToolHandler debtRatio() {
        return ToolHandler.of("riesgo_ratio_endeudamiento", call -> {
            var r = risk.assess(call);
            var a = r.assessment();
            BigDecimal maximum = r.parameters().value("RATIO_MAXIMO");
            Map<String, Object> simulation = null;
            if (call.arguments().has("cuota_propuesta")) {
                BigDecimal extra = call.arguments().get("cuota_propuesta").decimalValue();
                simulation = fields("cuota_propuesta", extra, "ratio", a.ratio(extra), "supera_maximo", a.exceeds(maximum, extra));
            }
            return fields("socio", member(r.member()), "cuotas_mensuales", a.installments(), "ingreso_neto_disponible", a.netIncome(),
                    "ratio", a.ratio(ZERO), "ratio_maximo", maximum, "simulacion", simulation, "aviso", NOTICE);
        });
    }

    @Bean
    ToolHandler evaluateRules() {
        return ToolHandler.of("riesgo_evaluar_reglas", call -> {
            var r = risk.assess(call);
            List<Rule> rules = RiskCalculator.rules(r.assessment(), r.parameters());
            return fields("socio", member(r.member()), "estado", RiskCalculator.state(rules), "ratio", r.assessment().ratio(ZERO),
                    "reglas", rules.stream().map(x -> fields("codigo", x.code(), "descripcion", x.description(), "valor", x.value(),
                            "umbral", x.threshold(), "cumple", x.passes(), "severidad", x.limit() ? "LIMITE" : "ALERTA",
                            "referencia", x.legalRef())).toList(),
                    "decision", "PENDIENTE_DEL_ANALISTA", "aviso", NOTICE);
        });
    }

    private static Map<String, Object> member(Member m) {
        return fields("codigo", m.code(), "nombre", PiiMasker.initials(m.fullName()), "dni", PiiMasker.lastFour(m.dni()),
                "agencia", m.agency(), "tipo_credito", m.creditType());
    }

    private static Map<String, Object> line(Line l) {
        Obligation o = l.obligation();
        return fields("origen", l.internal() ? "INTERNA" : "EXTERNA", "entidad", o.entity(), "titular", o.holder(), "clase", o.kind(),
                "tipo", o.creditType(), "saldo", o.balance(), "cuota_mensual", l.installment(),
                "origen_cuota", l.estimated() ? "ESTIMADA" : "INFORMADA", "cuenta", PiiMasker.lastFour(o.account()));
    }

    private static BigDecimal sum(List<Line> lines, java.util.function.Predicate<Line> filter) {
        return lines.stream().filter(filter).map(l -> l.obligation().balance()).reduce(ZERO, BigDecimal::add);
    }

    /** Pares nombre-valor en orden. Admite nulos, a diferencia de Map.of. */
    private static Map<String, Object> fields(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }
}

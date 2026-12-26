package pe.coopac.pasarela.risk;

import static java.math.BigDecimal.ZERO;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import pe.coopac.pasarela.risk.CorePort.Member;
import pe.coopac.pasarela.risk.Obligation.Holder;
import pe.coopac.pasarela.risk.Obligation.Kind;
import pe.coopac.pasarela.risk.RiskParameters.Parameter;

/**
 * Cálculos de la Res. SBS 02292-2026. Funciones puras: sin IA, sin base de datos y sin estado.
 * Los límites son de la cooperativa, porque la norma no fija valores.
 */
public final class RiskCalculator {

    public enum State { DENTRO_DEL_LIMITE, ALERTA, SOBREENDEUDADO }

    public record Line(Obligation obligation, boolean internal, BigDecimal installment, boolean estimated) {}

    public record Rule(String code, String description, BigDecimal value, BigDecimal threshold, boolean passes,
                       boolean limit, String legalRef) {}

    public record Assessment(List<Line> lines, BigDecimal installments, BigDecimal netIncome, BigDecimal totalDebt,
                             long entities, boolean includesSpouse) {

        /** Cuotas entre ingreso neto, o nulo si el ingreso no es positivo. */
        public BigDecimal ratio(BigDecimal extraInstallment) {
            return netIncome.signum() <= 0 ? null
                    : installments.add(extraInstallment).divide(netIncome, 4, RoundingMode.HALF_UP);
        }

        /** Compara sin redondear el ratio, para que un exceso mínimo no se pierda. */
        public boolean exceeds(BigDecimal maximum, BigDecimal extraInstallment) {
            BigDecimal total = installments.add(extraInstallment);
            return netIncome.signum() <= 0 ? total.signum() > 0 : total.compareTo(netIncome.multiply(maximum)) > 0;
        }
    }

    private RiskCalculator() {}

    /** `parametersFor` entrega los parámetros de cada tipo de crédito. */
    public static Assessment assess(Member member, List<Obligation> internal, List<Obligation> external,
                                    Function<String, RiskParameters> parametersFor) {
        boolean spouse = member.spouseIncome().signum() > 0;
        List<Line> lines = new ArrayList<>();
        BigDecimal installments = ZERO;
        BigDecimal debt = ZERO;
        for (boolean own : new boolean[] {true, false}) {
            for (Obligation o : own ? internal : external) {
                // La deuda del cónyuge cuenta solo si también cuentan sus ingresos (art. 6.1, numeral 1).
                if (o.holder() == Holder.CONYUGE && !spouse) {
                    continue;
                }
                RiskParameters p = parametersFor.apply(o.creditType());
                BigDecimal exposure = o.kind() == Kind.POTENCIAL ? o.balance().multiply(p.value("FACTOR_CONVERSION")) : o.balance();
                boolean estimated = o.installment() == null;
                BigDecimal installment = estimated
                        ? installment(exposure, p.value("TEA_MERCADO"), p.value("PLAZO_MERCADO_MESES").intValueExact())
                        : o.installment();
                lines.add(new Line(o, own, installment, estimated));
                installments = installments.add(installment);
                debt = debt.add(exposure);
            }
        }
        // Las cuotas NO se restan aquí: ya están en el numerador (art. 6.1, numeral 2).
        BigDecimal net = member.income().add(member.spouseIncome()).subtract(member.legalDeductions())
                .subtract(member.familyExpenses()).subtract(member.businessCosts());
        long entities = lines.stream().map(Line::obligation).filter(o -> o.holder() == Holder.SOCIO)
                .map(Obligation::entity).distinct().count();
        return new Assessment(List.copyOf(lines), money(installments), money(net), money(debt), entities, spouse);
    }

    public static List<Rule> rules(Assessment a, RiskParameters p) {
        Parameter maximum = p.get("RATIO_MAXIMO");
        Parameter alert = p.get("FRACCION_ALERTA");
        Parameter entities = p.get("MAX_ENTIDADES");
        BigDecimal alertAt = maximum.value().multiply(alert.value()).setScale(4, RoundingMode.HALF_UP);
        BigDecimal ratio = a.ratio(ZERO);
        // Se alerta al llegar al umbral; se excede el máximo solo al pasarlo.
        boolean nearLimit = a.netIncome().signum() <= 0
                || a.installments().compareTo(a.netIncome().multiply(maximum.value()).multiply(alert.value())) >= 0;
        return List.of(
                new Rule("RATIO_MAXIMO", "Las cuotas no superan el máximo del ingreso neto disponible", ratio,
                        maximum.value(), !a.exceeds(maximum.value(), ZERO), true, maximum.legalRef()),
                new Rule("RATIO_ALERTA", "El ratio está por debajo del umbral de alerta", ratio, alertAt, !nearLimit, false, alert.legalRef()),
                new Rule("MAX_ENTIDADES", "El número de entidades con deuda está dentro del umbral", BigDecimal.valueOf(a.entities()),
                        entities.value(), BigDecimal.valueOf(a.entities()).compareTo(entities.value()) <= 0, false, entities.legalRef()));
    }

    public static State state(List<Rule> rules) {
        if (rules.stream().anyMatch(r -> r.limit() && !r.passes())) {
            return State.SOBREENDEUDADO;
        }
        return rules.stream().allMatch(Rule::passes) ? State.DENTRO_DEL_LIMITE : State.ALERTA;
    }

    /** Cuota mensual fija. `annualRate` es la tasa efectiva anual: 0.45 equivale a 45 %. Redondea al céntimo. */
    static BigDecimal installment(BigDecimal balance, BigDecimal annualRate, int months) {
        if (balance.signum() < 0 || annualRate.signum() < 0 || months <= 0) {
            throw new IllegalArgumentException("Saldo y tasa no pueden ser negativos y el plazo debe ser positivo");
        }
        if (annualRate.signum() == 0) {
            return balance.divide(BigDecimal.valueOf(months), 2, RoundingMode.HALF_UP);
        }
        double monthly = Math.pow(1 + annualRate.doubleValue(), 1 / 12.0) - 1;
        return money(balance.multiply(BigDecimal.valueOf(monthly / (1 - Math.pow(1 + monthly, -months)))));
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}

package pe.coopac.pasarela.risk;

import static java.math.BigDecimal.ZERO;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pe.coopac.pasarela.risk.CorePort.Member;
import pe.coopac.pasarela.risk.Obligation.Holder;
import pe.coopac.pasarela.risk.Obligation.Kind;
import pe.coopac.pasarela.risk.RiskCalculator.State;
import pe.coopac.pasarela.risk.RiskParameters.Parameter;

class RiskCalculatorTest {

    private static final RiskParameters PARAMETERS = new RiskParameters(Map.of(
            "RATIO_MAXIMO", p("0.45"), "FRACCION_ALERTA", p("0.85"), "MAX_ENTIDADES", p("4"), "FACTOR_CONVERSION", p("0.20"),
            "TEA_MERCADO", p("0.45"), "PLAZO_MERCADO_MESES", p("24")));

    private static Parameter p(String value) {
        return new Parameter("X", n(value), "art. X");
    }

    private static BigDecimal n(String value) {
        return new BigDecimal(value);
    }

    /** Neto disponible: 4000 - 500 - 1000 = 2500, más lo que aporte el cónyuge. */
    private static Member member(String spouseIncome) {
        return new Member("S-0001", "X Y", "99000001", "Centro", "CONSUMO", n("4000"), n(spouseIncome), n("500"), n("1000"), ZERO);
    }

    private static Obligation debt(String entity, Holder holder, Kind kind, String balance, String installment) {
        return new Obligation(entity, holder, kind, "CONSUMO", n(balance), installment == null ? null : n(installment), null);
    }

    private static RiskCalculator.Assessment assess(Member member, Obligation... debts) {
        return RiskCalculator.assess(member, List.of(), List.of(debts), type -> PARAMETERS);
    }

    @Test
    void cuotaFrancesaContraCalculoManual() {
        // 12 % anual en 12 meses: i = 1.12^(1/12) - 1; cuota = 1000 i / (1 - 1/1.12) = 88.56
        assertThat(RiskCalculator.installment(n("1000"), n("0.12"), 12)).isEqualByComparingTo("88.56");
        assertThat(RiskCalculator.installment(n("1200"), ZERO, 12)).isEqualByComparingTo("100");
    }

    @Test
    void lasCuotasNoSeRestanDelIngreso() {
        var a = assess(member("0"), debt("A", Holder.SOCIO, Kind.DIRECTA, "5000", "500"));
        assertThat(a.netIncome()).isEqualByComparingTo("2500");
        assertThat(a.ratio(ZERO)).isEqualByComparingTo("0.2");
    }

    @ParameterizedTest
    @CsvSource({"956.24,DENTRO_DEL_LIMITE", "956.25,ALERTA", "1125.00,ALERTA", "1125.01,SOBREENDEUDADO"})
    void bordesDelLimite(String installment, State expected) {
        var a = assess(member("0"), debt("A", Holder.SOCIO, Kind.DIRECTA, "5000", installment));
        assertThat(RiskCalculator.state(RiskCalculator.rules(a, PARAMETERS))).isEqualTo(expected);
    }

    @Test
    void laDeudaPotencialSeConvierteAl20PorCiento() {
        var a = assess(member("0"), debt("A", Holder.SOCIO, Kind.POTENCIAL, "10000", null));
        assertThat(a.totalDebt()).isEqualByComparingTo("2000");
        assertThat(a.installments()).isEqualByComparingTo(RiskCalculator.installment(n("2000"), n("0.45"), 24));
    }

    @Test
    void laDeudaDelConyugeCuentaSoloConSusIngresos() {
        var own = debt("A", Holder.SOCIO, Kind.DIRECTA, "3000", "300");
        var spouse = debt("B", Holder.CONYUGE, Kind.DIRECTA, "4000", "400");
        assertThat(assess(member("0"), own, spouse).installments()).isEqualByComparingTo("300");
        assertThat(assess(member("1000"), own, spouse).installments()).isEqualByComparingTo("700");
    }

    @Test
    void sinIngresoNetoNoDivideYMarcaSobreendeudamiento() {
        var broke = new Member("S-0001", "X", "99000001", "Centro", "CONSUMO", n("1000"), ZERO, ZERO, n("1000"), ZERO);
        var a = assess(broke, debt("A", Holder.SOCIO, Kind.DIRECTA, "100", "10"));
        assertThat(a.ratio(ZERO)).isNull();
        assertThat(RiskCalculator.state(RiskCalculator.rules(a, PARAMETERS))).isEqualTo(State.SOBREENDEUDADO);
    }

    @Test
    void muchasEntidadesSoloAlertan() {
        var debts = List.of("A", "B", "C", "D", "E").stream().map(e -> debt(e, Holder.SOCIO, Kind.DIRECTA, "100", "10")).toArray(Obligation[]::new);
        assertThat(RiskCalculator.state(RiskCalculator.rules(assess(member("0"), debts), PARAMETERS))).isEqualTo(State.ALERTA);
    }
}

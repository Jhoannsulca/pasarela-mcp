package pe.coopac.pasarela.risk;

import java.math.BigDecimal;

/** `installment` es nulo cuando la fuente no informa la cuota. */
public record Obligation(String entity, Holder holder, Kind kind, String creditType, BigDecimal balance,
                         BigDecimal installment, String account) {

    public enum Holder { SOCIO, CONYUGE }

    /** POTENCIAL: avales, fianzas y otras contingencias. */
    public enum Kind { DIRECTA, POTENCIAL }
}

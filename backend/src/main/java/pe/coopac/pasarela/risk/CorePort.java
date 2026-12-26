package pe.coopac.pasarela.risk;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Lectura del core. En producción, vistas de solo lectura sobre una réplica. */
public interface CorePort {

    Optional<Member> findMember(String code);

    /** Deudas con la propia cooperativa. */
    List<Obligation> internalObligations(String memberCode);

    /** `spouseIncome` es cero si la evaluación no considera los ingresos del cónyuge. */
    record Member(String code, String fullName, String dni, String agency, String creditType, BigDecimal income,
                  BigDecimal spouseIncome, BigDecimal legalDeductions, BigDecimal familyExpenses, BigDecimal businessCosts) {}
}

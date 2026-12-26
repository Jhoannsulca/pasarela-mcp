package pe.coopac.pasarela.risk;

import java.util.List;

/** Deudas con otras entidades, según la central de riesgos contratada. */
public interface CreditBureauPort {
    List<Obligation> externalObligations(String memberCode, String dni);
}

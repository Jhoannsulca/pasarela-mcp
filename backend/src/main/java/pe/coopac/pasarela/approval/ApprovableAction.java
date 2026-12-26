package pe.coopac.pasarela.approval;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;

/** Escritura que solo se ejecuta después de que otra persona la aprueba. */
public interface ApprovableAction {

    String tool();

    /** Debe ser idempotente por `requestId`: un reintento no puede duplicar el efecto. Devuelve una referencia. */
    String execute(UUID requestId, String requestedBy, JsonNode arguments);
}

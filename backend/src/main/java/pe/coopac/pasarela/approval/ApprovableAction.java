package pe.coopac.pasarela.approval;

import java.util.UUID;
import tools.jackson.databind.JsonNode;

/** Escritura que solo se ejecuta después de que otra persona la aprueba. */
public interface ApprovableAction {

    String tool();

    /** Debe ser idempotente por `requestId`: un reintento no puede duplicar el efecto. Devuelve una referencia. */
    String execute(UUID requestId, String requestedBy, JsonNode arguments);
}

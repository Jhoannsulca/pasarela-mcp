package pe.coopac.pasarela.gateway;

import com.fasterxml.jackson.databind.JsonNode;

/** Contrato de una herramienta, leído de resources/tools. No se puede cambiar desde el panel. */
public record ToolManifest(String name, String title, Domain domain, Access access, boolean requiresApproval,
                           String description, JsonNode inputSchema, JsonNode outputSchema) {

    public enum Domain { RIESGO, SERVICIOS, TI }

    public enum Access { LECTURA, ESCRITURA }

    public ToolManifest {
        if (access == Access.ESCRITURA && !requiresApproval) {
            throw new IllegalArgumentException(name + ": toda escritura exige aprobación");
        }
    }
}

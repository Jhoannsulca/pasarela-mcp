package pe.coopac.pasarela.gateway;

/** Rechazo previsto. `publicMessage` llega al cliente; `auditReason` solo a la auditoría. */
public class GatewayException extends RuntimeException {

    public enum Code {
        NO_AUTORIZADO("No tienes acceso a esa herramienta"),
        FUERA_DE_HORARIO("Tu permiso no cubre este horario"),
        LIMITE_SUPERADO("Alcanzaste el límite de uso. Intenta más tarde"),
        ENTRADA_INVALIDA("Los argumentos no cumplen el contrato"),
        NO_ENCONTRADO("No se encontró un registro con ese código"),
        SERVICIO_NO_DISPONIBLE("El sistema consultado no responde. Intenta en unos minutos"),
        ERROR_INTERNO("No se pudo completar la consulta. Avisa a TI con el código de traza");

        final String message;

        Code(String message) {
            this.message = message;
        }
    }

    private final Code code;
    private final String publicMessage;
    private final String auditReason;

    public GatewayException(Code code, String auditReason) {
        this(code, code.message, auditReason);
    }

    public GatewayException(Code code, String publicMessage, String auditReason) {
        super(code + ": " + auditReason);
        this.code = code;
        this.publicMessage = publicMessage;
        this.auditReason = auditReason;
    }

    public Code code() {
        return code;
    }

    public String publicMessage() {
        return publicMessage;
    }

    public String auditReason() {
        return auditReason;
    }
}

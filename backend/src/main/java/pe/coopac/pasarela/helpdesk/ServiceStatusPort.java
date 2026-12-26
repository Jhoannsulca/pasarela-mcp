package pe.coopac.pasarela.helpdesk;

import java.time.OffsetDateTime;
import java.util.List;

/** Estado de los servicios internos, según el sistema de monitoreo. */
public interface ServiceStatusPort {

    List<ServiceStatus> current();

    record ServiceStatus(String name, String status, String detail, OffsetDateTime since) {}
}

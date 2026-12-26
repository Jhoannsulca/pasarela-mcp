package pe.coopac.pasarela.helpdesk;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Tickets de la mesa de servicios. No depende de un producto: lo puede implementar el módulo de la intranet
 * o un producto de mesa de servicios.
 */
public interface ItsmPort {

    /** `status` nulo significa todos. */
    List<Ticket> list(String area, String status);

    Optional<Ticket> find(String code);

    /** Idempotente por `requestId`. Devuelve el código del ticket. */
    String create(UUID requestId, NewTicket ticket);

    record Ticket(String code, String area, String status, String priority, String category, String requester,
                  OffsetDateTime createdAt, String subject, String description) {}

    record NewTicket(String area, String requester, String subject, String description, String category, String priority) {}
}

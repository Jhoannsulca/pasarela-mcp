package pe.coopac.pasarela.helpdesk;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import pe.coopac.pasarela.config.PasarelaProperties;

/**
 * Cliente REST de la intranet. En la demostración apunta a `mock-intranet`; para conectar el módulo real
 * se cambia la URL y, si su contrato es distinto, los registros de esta clase.
 */
@Component
class IntranetClient implements ItsmPort, ServiceStatusPort {

    private final RestClient http;

    IntranetClient(RestClient.Builder builder, PasarelaProperties properties) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.http = builder.requestFactory(factory).baseUrl(properties.intranet().baseUrl())
                .defaultHeader("Authorization", "Bearer " + properties.intranet().serviceToken()).build();
    }

    @Override
    public List<Ticket> list(String area, String status) {
        return Arrays.asList(http.get().uri(u -> u.path("/api/tickets").queryParam("area", area)
                        .queryParamIfPresent("status", Optional.ofNullable(status)).build())
                .retrieve().body(Ticket[].class));
    }

    @Override
    public Optional<Ticket> find(String code) {
        try {
            return Optional.ofNullable(http.get().uri("/api/tickets/{code}", code).retrieve().body(Ticket.class));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }

    @Override
    public String create(UUID requestId, NewTicket ticket) {
        return http.post().uri("/api/tickets").header("Idempotency-Key", requestId.toString()).body(ticket)
                .retrieve().body(Ticket.class).code();
    }

    @Override
    public List<ServiceStatus> current() {
        return Arrays.asList(http.get().uri("/api/services").retrieve().body(ServiceStatus[].class));
    }
}

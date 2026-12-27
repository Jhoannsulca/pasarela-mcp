package pe.coopac.asistente;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.spec.McpSchema;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

/** Cliente MCP. Abre una conexión por pregunta, con el token de la persona que escribe. */
@Component
class GatewayClient {

    private final String url;
    private final ObjectMapper json;

    GatewayClient(@Value("${pasarela.url}") String url, ObjectMapper json) {
        this.url = url;
        this.json = json;
    }

    Session open(String authorization) {
        var transport = HttpClientStreamableHttpTransport.builder(url).endpoint("/mcp").jsonMapper(new JacksonMcpJsonMapper(json))
                .openConnectionOnStartup(false).connectTimeout(Duration.ofSeconds(3))
                .requestBuilder(HttpRequest.newBuilder().header(HttpHeaders.AUTHORIZATION, authorization)).build();
        var client = McpClient.sync(transport).clientInfo(new McpSchema.Implementation("asistente", "0.1.0"))
                .requestTimeout(Duration.ofSeconds(15)).initializationTimeout(Duration.ofSeconds(10)).build();
        try {
            client.initialize();
        } catch (RuntimeException e) {
            client.close();
            throw e;
        }
        return new Session(client, json);
    }

    record Session(McpSyncClient client, ObjectMapper json) implements AutoCloseable {

        String instructions() {
            return client.getServerInstructions() == null ? "" : client.getServerInstructions();
        }

        /** Solo las que el rol de la persona permite: la pasarela filtra la lista. */
        List<Model.Tool> tools() {
            return client.listTools().tools().stream()
                    .map(t -> new Model.Tool(t.name(), t.title(), t.description(), t.inputSchema())).toList();
        }

        Model.Observation call(Model.UseTool use) {
            var result = client.callTool(McpSchema.CallToolRequest.builder(use.name()).arguments(use.arguments()).build());
            if (Boolean.TRUE.equals(result.isError())) {
                String error = result.content().stream().filter(McpSchema.TextContent.class::isInstance)
                        .map(c -> ((McpSchema.TextContent) c).text()).collect(Collectors.joining(" "));
                return new Model.Observation(use.name(), use.arguments(), null, error);
            }
            return new Model.Observation(use.name(), use.arguments(), json.valueToTree(result.structuredContent()), null);
        }

        @Override
        public void close() {
            client.close();
        }
    }
}

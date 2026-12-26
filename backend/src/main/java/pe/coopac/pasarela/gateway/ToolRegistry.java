package pe.coopac.pasarela.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.annotation.DependsOn;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import pe.coopac.pasarela.approval.ApprovableAction;

/** Lista cerrada de herramientas. Si contrato, código y base no coinciden, la aplicación no arranca. */
@Component
@DependsOn("flywayInitializer")
public class ToolRegistry {

    private final Map<String, ToolManifest> manifests = new TreeMap<>();
    private final Map<String, ToolHandler> handlers;

    ToolRegistry(ObjectMapper json, List<ToolHandler> handlers, List<ApprovableAction> actions, JdbcClient db) throws IOException {
        for (var file : new PathMatchingResourcePatternResolver().getResources("classpath:tools/*.json")) {
            try (var in = file.getInputStream()) {
                ToolManifest manifest = json.readValue(in, ToolManifest.class);
                manifests.put(manifest.name(), manifest);
            }
        }
        this.handlers = handlers.stream().collect(Collectors.toMap(ToolHandler::name, Function.identity()));

        Set<String> implemented = new HashSet<>(this.handlers.keySet());
        for (ApprovableAction action : actions) {
            if (!implemented.add(action.tool())) {
                throw new IllegalStateException(action.tool() + " tiene dos implementaciones");
            }
        }
        Set<String> approvable = manifests.values().stream().filter(ToolManifest::requiresApproval).map(ToolManifest::name).collect(Collectors.toSet());
        Set<String> actionNames = actions.stream().map(ApprovableAction::tool).collect(Collectors.toSet());
        Set<String> stored = db.sql("SELECT name FROM gw.tool").query(String.class).set();
        if (!manifests.keySet().equals(implemented) || !approvable.equals(actionNames) || !manifests.keySet().equals(stored)) {
            throw new IllegalStateException("Las herramientas no coinciden. Contratos: %s. Código: %s. Base: %s"
                    .formatted(manifests.keySet(), implemented, stored));
        }
    }

    public Optional<ToolManifest> find(String name) {
        return Optional.ofNullable(manifests.get(name));
    }

    public Collection<ToolManifest> all() {
        return manifests.values();
    }

    ToolHandler handler(String name) {
        return handlers.get(name);
    }
}

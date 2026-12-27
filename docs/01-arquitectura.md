# Arquitectura

La pasarela se ubica entre un asistente de IA y los sistemas de una COOPAC. El modelo elige qué herramienta usar y explica el resultado. La pasarela decide si la persona puede usarla, hace los cálculos, oculta datos personales y deja constancia.

Todos los datos y sistemas de este repositorio son simulados.

## Vista general

```mermaid
flowchart LR
  H[Chat web] -- "REST + JWT" --> A
  A[Asistente<br/>modelo y cliente MCP] -- "MCP + JWT" --> G
  P[Panel Angular] -- "REST + JWT" --> G
  I[Emisor de JWT<br/>intranet o Keycloak] -. firma los JWT .-> G
  subgraph G [Pasarela · Spring Boot]
    direction TB
    R[Registro de herramientas] --> C[Cadena de control] --> D[Dominio<br/>riesgo, servicios y TI]
    D --> T[Puertos]
  end
  T --> K[(Core<br/>vistas de lectura)]
  T --> B[(Central de riesgos)]
  T --> S[Mesa de servicios,<br/>estado y runbooks]
  C --> Q[(PostgreSQL<br/>políticas y auditoría)]
```

## Recorrido de una llamada

Cada `tools/call` pasa por estos pasos, en este orden. Si uno falla, la llamada termina ahí.

| # | Paso | Si falla |
|---|---|---|
| 1 | **Identidad.** El JWT se valida por firma, emisor, audiencia y vencimiento | HTTP 401 |
| 2 | **Registro.** La herramienta existe en el código y está encendida en la base | `NO_AUTORIZADO` |
| 3 | **RBAC.** Hay un permiso activo para alguno de los roles | `NO_AUTORIZADO` |
| 4 | **ABAC, horario.** La hora de Lima está dentro del rango del permiso | `FUERA_DE_HORARIO` |
| 5 | **Límite de uso** por persona y herramienta, por minuto y por hora. Otro límite general, previo a todo, cuenta también los rechazos | `LIMITE_SUPERADO` |
| 6 | **Esquema de entrada.** JSON Schema estricto, sin campos adicionales | `ENTRADA_INVALIDA` |
| 7 | **Auditoría previa.** Se inserta `AUTORIZADA`. Si no se puede escribir, no se ejecuta | `ERROR_INTERNO` |
| 8 | **Aprobación.** Una escritura se guarda como solicitud y no se ejecuta | Devuelve la solicitud |
| 9 | **Ejecución**, con ABAC de agencia sobre el dato leído | `NO_ENCONTRADO` o `SERVICIO_NO_DISPONIBLE` |
| 10 | **Redacción de PII** en todos los textos de la salida | |
| 11 | **Esquema de salida.** Lo que no cumple el contrato no sale | `ERROR_INTERNO` |
| 12 | **Auditoría final.** `COMPLETADA`, `DENEGADA` si el dato es ajeno o no existe, o `ERROR`, con duración | `ERROR_INTERNO` |

Una herramienta inexistente, apagada o sin permiso recibe el mismo mensaje. Un socio de otra agencia recibe el mismo mensaje que uno inexistente. Así la respuesta no revela qué existe; el motivo real queda en la auditoría.

## Decisiones

**El contrato vive en el código; el estado, en la base.** Los archivos de `backend/src/main/resources/tools` definen nombre, esquemas y si la herramienta escribe o exige aprobación. La base solo guarda si está encendida, sus límites y sus permisos. Un administrador puede apagar una herramienta, pero no quitarle la aprobación. Apagarla detiene también las solicitudes pendientes o por reintentar. Si el código y la base no coinciden, la pasarela no arranca.

**No hay SQL libre.** Ninguna herramienta acepta consultas, nombres de tabla ni filtros abiertos. Los adaptadores usan sentencias fijas con parámetros y una cuenta que solo lee vistas.

**El modelo no calcula ni decide.** Los importes usan `BigDecimal` y se redondean al céntimo. Solo la tasa mensual de una cuota estimada pasa por `double`. `riesgo_evaluar_reglas` siempre responde `PENDIENTE_DEL_ANALISTA`, y el esquema de salida impide otro valor.

**La aprobación ocurre fuera de MCP.** No existe una herramienta para aprobar. Otra persona, con otro rol, decide en el panel. Si el sistema de tickets falla, la solicitud queda `FALLIDA` y la supervisión puede reintentarla sin duplicar el ticket. La base también impide que solicitante y aprobador coincidan.

**Los textos de terceros se marcan.** El contenido de un ticket llega en campos con sufijo `no_confiable`. Es una ayuda para el modelo, no el control principal: aunque obedezca una instrucción maliciosa, siguen vigentes los permisos y la aprobación.

**Límites de uso en PostgreSQL.** Se comparten entre instancias sin agregar Redis. Son ventanas fijas, así que admiten una ráfaga corta en el cambio de ventana. Es suficiente para este volumen.

**Dos generaciones de MCP en `/mcp`.** Se atiende la especificación 2026-07-28 y las anteriores en modo sin sesión, porque no todos los clientes han migrado. Ambas usan la misma cadena de control.

## Puertos y adaptadores

| Puerto | Simulación | En producción |
|---|---|---|
| `CorePort` | Vistas `mock_core` | Vistas de solo lectura en una réplica del core |
| `CreditBureauPort` | Vista `mock_bureau` | API de la central de riesgos contratada |
| `ItsmPort` | API REST de `mock-intranet` | El módulo de tickets de la intranet o el producto de mesa de servicios que se elija |
| `KnowledgePort` | Búsqueda de texto de PostgreSQL | Wiki o gestor documental |
| `ServiceStatusPort` | API REST de `mock-intranet` | Zabbix, Prometheus u otro monitoreo |

Para reemplazar uno se escribe otra clase que implemente la interfaz. El dominio, las políticas y los contratos no cambian.

## Integración con una intranet de microservicios

La pasarela es un microservicio más. No comparte base de datos ni código con la intranet, así que puede usar Java 21 aunque el resto siga en Java 17.

| Punto | Cómo se integra |
|---|---|
| Inicio de sesión | La intranet emite un token RS256 exclusivo para la pasarela. Pasar a Keycloak es cambiar configuración. Ver [despliegue](05-despliegue-on-premise.md) |
| Roles | `role-map` traduce los roles de la intranet a los de la pasarela |
| Mesa de servicios | `IntranetClient` consume una API REST con una cuenta de servicio. El campo `area` permite atender a toda la cooperativa; la v1 solo habilita `TI` |
| Panel | Las rutas de `panel/src/app/pasarela` se montan con `loadChildren` en una intranet Angular 17. La intranet entrega la sesión con `PASARELA_IDENTITY` |
| Archivos públicos | Podrían alimentar `KnowledgePort` más adelante |

Un asistente de respuestas predefinidas no puede ser cliente MCP, porque no elige herramientas. Hace falta un cliente con un modelo de lenguaje, como Claude Code en la demostración.

Los demás módulos de una intranet, como mensajería o archivos privados, quedan fuera: agregan datos sensibles sin aportar a los dos casos de uso.

## Chat de ejemplo

El servicio `asistente` une la pantalla del chat, el modelo y la pasarela. Muestra cómo sería la integración en una intranet:

1. Recibe la pregunta con el token de la persona y lo reenvía a la pasarela. No tiene cuenta ni permisos propios.
2. Pide la lista de herramientas, que ya llega filtrada por rol, y se la da al modelo.
3. El modelo elige una herramienta. El servicio la llama y le devuelve el resultado.
4. El modelo redacta la respuesta. El ciclo se corta después de cuatro llamadas.

El modelo está detrás de la interfaz `Model`. `SimulatedModel` usa palabras clave y plantillas, sin costo ni conexión. `OllamaModel` usa una IA que corre en la propia computadora; la persona elige cuál responde.

Ollama recibe la conversación, las herramientas del rol y los resultados ya enmascarados. No recibe el token ni alcanza la pasarela. Si falla después de una consulta, el chat muestra igual lo que se consultó, para que nadie repita una solicitud.

Para usar una IA en la nube se escribe otra implementación. Con datos reales, antes hay que resolver el [secreto bancario](03-controles-sbs.md).

El servicio no guarda conversaciones: viven en la memoria del navegador.

## Fuera del alcance de este esqueleto

- Alta disponibilidad y copias de respaldo automatizadas.
- Integración con sistemas reales.
- Detección de nombres propios dentro de textos libres.
- Pruebas de carga y de penetración.

## Versiones

Se usa Spring Boot 3.5.16, según el requisito. Es la última versión de la rama 3.5, que [terminó su soporte abierto en junio de 2026](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/). Antes de producción conviene migrar a la rama 4 o contratar soporte extendido.

Tomcat, Jackson y el controlador de PostgreSQL usan versiones más nuevas que las de Spring Boot 3.5.16, para recibir correcciones de seguridad. Las fallas que no tienen parche en la rama 3.5 están en la [lista de aceptadas](../calidad/seguridad/trivy/aceptadas.yaml), con el motivo.

El panel usa Angular 17 para poder montarse en la intranet. Esa versión [ya no recibe soporte](https://angular.dev/reference/releases) y `npm audit` reporta vulnerabilidades altas que solo se corrigen en versiones mayores. Conviene actualizar el panel y la intranet juntos antes de producción.

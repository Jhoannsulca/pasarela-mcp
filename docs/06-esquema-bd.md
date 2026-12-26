# Esquema de políticas y auditoría

Definición: [`V1__politicas.sql`](../backend/src/main/resources/db/migration/V1__politicas.sql), [`V2__auditoria.sql`](../backend/src/main/resources/db/migration/V2__auditoria.sql) y [`V3__politicas_iniciales.sql`](../backend/src/main/resources/db/migration/V3__politicas_iniciales.sql).

```mermaid
erDiagram
  TOOL ||--o{ TOOL_GRANT : "se permite con"
  ROLE ||--o{ TOOL_GRANT : recibe
  TOOL ||--o{ APPROVAL_REQUEST : origina
  EVENT ||--o{ CHECKPOINT : "se ancla en"
  TOOL { text name PK
    boolean enabled
    int max_per_minute
    int max_per_hour }
  TOOL_GRANT { text tool PK
    text role PK
    text agency_scope "OWN o ALL"
    time allowed_from
    time allowed_to }
  RISK_PARAMETER { text code PK
    text credit_type PK
    numeric value
    text legal_ref }
  APPROVAL_REQUEST { uuid id PK
    jsonb arguments
    text requested_by
    text decided_by
    text status
    timestamptz expires_at }
  EVENT { bigint id PK
    uuid trace_id
    text actor
    text event_type
    jsonb details
    bytea prev_hash
    bytea hash }
  CHECKPOINT { bigint event_id
    bytea head_hash }
```

## Cuentas

| Cuenta | Puede | No puede |
|---|---|---|
| `gateway_owner` | Aplicar migraciones | La pasarela no la usa para atender llamadas |
| `gateway_app` | Leer políticas, cambiar columnas concretas, insertar y leer auditoría | Modificar o borrar auditoría; crear roles o permisos |
| `core_reader` | Leer las vistas del core y de la central | Escribir; ver tablas, políticas o auditoría |

## Cómo se protege la auditoría

1. `gateway_app` no tiene permiso para modificar, borrar ni vaciar.
2. Un disparador rechaza esos cambios incluso para el dueño de la tabla.
3. Otro disparador asigna número, hora y hash. La aplicación no puede elegirlos.
4. Cada hash cubre el contenido y el hash anterior. `audit.verify_chain()` señala el primer registro alterado.
5. Los puntos de control permiten detectar que se cortó el final.

La verificación recorre toda la tabla y la cuenta de la pasarela corta las consultas a los 10 segundos. Con millones de eventos, conviene verificar por tramos o archivar.

**Límite:** un superusuario puede desactivar los disparadores y rehacer la cadena completa, incluidos los puntos de control internos. PostgreSQL no puede evitarlo por sí solo. Solo una copia externa de los puntos de control lo pone en evidencia.

## Comprobado en PostgreSQL 17

- Con `gateway_app`, `UPDATE`, `DELETE` y `TRUNCATE` sobre la auditoría terminan en `permission denied`.
- Si el superusuario cambia el evento 2, la verificación señala el 2.
- Si el superusuario borra el último evento, la verificación lo detecta por el punto de control.

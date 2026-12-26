-- Registro de herramientas, políticas (RBAC + ABAC), límites, reglas de riesgo y aprobaciones.
CREATE SCHEMA gw;

CREATE TABLE gw.tool (
  name              text PRIMARY KEY CHECK (name ~ '^[a-z][a-z0-9_]{2,63}$'),
  enabled           boolean NOT NULL DEFAULT false,      -- una herramienta nueva nace apagada
  max_per_minute    int NOT NULL DEFAULT 20 CHECK (max_per_minute BETWEEN 1 AND 1000),
  max_per_hour      int NOT NULL DEFAULT 200 CHECK (max_per_hour BETWEEN 1 AND 20000),
  updated_by        text NOT NULL DEFAULT 'flyway',
  updated_at        timestamptz NOT NULL DEFAULT now()
);
COMMENT ON TABLE gw.tool IS 'Estado operativo. El contrato (esquemas, escritura, aprobación) vive en el código y no se edita aquí.';

CREATE TABLE gw.role (
  code        text PRIMARY KEY,
  description text NOT NULL
);

-- Sin fila no hay acceso.
CREATE TABLE gw.tool_grant (
  tool          text NOT NULL REFERENCES gw.tool(name),
  role          text NOT NULL REFERENCES gw.role(code),
  agency_scope  text NOT NULL DEFAULT 'OWN' CHECK (agency_scope IN ('OWN', 'ALL')),
  allowed_from  time NOT NULL DEFAULT '00:00',
  allowed_to    time NOT NULL DEFAULT '24:00',
  enabled       boolean NOT NULL DEFAULT true,
  updated_by    text NOT NULL DEFAULT 'flyway',
  updated_at    timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (tool, role),
  CHECK (allowed_from < allowed_to)
);

CREATE TABLE gw.risk_parameter (
  code         text NOT NULL,
  credit_type  text NOT NULL DEFAULT 'TODOS',
  value        numeric(12,4) NOT NULL CHECK (value >= 0),
  legal_ref    text NOT NULL,
  updated_by   text NOT NULL DEFAULT 'flyway',
  updated_at   timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (code, credit_type)
);

CREATE TABLE gw.rate_counter (
  subject       text NOT NULL,
  tool          text NOT NULL,
  period        text NOT NULL CHECK (period IN ('MINUTE', 'HOUR')),
  window_start  timestamptz NOT NULL,
  hits          int NOT NULL,
  PRIMARY KEY (subject, tool, period, window_start)
);

CREATE TABLE gw.approval_request (
  id            uuid PRIMARY KEY,
  tool          text NOT NULL REFERENCES gw.tool(name),
  arguments     jsonb NOT NULL,                 -- ya redactados
  requested_by  text NOT NULL,
  requested_at  timestamptz NOT NULL DEFAULT now(),
  expires_at    timestamptz NOT NULL,
  status        text NOT NULL DEFAULT 'PENDIENTE'
                CHECK (status IN ('PENDIENTE', 'APROBADA', 'RECHAZADA', 'EJECUTADA', 'FALLIDA')),
  decided_by    text,
  decided_at    timestamptz,
  comment       text,
  result_ref    text,
  CHECK (decided_by IS NULL OR decided_by <> requested_by),        -- cuatro ojos, también en la base
  CHECK ((status = 'PENDIENTE') = (decided_by IS NULL))
);
CREATE INDEX approval_pending_idx ON gw.approval_request (requested_at) WHERE status = 'PENDIENTE';

GRANT USAGE ON SCHEMA gw TO gateway_app;
GRANT SELECT ON ALL TABLES IN SCHEMA gw TO gateway_app;
GRANT UPDATE (enabled, max_per_minute, max_per_hour, updated_by, updated_at) ON gw.tool TO gateway_app;
GRANT UPDATE (agency_scope, allowed_from, allowed_to, enabled, updated_by, updated_at) ON gw.tool_grant TO gateway_app;
GRANT UPDATE (value, updated_by, updated_at) ON gw.risk_parameter TO gateway_app;
GRANT INSERT, UPDATE, DELETE ON gw.rate_counter TO gateway_app;
GRANT INSERT ON gw.approval_request TO gateway_app;
GRANT UPDATE (status, decided_by, decided_at, comment, result_ref) ON gw.approval_request TO gateway_app;

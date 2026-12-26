-- Auditoría de solo inserción, encadenada con SHA-256.
-- La cuenta de la pasarela puede insertar y leer. Nadie que no sea dueño o superusuario puede modificar,
-- y un cambio hecho por ellos rompe la cadena.
CREATE SCHEMA audit;

CREATE TABLE audit.event (
  id           bigint PRIMARY KEY,
  occurred_at  timestamptz NOT NULL,
  trace_id     uuid NOT NULL,
  actor        text NOT NULL,
  roles        text NOT NULL,
  event_type   text NOT NULL CHECK (event_type IN (
                 'AUTORIZADA', 'DENEGADA', 'COMPLETADA', 'ERROR',
                 'APROBACION_SOLICITADA', 'APROBACION_DECIDIDA', 'APROBACION_EJECUTADA', 'CONFIGURACION')),
  tool         text,
  reason       text,
  details      jsonb NOT NULL DEFAULT '{}',     -- ya redactados
  duration_ms  int,
  prev_hash    bytea NOT NULL,
  hash         bytea NOT NULL UNIQUE
);
CREATE INDEX event_trace_idx ON audit.event (trace_id);
CREATE INDEX event_actor_idx ON audit.event (actor, id DESC);

-- Copias del último hash. Deben salir también a un sistema externo (SIEM o almacenamiento WORM).
CREATE TABLE audit.checkpoint (
  id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  event_id    bigint NOT NULL REFERENCES audit.event(id),
  head_hash   bytea NOT NULL,
  created_at  timestamptz NOT NULL DEFAULT now()
);

CREATE FUNCTION audit.compute_hash(e audit.event) RETURNS bytea
LANGUAGE sql STABLE SET search_path = pg_catalog AS $$
  SELECT sha256(convert_to(jsonb_build_array(
    e.id, to_char(e.occurred_at AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US'), e.trace_id, e.actor, e.roles,
    e.event_type, e.tool, e.reason, e.details, e.duration_ms, encode(e.prev_hash, 'hex'))::text, 'UTF8'))
$$;

CREATE FUNCTION audit.seal() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = pg_catalog AS $$
DECLARE last audit.event;
BEGIN
  -- Un solo escritor a la vez: así la cadena no se bifurca ni deja huecos.
  PERFORM pg_advisory_xact_lock(7201504);
  SELECT * INTO last FROM audit.event ORDER BY id DESC LIMIT 1;
  NEW.id := coalesce(last.id, 0) + 1;
  NEW.occurred_at := clock_timestamp();
  NEW.prev_hash := coalesce(last.hash, '\x'::bytea);
  NEW.hash := audit.compute_hash(NEW);
  RETURN NEW;
END $$;
CREATE TRIGGER event_seal BEFORE INSERT ON audit.event FOR EACH ROW EXECUTE FUNCTION audit.seal();

CREATE FUNCTION audit.reject_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  RAISE EXCEPTION 'La auditoría es de solo inserción' USING ERRCODE = 'insufficient_privilege';
END $$;
CREATE TRIGGER event_immutable BEFORE UPDATE OR DELETE OR TRUNCATE ON audit.event
  FOR EACH STATEMENT EXECUTE FUNCTION audit.reject_change();
CREATE TRIGGER checkpoint_immutable BEFORE UPDATE OR DELETE OR TRUNCATE ON audit.checkpoint
  FOR EACH STATEMENT EXECUTE FUNCTION audit.reject_change();

CREATE FUNCTION audit.verify_chain()
RETURNS TABLE (intact boolean, total bigint, first_bad_id bigint, head_hash text)
LANGUAGE sql STABLE SET search_path = pg_catalog AS $$
  WITH chain AS (
    SELECT e.id, e.hash, e.hash = audit.compute_hash(e)
           AND e.prev_hash = coalesce(lag(e.hash) OVER w, '\x'::bytea)
           AND e.id = row_number() OVER w AS good
    FROM audit.event e WINDOW w AS (ORDER BY e.id)
  ), bad AS (
    SELECT min(id) AS id FROM chain WHERE NOT good
  ), cut AS (   -- un corte al final solo se ve contra los puntos de control
    SELECT min(c.event_id) AS id FROM audit.checkpoint c
    LEFT JOIN audit.event e ON e.id = c.event_id AND e.hash = c.head_hash WHERE e.id IS NULL
  )
  SELECT least(bad.id, cut.id) IS NULL, (SELECT count(*) FROM chain), least(bad.id, cut.id),
         (SELECT encode(hash, 'hex') FROM chain ORDER BY id DESC LIMIT 1)
  FROM bad, cut
$$;

REVOKE ALL ON ALL FUNCTIONS IN SCHEMA audit FROM PUBLIC;
GRANT USAGE ON SCHEMA audit TO gateway_app;
GRANT SELECT, INSERT ON audit.event, audit.checkpoint TO gateway_app;
GRANT EXECUTE ON FUNCTION audit.compute_hash(audit.event), audit.verify_chain() TO gateway_app;

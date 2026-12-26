INSERT INTO gw.role (code, description) VALUES
  ('ANALISTA_CREDITO', 'Evalúa socios de su agencia'),
  ('JEFE_RIESGOS',     'Evalúa socios de todas las agencias'),
  ('AGENTE_TI',        'Atiende los tickets de TI'),
  ('SUPERVISOR_TI',    'Atiende los tickets de TI y aprueba escrituras'),
  ('AUDITOR',          'Consulta la auditoría en el panel'),
  ('ADMIN_PASARELA',   'Administra herramientas y políticas en el panel');

INSERT INTO gw.tool (name, enabled, max_per_minute, max_per_hour) VALUES
  ('riesgo_resumen_deuda',        true, 10, 60),
  ('riesgo_capacidad_pago',       true, 10, 60),
  ('riesgo_ratio_endeudamiento',  true, 10, 60),
  ('riesgo_evaluar_reglas',       true, 10, 60),
  ('ti_buscar_conocimiento',      true, 30, 300),
  ('servicios_listar_tickets',           true, 20, 200),
  ('servicios_consultar_ticket',         true, 30, 300),
  ('servicios_crear_ticket',             true, 5, 30),
  ('servicios_consultar_solicitud',      true, 30, 300),
  ('ti_estado_servicios',         true, 20, 200);

INSERT INTO gw.tool_grant (tool, role, agency_scope, allowed_from, allowed_to)
SELECT t.name, r.role, r.scope, r.desde::time, r.hasta::time
FROM gw.tool t JOIN (VALUES
  ('riesgo_%', 'ANALISTA_CREDITO', 'OWN', '07:00', '21:00'),
  ('riesgo_%', 'JEFE_RIESGOS',     'ALL', '00:00', '24:00'),
  ('ti_%',        'AGENTE_TI',     'ALL', '00:00', '24:00'),
  ('ti_%',        'SUPERVISOR_TI', 'ALL', '00:00', '24:00'),
  ('servicios_%', 'AGENTE_TI',     'ALL', '00:00', '24:00'),
  ('servicios_%', 'SUPERVISOR_TI', 'ALL', '00:00', '24:00')
) AS r(patron, role, scope, desde, hasta) ON t.name LIKE replace(r.patron, '_', '\_');

-- Valores ILUSTRATIVOS. La Res. SBS 02292-2026 no fija el ratio máximo ni el número de entidades:
-- los propone la Unidad de Riesgos y los aprueba el Consejo de Administración.
INSERT INTO gw.risk_parameter (code, credit_type, value, legal_ref) VALUES
  ('RATIO_MAXIMO',           'CONSUMO',         0.45, 'Res. SBS 02292-2026, art. 6.2'),
  ('RATIO_MAXIMO',           'MICROEMPRESA',    0.55, 'Res. SBS 02292-2026, art. 6.2'),
  ('RATIO_MAXIMO',           'PEQUENA_EMPRESA', 0.60, 'Res. SBS 02292-2026, art. 6.2'),
  ('RATIO_MAXIMO',           'HIPOTECARIO',     0.50, 'Res. SBS 02292-2026, art. 6.2'),
  ('FRACCION_ALERTA',        'TODOS',           0.85, 'Res. SBS 02292-2026, art. 7, literal b'),
  ('MAX_ENTIDADES',          'TODOS',           4,    'Res. SBS 02292-2026, art. 6.1, numeral 3'),
  ('FACTOR_CONVERSION',      'TODOS',           0.20, 'Res. SBS 02292-2026, art. 6.1, numeral 1'),
  ('TEA_MERCADO',            'CONSUMO',         0.45, 'Res. SBS 02292-2026, art. 6.1, numeral 1'),
  ('TEA_MERCADO',            'MICROEMPRESA',    0.40, 'Res. SBS 02292-2026, art. 6.1, numeral 1'),
  ('TEA_MERCADO',            'PEQUENA_EMPRESA', 0.25, 'Res. SBS 02292-2026, art. 6.1, numeral 1'),
  ('TEA_MERCADO',            'HIPOTECARIO',     0.09, 'Res. SBS 02292-2026, art. 6.1, numeral 1'),
  ('PLAZO_MERCADO_MESES',    'CONSUMO',         24,   'Res. SBS 02292-2026, art. 6.1, numeral 1'),
  ('PLAZO_MERCADO_MESES',    'MICROEMPRESA',    18,   'Res. SBS 02292-2026, art. 6.1, numeral 1'),
  ('PLAZO_MERCADO_MESES',    'PEQUENA_EMPRESA', 24,   'Res. SBS 02292-2026, art. 6.1, numeral 1'),
  ('PLAZO_MERCADO_MESES',    'HIPOTECARIO',     180,  'Res. SBS 02292-2026, art. 6.1, numeral 1');

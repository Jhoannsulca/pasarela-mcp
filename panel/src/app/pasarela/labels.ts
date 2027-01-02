/** Nombres para leer. El código original se conserva donde hace falta para auditar. */
export const ROLES: Record<string, { name: string; about: string }> = {
  ANALISTA_CREDITO: { name: 'Analista de crédito', about: 'Evalúa socios de su agencia' },
  JEFE_RIESGOS: { name: 'Jefatura de riesgos', about: 'Evalúa socios de todas las agencias' },
  AGENTE_TI: { name: 'Agente de TI', about: 'Atiende los tickets de TI' },
  SUPERVISOR_TI: { name: 'Supervisión de TI', about: 'Atiende los tickets de TI y aprueba solicitudes' },
  AUDITOR: { name: 'Auditoría', about: 'Consulta el panel, sin cambiar nada' },
  ADMIN_PASARELA: { name: 'Administración', about: 'Administra herramientas y políticas' },
};

export const DOMAINS: Record<string, string> = { RIESGO: 'Riesgo de crédito', SERVICIOS: 'Mesa de servicios', TI: 'Tecnología' };

export const RULES: Record<string, { name: string; about: string; unit: 'percent' | 'months' | 'entities' }> = {
  RATIO_MAXIMO: { name: 'Ratio máximo', about: 'Parte del ingreso neto que pueden tomar las cuotas.', unit: 'percent' },
  FRACCION_ALERTA: { name: 'Nivel de alerta', about: 'Parte del ratio máximo desde la que se avisa.', unit: 'percent' },
  MAX_ENTIDADES: { name: 'Máximo de entidades', about: 'Con cuántas entidades puede tener deuda sin que se avise.', unit: 'entities' },
  FACTOR_CONVERSION: { name: 'Factor de conversión', about: 'Parte de la deuda potencial que se cuenta como deuda.', unit: 'percent' },
  TEA_MERCADO: { name: 'Tasa anual de mercado', about: 'Se usa para estimar una cuota que nadie informó.', unit: 'percent' },
  PLAZO_MERCADO_MESES: { name: 'Plazo de mercado', about: 'Se usa para estimar una cuota que nadie informó.', unit: 'months' },
};

export type Tone = 'good' | 'warn' | 'bad' | 'info' | 'plain';

export const EVENTS: Record<string, { name: string; tone: Tone }> = {
  AUTORIZADA: { name: 'Autorizada', tone: 'plain' },
  COMPLETADA: { name: 'Completada', tone: 'good' },
  DENEGADA: { name: 'Denegada', tone: 'bad' },
  ERROR: { name: 'Error', tone: 'bad' },
  APROBACION_SOLICITADA: { name: 'Aprobación pedida', tone: 'warn' },
  APROBACION_DECIDIDA: { name: 'Aprobación decidida', tone: 'info' },
  APROBACION_EJECUTADA: { name: 'Aprobación ejecutada', tone: 'info' },
  CONFIGURACION: { name: 'Configuración', tone: 'info' },
};

export const STATES: Record<string, { name: string; tone: Tone }> = {
  PENDIENTE: { name: 'Pendiente', tone: 'warn' },
  APROBADA: { name: 'Aprobada', tone: 'info' },
  EJECUTADA: { name: 'Ejecutada', tone: 'good' },
  RECHAZADA: { name: 'Rechazada', tone: 'bad' },
  FALLIDA: { name: 'Fallida', tone: 'bad' },
  VENCIDA: { name: 'Vencida', tone: 'plain' },
};

const REASONS: Record<string, string> = {
  OTRA_AGENCIA: 'El socio es de otra agencia',
  SOCIO_INEXISTENTE: 'El socio no existe',
  TICKET_INEXISTENTE_O_DE_OTRA_AREA: 'El ticket no existe o es de otra área',
  SOLICITUD_AJENA_O_INEXISTENTE: 'La solicitud no existe o es de otra persona',
  SIN_PERMISO_O_APAGADA: 'Sin permiso, o herramienta apagada',
  FUERA_DE_HORARIO: 'Fuera del horario permitido',
  LIMITE_POR_MINUTO: 'Superó el límite por minuto',
  LIMITE_POR_HORA: 'Superó el límite por hora',
  LIMITE_GENERAL: 'Superó el límite general por persona',
  ENTRADA_INVALIDA: 'Datos de entrada no válidos',
  SERVICIO_NO_DISPONIBLE: 'El sistema consultado no respondió',
  ERROR_INTERNO: 'Falla interna',
};

const FIELDS: Record<string, string> = {
  enabled: 'Encendida', maxPerMinute: 'Por minuto', maxPerHour: 'Por hora', agencyScope: 'Agencias', allowedFrom: 'Desde', allowedTo: 'Hasta',
  value: 'Valor', socio: 'Socio', cuota_propuesta: 'Cuota propuesta', asunto: 'Asunto', descripcion: 'Descripción', categoria: 'Categoría',
  prioridad: 'Prioridad', area: 'Área', solicitud: 'Solicitud', solicitud_id: 'Solicitud', consulta: 'Consulta', maximo: 'Máximo', ticket: 'Ticket', estado: 'Estado',
};

const WORDS: Record<string, string> = {
  BASE_DE_DATOS: 'Base de datos', EQUIPOS: 'Equipos', CORREO: 'Correo', SEGURIDAD: 'Seguridad', ACCESO: 'Acceso', RED: 'Red', CORE: 'Core', TI: 'TI',
  ALTA: 'Alta', MEDIA: 'Media', BAJA: 'Baja', OWN: 'Solo la propia', ALL: 'Todas', TODOS: 'Todos los créditos', CONSUMO: 'Consumo',
  MICROEMPRESA: 'Microempresa', PEQUENA_EMPRESA: 'Pequeña empresa', HIPOTECARIO: 'Hipotecario', ABIERTO: 'Abierto', CERRADO: 'Cerrado',
  OPERATIVO: 'Operativo', DEGRADADO: 'Degradado', CAIDO: 'Caído', PRESTAMO: 'Préstamo', TARJETA: 'Tarjeta', LINEA: 'Línea',
};

/** "EN_PROCESO" pasa a "En proceso"; lo conocido usa su nombre con tildes. */
export function word(value: unknown): string {
  if (value === true) return 'Sí';
  if (value === false) return 'No';
  const text = value !== null && typeof value === 'object' ? JSON.stringify(value) : String(value ?? '');
  if (Object.hasOwn(WORDS, text)) return WORDS[text];
  return /^[A-ZÑ]+(_[A-ZÑ]+)*$/.test(text) && text.length > 3 ? text[0] + text.slice(1).toLowerCase().replaceAll('_', ' ') : text;
}

export const field = (key: string) => Object.hasOwn(FIELDS, key) ? FIELDS[key] : word(key);
export const role = (code: string) => Object.hasOwn(ROLES, code) ? ROLES[code].name : word(code);

/** El motivo llega como "CÓDIGO:DETALLE". Explica la parte más concreta que conozca. */
export function reason(text: string): string {
  const [first, second, third] = text.split(':');
  if (first === 'HERRAMIENTA') return 'Cambió la herramienta';
  if (first === 'PERMISO') return `Cambió el permiso de ${role(second)}`;
  if (first === 'PARAMETRO_DE_RIESGO') return `Cambió ${RULES[second]?.name ?? word(second)}, ${word(third)}`;
  if (Object.hasOwn(STATES, first)) return STATES[first].name;
  for (const part of [second, first]) if (part && Object.hasOwn(REASONS, part)) return REASONS[part];
  return word(first);
}

export interface Detail { key: string; before?: string; value: string; }

/** En un cambio de configuración, solo lo que cambió. En el resto, los datos de la llamada. */
export function details(data: Record<string, unknown>): Detail[] {
  const before = data['antes'] as Record<string, unknown> | undefined;
  const after = data['despues'] as Record<string, unknown> | undefined;
  if (!before || !after) return Object.entries(data).map(([key, value]) => ({ key: field(key), value: word(value) }));
  return Object.keys(after).filter(key => String(before[key]) !== String(after[key]))
    .map(key => ({ key: field(key), before: word(before[key]), value: word(after[key]) }));
}

const relative = new Intl.RelativeTimeFormat('es', { numeric: 'auto' });

/** "hace 5 minutos", "dentro de 23 horas". */
export function when(date: string): string {
  const minutes = Math.round((Date.parse(date) - Date.now()) / 60_000);
  if (Math.abs(minutes) < 1) return 'hace un momento';
  if (Math.abs(minutes) < 60) return relative.format(minutes, 'minute');
  const hours = Math.round(minutes / 60);
  return Math.abs(hours) < 48 ? relative.format(hours, 'hour') : relative.format(Math.round(hours / 24), 'day');
}

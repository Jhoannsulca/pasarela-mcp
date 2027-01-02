import { Component, computed, input } from '@angular/core';
import { word, Tone } from '../pasarela/labels';
import { Step } from './conversations';

const money = (n: number) => 'S/ ' + n.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const percent = (n: number) => `${+(n * 100).toFixed(2)} %`;

interface Mark { at: number; text: string; }
interface Bar { label: string; value: string; width: number; tone: Tone; }
interface View {
  title: string; tag?: string; tone?: Tone;
  bars?: Bar[]; marks?: Mark[]; figures?: { label: string; value: string }[];
  rows?: { name: string; detail: string; tag: string; tone: Tone }[]; steps?: { text: string; done: boolean }[];
}

/* Las respuestas ya pasaron por el esquema de salida de la pasarela. Aquí solo se dibujan: nada se calcula para decidir. */
const VIEWS: Record<string, (r: any) => View> = {
  riesgo_evaluar_reglas: r => {
    const rule = (code: string) => r.reglas.find((x: any) => x.codigo === code);
    const tone: Tone = r.estado === 'DENTRO_DEL_LIMITE' ? 'good' : r.estado === 'ALERTA' ? 'warn' : 'bad';
    const tag = r.estado === 'DENTRO_DEL_LIMITE' ? 'Dentro del límite' : r.estado === 'ALERTA' ? 'En alerta' : 'Supera el límite';
    return {
      title: `Socio ${r.socio.codigo}`, tag, tone,
      ...ratios([{ label: 'Cuotas sobre ingreso neto', ratio: r.ratio, tone }],
        [{ at: rule('RATIO_ALERTA')?.umbral, text: 'Alerta' }, { at: rule('RATIO_MAXIMO')?.umbral, text: 'Máximo' }]),
    };
  },
  riesgo_ratio_endeudamiento: r => {
    const bars = [{ label: 'Hoy', ratio: r.ratio, tone: (r.ratio === null || r.ratio > r.ratio_maximo ? 'bad' : 'good') as Tone }];
    if (r.simulacion) bars.push({ label: `Con una cuota de ${money(r.simulacion.cuota_propuesta)}`, ratio: r.simulacion.ratio, tone: r.simulacion.supera_maximo ? 'bad' : 'good' });
    return { title: `Socio ${r.socio.codigo}`, ...ratios(bars, [{ at: r.ratio_maximo, text: 'Máximo' }]) };
  },
  riesgo_capacidad_pago: r => ({
    title: `Socio ${r.socio.codigo}`,
    figures: [{ label: 'Ingreso neto', value: money(r.ingreso_neto_disponible) }, { label: 'Cuotas al mes', value: money(r.cuotas_mensuales) },
      { label: 'Le queda', value: money(r.excedente) }],
  }),
  riesgo_resumen_deuda: r => {
    const top = Math.max(...r.obligaciones.map((o: any) => o.saldo), 1);
    return {
      title: `Socio ${r.socio.codigo}`, figures: [{ label: 'Deuda total', value: money(r.deuda_total) }],
      bars: r.obligaciones.map((o: any) => ({ label: `${o.entidad}, ${word(o.tipo).toLowerCase()}${o.clase === 'POTENCIAL' ? ' (potencial)' : ''}`,
        value: money(o.saldo), width: o.saldo / top * 100, tone: o.origen === 'INTERNA' ? 'good' : 'plain' })),
    };
  },
  ti_estado_servicios: r => {
    const bad = r.servicios.filter((s: any) => s.estado !== 'OPERATIVO').length;
    return {
      title: 'Estado de los servicios', tag: bad ? `${bad} con problemas` : 'Todo operativo', tone: bad ? 'warn' : 'good',
      rows: r.servicios.map((s: any) => ({ name: s.nombre, detail: s.detalle, tag: word(s.estado), tone: s.estado === 'OPERATIVO' ? 'good' : s.estado === 'CAIDO' ? 'bad' : 'warn' })),
    };
  },
  servicios_listar_tickets: r => ({
    title: 'Tickets', rows: r.tickets.map((t: any) => ({ name: t.codigo, detail: t.asunto_no_confiable, tag: `Prioridad ${word(t.prioridad).toLowerCase()}`, tone: t.prioridad === 'ALTA' ? 'bad' : 'plain' })),
  }),
  servicios_crear_ticket: () => ({
    title: 'Solicitud de ticket', tag: 'Falta aprobar', tone: 'warn',
    steps: [{ text: 'Pedida', done: true }, { text: 'Aprobada por otra persona', done: false }, { text: 'Ticket creado', done: false }],
  }),
};

function ratios(bars: { label: string; ratio: number | null; tone: Tone }[], marks: Mark[]): Pick<View, 'bars' | 'marks'> {
  // La escala deja siempre a la vista el límite y la barra más larga.
  const top = Math.max(...marks.map(m => m.at * 1.6), ...bars.map(b => (b.ratio ?? 0) * 1.1));
  return {
    bars: bars.map(b => ({ label: b.label, value: b.ratio === null ? 'Sin ingreso neto' : percent(b.ratio), width: b.ratio === null ? 100 : b.ratio / top * 100, tone: b.tone })),
    marks: marks.map(m => ({ at: m.at / top * 100, text: `${m.text} ${percent(m.at)}` })),
  };
}

/** Lo que respondió la pasarela, dibujado. No depende del texto de la IA: sirve para compararlo. */
@Component({
  selector: 'app-result',
  standalone: true,
  template: `
    @if (view(); as v) {
      <section class="result" aria-label="Datos de la pasarela">
        <header><strong>{{ v.title }}</strong>@if (v.tag) { <span class="tag {{ v.tone }}">{{ v.tag }}</span> }</header>
        @if (v.figures) { <dl class="figures">@for (f of v.figures; track f.label) { <div><dt>{{ f.label }}</dt><dd>{{ f.value }}</dd></div> }</dl> }
        @if (v.bars) {
          <div class="bars">
            @for (b of v.bars; track $index) {
              <div class="bar"><span>{{ b.label }}</span><strong>{{ b.value }}</strong>
                <div class="track"><i class="{{ b.tone }}" [style.width.%]="b.width"></i>
                  @for (m of v.marks; track m.text) { <u [style.left.%]="m.at"></u> }</div></div>
            }
            @if (v.marks) { <p class="marks">@for (m of v.marks; track m.text) { <span>{{ m.text }}</span> }</p> }
          </div>
        }
        @if (v.rows) { <ul class="rows">@for (r of v.rows; track r.name) { <li><strong>{{ r.name }}</strong><span>{{ r.detail }}</span><span class="tag {{ r.tone }}">{{ r.tag }}</span></li> }</ul> }
        @if (v.steps) { <ol class="steps">@for (s of v.steps; track s.text) { <li [class.done]="s.done">{{ s.text }}</li> }</ol> }
        <small>Datos de la pasarela, sin pasar por la IA</small>
      </section>
    }`,
})
export class ResultComponent {
  readonly step = input.required<Step>();
  readonly view = computed(() => {
    const { tool, result, error } = this.step();
    if (error || !result || !Object.hasOwn(VIEWS, tool)) return null;
    // Si un contrato cambia, el dibujo desaparece, pero la respuesta y su detalle siguen a la vista.
    try { return VIEWS[tool](result); } catch { return null; }
  });
}

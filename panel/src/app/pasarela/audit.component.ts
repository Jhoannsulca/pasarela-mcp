import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Subscription } from 'rxjs';
import { AuditEvent, PasarelaApi, Verification, explain } from './api';
import { EVENTS, details, reason, role, word } from './labels';
import { IconComponent, LoadingComponent, Notice, NoticeComponent } from './ui';

const EMPTY = { actor: '', type: '', trace: '' };

@Component({
  standalone: true,
  imports: [DatePipe, FormsModule, IconComponent, LoadingComponent, NoticeComponent],
  template: `
    <header class="page">
      <div><h1>Auditoría</h1><p class="lead">Registro de solo inserción. Cada evento incluye el hash del anterior, así que una alteración se nota.</p></div>
    </header>
    <app-notice [value]="notice()" (closed)="notice.set(null)" />
    <section class="chain" aria-live="polite" [class.good]="chain()?.intact" [class.bad]="chain()?.intact === false">
      <app-icon [name]="chain()?.intact === false ? 'alert' : 'shield'" />
      @if (chain(); as c) {
        @if (c.intact) { <div><strong>Cadena íntegra</strong><p>{{ c.total }} eventos revisados. Último hash: <code class="inline">{{ c.headHash?.slice(0, 16) }}…</code></p></div> }
        @else { <div><strong>Cadena alterada desde el evento {{ c.firstBadId }}</strong><p>Lo registrado a partir de ahí no es confiable. Avisa a seguridad.</p></div> }
      } @else { <div><strong>Integridad sin comprobar</strong><p>Recalcula el hash de todos los eventos y los compara.</p></div> }
      <button type="button" [disabled]="verifying()" (click)="verify()">{{ verifying() ? 'Verificando…' : 'Verificar cadena' }}</button>
    </section>

    <form class="filters" (ngSubmit)="search()">
      <label class="field">Persona <input name="actor" autocomplete="off" autocapitalize="off" [(ngModel)]="filter.actor"></label>
      <label class="field">Tipo de evento
        <select name="type" [(ngModel)]="filter.type" (ngModelChange)="filter.type = $event; search()">
          <option value="">Todos</option>
          @for (t of types; track t.code) { <option [value]="t.code">{{ t.name }}</option> }
        </select></label>
      <label class="field wide">Código de traza <input name="trace" autocomplete="off" [(ngModel)]="filter.trace"></label>
      <button class="secondary"><app-icon name="search" />Filtrar</button>
      @if (filtered()) { <button type="button" class="ghost" (click)="clear()">Quitar filtros</button> }
    </form>

    @if (events()) {
      <div class="scroll" [class.waiting]="loading()"><table class="stack audit">
        <thead><tr><th>Fecha</th><th>Persona</th><th>Evento</th><th>Herramienta y motivo</th><th>Detalle</th><th>Llamada</th></tr></thead>
        <tbody>
          @for (e of events(); track e.id) {
            <tr>
              <td data-l="Fecha" class="nowrap">{{ e.occurredAt | date: 'dd/MM/yyyy' }}<small>{{ e.occurredAt | date: 'HH:mm:ss' }} · n.º {{ e.id }}</small></td>
              <td data-l="Persona"><strong>{{ e.actor }}</strong><small>{{ roles(e.roles) }}</small></td>
              <td data-l="Evento"><span class="tag {{ kind(e).tone }}">{{ kind(e).name }}</span></td>
              <td data-l="Motivo">@if (e.tool) { <strong>{{ titles()[e.tool] || e.tool }}</strong> }
                @if (e.reason) { <p>{{ reason(e.reason) }}</p><code>{{ e.reason }}</code> }</td>
              <td data-l="Detalle">
                @for (d of details(e.details); track d.key) {
                  <div class="detail"><span>{{ d.key }}:</span>&ngsp;@if (d.before !== undefined) { <s>{{ d.before }}</s> →&ngsp;}<b>{{ d.value }}</b></div>
                } @empty { @if (e.eventType === 'CONFIGURACION') { <span class="muted">Se guardó sin cambios</span> } }
                @if (e.durationMs !== null) { <small>{{ e.durationMs }} ms</small> }</td>
              <td data-l="Llamada"><button type="button" class="link" [attr.title]="'Ver todos los eventos de ' + e.traceId" [attr.aria-label]="'Ver llamada ' + e.traceId" (click)="follow(e.traceId)">{{ e.traceId.slice(0, 8) }}</button></td>
            </tr>
          } @empty { <tr><td colspan="6" class="none">No hay eventos con ese filtro.</td></tr> }
        </tbody>
      </table></div>
      @if (more()) { <button type="button" class="secondary" [disabled]="loading()" (click)="search(true)">Ver anteriores</button> }
    } @else { <app-loading [error]="error()" (retry)="search()" /> }`,
})
export class AuditComponent implements OnInit {
  private readonly api = inject(PasarelaApi);
  private running?: Subscription;
  readonly types = Object.entries(EVENTS).map(([code, e]) => ({ code, name: e.name }));
  readonly events = signal<AuditEvent[] | null>(null);
  readonly chain = signal<Verification | null>(null);
  readonly titles = signal<Record<string, string>>({});
  readonly notice = signal<Notice | null>(null);
  readonly error = signal('');
  readonly loading = signal(false);
  readonly verifying = signal(false);
  readonly more = signal(false);
  /** El filtro con que se pidió lo que está en pantalla. "Ver anteriores" debe usar ese y no lo que se está escribiendo. */
  private readonly applied = signal(EMPTY);
  readonly filtered = computed(() => Object.values(this.applied()).some(Boolean));
  filter = { ...EMPTY };

  reason = reason;
  details = details;
  roles = (codes: string) => codes.split(',').map(role).join(', ');
  kind = (e: AuditEvent) => EVENTS[e.eventType] ?? { name: word(e.eventType), tone: 'plain' };

  ngOnInit() {
    this.search();
    // Solo mejora los nombres: si falla, queda el código de la herramienta.
    this.api.tools().subscribe({ next: tools => this.titles.set(Object.fromEntries(tools.map(t => [t.name, t.title]))), error: () => {} });
  }

  search(older = false) {
    const wanted = older ? this.applied() : { actor: this.filter.actor.trim(), type: this.filter.type, trace: this.filter.trace.trim() };
    if (wanted.trace && !/^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i.test(wanted.trace)) {
      this.notice.set({ text: 'El código de traza no tiene el formato correcto.', bad: true });
      return;
    }
    const before = older ? this.events()?.at(-1)?.id : undefined;
    this.running?.unsubscribe();
    this.loading.set(true);
    this.error.set('');
    this.running = this.api.audit({ ...wanted, before }).subscribe({
      next: page => {
        this.loading.set(false);
        this.notice.set(null);
        this.applied.set(wanted);
        this.events.set(older ? [...this.events() ?? [], ...page] : page);
        this.more.set(page.length === 50);
      },
      error: e => {
        this.loading.set(false);
        if (this.events()) this.notice.set({ text: explain(e), bad: true }); else this.error.set(explain(e));
      },
    });
  }

  follow(trace: string) { this.filter = { ...EMPTY, trace }; this.search(); }
  clear() { this.filter = { ...EMPTY }; this.search(); }

  verify() {
    this.verifying.set(true);
    this.api.verify().subscribe({
      next: v => { this.verifying.set(false); this.chain.set(v); },
      error: e => { this.verifying.set(false); this.notice.set({ text: explain(e), bad: true }); },
    });
  }
}

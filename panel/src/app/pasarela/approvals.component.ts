import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable, finalize } from 'rxjs';
import { Approval, PasarelaApi, explain } from './api';
import { PASARELA_IDENTITY } from './identity';
import { STATES, field, when, word } from './labels';
import { IconComponent, LoadingComponent, Notice, NoticeComponent } from './ui';

/** Se muestran con su propio diseño; el resto de los datos va en la lista. */
const SHOWN = ['asunto', 'descripcion', 'prioridad', 'categoria', 'area'];

@Component({
  standalone: true,
  imports: [DatePipe, FormsModule, IconComponent, LoadingComponent, NoticeComponent],
  template: `
    <header class="page">
      <div><h1>Aprobaciones</h1><p class="lead">El asistente solo puede pedir. Nada se ejecuta hasta que una persona distinta lo aprueba aquí.</p></div>
      <button type="button" class="secondary" [disabled]="busy()" (click)="load()"><app-icon name="refresh" />Actualizar</button>
    </header>
    <app-notice [value]="notice()" (closed)="notice.set(null)" />
    @if (requests()) {
      <h2>Por decidir <span class="number">{{ pending().length }}</span></h2>
      @for (r of pending(); track r.id) {
        <article class="request">
          <header><h3>{{ r.arguments['asunto'] ?? r.tool }}</h3><span class="tag warn">Pendiente</span></header>
          <p class="text">{{ r.arguments['descripcion'] }}</p>
          <p class="facts">
            @if (r.arguments['prioridad']) { <span class="tag" [class.bad]="r.arguments['prioridad'] === 'ALTA'">Prioridad {{ word(r.arguments['prioridad']).toLowerCase() }}</span> }
            @if (r.arguments['categoria']) { <span class="tag">{{ word(r.arguments['categoria']) }}</span> }
            <span>Lo pidió <strong>{{ r.requestedBy }}</strong>&ngsp;<time [attr.title]="r.requestedAt | date: 'dd/MM/yyyy HH:mm'">{{ when(r.requestedAt) }}</time></span>
            <span>Vence <time [attr.title]="r.expiresAt | date: 'dd/MM/yyyy HH:mm'">{{ when(r.expiresAt) }}</time></span>
          </p>
          @if (rest(r).length) { <dl>@for (a of rest(r); track a.key) { <dt>{{ a.key }}</dt><dd>{{ a.value }}</dd> }</dl> }
          @if (own(r)) {
            <p class="message"><app-icon name="alert" />Tú pediste este ticket, así que debe decidirlo otra persona.</p>
          } @else {
            <div class="actions">
              <input placeholder="Comentario" maxlength="500" [(ngModel)]="comments[r.id]" [attr.aria-label]="'Comentario para ' + r.arguments['asunto']">
              <button type="button" [disabled]="busy()" (click)="run(api.decide(r.id, true, comments[r.id] || ''))">Aprobar y crear</button>
              <button type="button" class="secondary danger" [disabled]="busy()" (click)="run(api.decide(r.id, false, comments[r.id] || ''))">Rechazar</button>
            </div>
          }
        </article>
      } @empty { <div class="empty"><app-icon name="check" /><p>No hay solicitudes por decidir.</p></div> }

      @if (closed().length) {
        <h2>Anteriores</h2>
        @for (r of closed(); track r.id) {
          <article class="request closed">
            <header><h3>{{ r.arguments['asunto'] ?? r.tool }}</h3><span class="tag {{ tone(r) }}">{{ state(r) }}</span></header>
            <p class="facts">
              <span>Lo pidió <strong>{{ r.requestedBy }}</strong> el {{ r.requestedAt | date: 'dd/MM/yyyy HH:mm' }}</span>
              @if (r.decidedBy) { <span>Decidió <strong>{{ r.decidedBy }}</strong> el {{ r.decidedAt | date: 'dd/MM/yyyy HH:mm' }}</span> }
              @if (r.resultRef) { <span>Ticket creado: <strong>{{ r.resultRef }}</strong></span> }
            </p>
            @if (r.comment) { <p class="text">“{{ r.comment }}”</p> }
            @if (r.status === 'FALLIDA' || r.status === 'APROBADA') {
              <div class="actions"><span class="muted">El ticket no se llegó a crear.</span>
                @if (!own(r)) { <button type="button" [disabled]="busy()" (click)="run(api.retry(r.id))">Reintentar</button> }</div>
            }
          </article>
        }
      }
    } @else { <app-loading [error]="error()" (retry)="load()" /> }`,
})
export class ApprovalsComponent implements OnInit {
  readonly api = inject(PasarelaApi);
  private readonly me = inject(PASARELA_IDENTITY).name?.() ?? null;
  readonly requests = signal<Approval[] | null>(null);
  readonly pending = computed(() => (this.requests() ?? []).filter(r => r.status === 'PENDIENTE'));
  readonly closed = computed(() => (this.requests() ?? []).filter(r => r.status !== 'PENDIENTE'));
  readonly notice = signal<Notice | null>(null);
  readonly error = signal('');
  readonly busy = signal(false);
  readonly comments: Record<string, string> = {};

  word = word;
  when = when;
  own = (r: Approval) => r.requestedBy === this.me;
  state = (r: Approval) => STATES[r.status]?.name ?? word(r.status);
  tone = (r: Approval) => STATES[r.status]?.tone ?? 'plain';
  rest = (r: Approval) => Object.entries(r.arguments).filter(([key]) => !SHOWN.includes(key)).map(([key, value]) => ({ key: field(key), value: word(value) }));

  ngOnInit() { this.load(); }

  load() {
    this.error.set('');
    this.api.approvals().subscribe({
      next: r => this.requests.set(r),
      // Si ya había una lista en pantalla, se conserva.
      error: e => this.requests() ? this.notice.set({ text: explain(e), bad: true }) : this.error.set(explain(e)),
    });
  }

  run(action: Observable<Approval>) {
    this.busy.set(true);
    action.pipe(finalize(() => this.busy.set(false))).subscribe({
      next: r => {
        this.notice.set(r.status === 'FALLIDA' ? { text: 'Se aprobó, pero el ticket no se pudo crear. Puedes reintentar.', bad: true }
          : { text: r.resultRef ? `Ticket ${r.resultRef} creado.` : `Solicitud ${r.status.toLowerCase()}.` });
        this.load();
      },
      error: e => { this.notice.set({ text: explain(e), bad: true }); this.load(); },
    });
  }
}

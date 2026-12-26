import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuditEvent, PasarelaApi, Verification, explain } from './api';

@Component({
  standalone: true,
  imports: [DatePipe, FormsModule],
  template: `
    <h1>Auditoría</h1>
    <p class="lead">Registro de solo inserción. Cada evento incluye el hash del anterior.</p>
    @if (message()) { <p class="message" role="status">{{ message() }}</p> }
    <div class="actions">
      <button (click)="verify()">Verificar cadena</button>
      @if (chain(); as c) {
        <span role="status">
          @if (c.intact) { ✓ Cadena íntegra: {{ c.total }} eventos. Último hash: <code class="inline">{{ c.headHash?.slice(0, 16) }}…</code> }
          @else { ✕ Alterada desde el evento {{ c.firstBadId }}. }
        </span>
      }
    </div>
    <form class="actions" (ngSubmit)="search()">
      <input name="actor" placeholder="Persona" aria-label="Persona" [(ngModel)]="filter.actor">
      <select name="type" aria-label="Tipo de evento" [(ngModel)]="filter.type">
        <option value="">Todos los eventos</option>
        @for (t of types; track t) { <option>{{ t }}</option> }
      </select>
      <input name="trace" class="wide" placeholder="Código de traza" aria-label="Código de traza" [(ngModel)]="filter.trace">
      <button class="secondary">Filtrar</button>
    </form>
    <div class="scroll"><table>
      <thead><tr><th>N.º</th><th>Fecha</th><th>Persona</th><th>Evento</th><th>Herramienta y motivo</th><th>Detalle</th></tr></thead>
      <tbody>
        @for (e of events(); track e.id) {
          <tr>
            <td>{{ e.id }}</td><td class="nowrap">{{ e.occurredAt | date: 'dd/MM HH:mm:ss' }}</td>
            <td>{{ e.actor }}<small>{{ e.roles }}</small></td>
            <td>{{ symbol(e.eventType) }} {{ e.eventType }}</td>
            <td><code>{{ e.tool }}</code>@if (e.reason) { <small>{{ e.reason }}</small> }</td>
            <td><code class="inline">{{ compact(e.details) }}</code>@if (e.durationMs !== null) { <small>{{ e.durationMs }} ms</small> }
              <small title="Código de traza">{{ e.traceId }}</small></td>
          </tr>
        } @empty { <tr><td colspan="6">No hay eventos con ese filtro.</td></tr> }
      </tbody>
    </table></div>
    @if (more()) { <button class="secondary" (click)="search(true)">Ver anteriores</button> }`,
})
export class AuditComponent implements OnInit {
  private readonly api = inject(PasarelaApi);
  readonly types = ['AUTORIZADA', 'DENEGADA', 'COMPLETADA', 'ERROR', 'APROBACION_SOLICITADA', 'APROBACION_DECIDIDA', 'APROBACION_EJECUTADA', 'CONFIGURACION'];
  readonly events = signal<AuditEvent[]>([]);
  readonly chain = signal<Verification | null>(null);
  readonly message = signal('');
  readonly more = signal(false);
  filter = { actor: '', type: '', trace: '' };

  ngOnInit() { this.search(); }

  search(older = false) {
    const trace = this.filter.trace.trim();
    if (trace && !/^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i.test(trace)) {
      this.message.set('El código de traza no tiene el formato correcto.');
      return;
    }
    const before = older ? this.events().at(-1)?.id : undefined;
    this.api.audit({ ...this.filter, trace, before }).subscribe({
      next: page => {
        this.message.set('');
        this.events.set(older ? [...this.events(), ...page] : page);
        this.more.set(page.length === 50);
      },
      error: e => this.message.set(explain(e)),
    });
  }

  verify() {
    this.api.verify().subscribe({ next: v => this.chain.set(v), error: e => this.message.set(explain(e)) });
  }

  compact = (details: Record<string, unknown>) =>
    Object.entries(details).map(([key, value]) => `${key}: ${typeof value === 'object' ? JSON.stringify(value) : value}`).join(', ');

  symbol(type: string) {
    return type === 'DENEGADA' || type === 'ERROR' ? '✕' : type === 'CONFIGURACION' ? '⚙' : '✓';
  }
}

import { DatePipe, KeyValuePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable, finalize } from 'rxjs';
import { Approval, PasarelaApi, explain } from './api';

@Component({
  standalone: true,
  imports: [DatePipe, FormsModule, KeyValuePipe],
  template: `
    <h1>Aprobaciones</h1>
    <p class="lead">El asistente solo puede pedir. Nada se ejecuta hasta que una persona distinta lo aprueba aquí.</p>
    @if (message()) { <p class="message" role="status">{{ message() }}</p> }
    @for (r of requests(); track r.id) {
      <article>
        <header><strong>{{ r.arguments['asunto'] }}</strong><span class="state" [class.pending]="r.status === 'PENDIENTE'">{{ r.status }}</span></header>
        <p class="lead">Pedido por {{ r.requestedBy }} el {{ r.requestedAt | date: 'dd/MM/yyyy HH:mm' }}. Vence el {{ r.expiresAt | date: 'dd/MM/yyyy HH:mm' }}.</p>
        <dl>@for (a of r.arguments | keyvalue; track a.key) { @if (a.key !== 'asunto') { <dt>{{ a.key }}</dt><dd>{{ a.value }}</dd> } }</dl>
        @if (r.status === 'PENDIENTE') {
          <div class="actions">
            <input placeholder="Comentario" maxlength="500" [(ngModel)]="comments[r.id]" [attr.aria-label]="'Comentario para ' + r.arguments['asunto']">
            <button [disabled]="busy()" (click)="run(api.decide(r.id, true, comments[r.id] || ''))">Aprobar y crear</button>
            <button class="secondary" [disabled]="busy()" (click)="run(api.decide(r.id, false, comments[r.id] || ''))">Rechazar</button>
          </div>
        } @else if (r.decidedBy) {
          <p>Decidió {{ r.decidedBy }}.@if (r.resultRef) { Ticket creado: <strong>{{ r.resultRef }}</strong>. } @if (r.comment) { Comentario: {{ r.comment }} }</p>
        }
        @if (r.status === 'FALLIDA' || r.status === 'APROBADA') { <button [disabled]="busy()" (click)="run(api.retry(r.id))">Reintentar</button> }
      </article>
    } @empty { <p>No hay solicitudes.</p> }`,
})
export class ApprovalsComponent implements OnInit {
  readonly api = inject(PasarelaApi);
  readonly requests = signal<Approval[]>([]);
  readonly message = signal('');
  readonly busy = signal(false);
  readonly comments: Record<string, string> = {};

  ngOnInit() {
    this.api.approvals().subscribe({ next: r => this.requests.set(r), error: e => this.message.set(explain(e)) });
  }

  run(action: Observable<Approval>) {
    this.busy.set(true);
    action.pipe(finalize(() => this.busy.set(false))).subscribe({
      next: r => { this.message.set(r.resultRef ? `Ticket ${r.resultRef} creado.` : `Solicitud ${r.status.toLowerCase()}.`); this.ngOnInit(); },
      error: e => { this.message.set(explain(e)); this.ngOnInit(); },
    });
  }
}

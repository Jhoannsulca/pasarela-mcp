import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { Grant, PasarelaApi, RiskParameter, explain } from './api';
import { PASARELA_IDENTITY } from './identity';

@Component({
  standalone: true,
  imports: [FormsModule],
  template: `
    <h1>Políticas</h1>
    @if (message()) { <p class="message" role="status">{{ message() }}</p> }
    <h2>Permisos</h2>
    <p class="lead">Sin una fila activa no hay acceso. El horario usa la hora de Lima.</p>
    <div class="scroll"><table>
      <thead><tr><th>Herramienta</th><th>Rol</th><th>Agencias</th><th>Desde</th><th>Hasta</th><th>Activo</th><th></th></tr></thead>
      <tbody>
        @for (g of grants(); track g.tool + g.role) {
          <tr>
            <td><code>{{ g.tool }}</code></td><td>{{ g.role }}</td>
            <td>@if (g.tool.startsWith('riesgo_')) {
              <select [(ngModel)]="g.agencyScope" [disabled]="!canEdit" [attr.aria-label]="'Agencias de ' + g.role + ' en ' + g.tool">
                <option value="OWN">Solo la propia</option><option value="ALL">Todas</option>
              </select> } @else { No aplica }</td>
            <td><input class="time" [(ngModel)]="g.allowedFrom" [disabled]="!canEdit" [attr.aria-label]="'Desde, ' + g.role + ' en ' + g.tool"></td>
            <td><input class="time" [(ngModel)]="g.allowedTo" [disabled]="!canEdit" [attr.aria-label]="'Hasta, ' + g.role + ' en ' + g.tool"></td>
            <td><input type="checkbox" [(ngModel)]="g.enabled" [disabled]="!canEdit" [attr.aria-label]="'Activar ' + g.role + ' en ' + g.tool"></td>
            <td>@if (canEdit) { <button (click)="save(api.saveGrant(g))">Guardar</button> }</td>
          </tr>
        }
      </tbody>
    </table></div>
    <h2>Reglas de riesgo</h2>
    <p class="lead">Valores ilustrativos. En uso real los propone la Unidad de Riesgos y los aprueba el Consejo de Administración.</p>
    <div class="scroll"><table>
      <thead><tr><th>Regla</th><th>Tipo de crédito</th><th>Valor</th><th>Referencia</th><th></th></tr></thead>
      <tbody>
        @for (p of parameters(); track p.code + p.creditType) {
          <tr>
            <td><code>{{ p.code }}</code></td><td>{{ p.creditType }}</td>
            <td><input type="number" min="0" step="0.01" [(ngModel)]="p.value" [disabled]="!canEdit" [attr.aria-label]="p.code + ' ' + p.creditType"></td>
            <td>{{ p.legalRef }}</td>
            <td>@if (canEdit) { <button (click)="save(api.saveRiskParameter(p))">Guardar</button> }</td>
          </tr>
        }
      </tbody>
    </table></div>`,
})
export class PoliciesComponent implements OnInit {
  readonly api = inject(PasarelaApi);
  readonly canEdit = inject(PASARELA_IDENTITY).roles().includes('ADMIN_PASARELA');
  readonly grants = signal<Grant[]>([]);
  readonly parameters = signal<RiskParameter[]>([]);
  readonly message = signal('');

  ngOnInit() {
    const error = (e: any) => this.message.set(explain(e));
    this.api.grants().subscribe({ next: g => this.grants.set(g), error });
    this.api.riskParameters().subscribe({ next: p => this.parameters.set(p), error });
  }

  save(action: Observable<void>) {
    action.subscribe({
      next: () => this.message.set('Cambio guardado y auditado.'),
      error: e => { this.message.set(explain(e)); this.ngOnInit(); },
    });
  }
}

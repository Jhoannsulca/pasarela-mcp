import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { PasarelaApi, Tool, explain } from './api';
import { PASARELA_IDENTITY } from './identity';

@Component({
  standalone: true,
  imports: [FormsModule],
  template: `
    <h1>Herramientas</h1>
    <p class="lead">Apagar una herramienta la retira de inmediato. Su contrato y su aprobación se definen en el código.</p>
    @if (message()) { <p class="message" role="status">{{ message() }}</p> }
    <div class="scroll"><table>
      <thead><tr><th>Herramienta</th><th>Tipo</th><th>Por minuto</th><th>Por hora</th><th>Encendida</th><th></th></tr></thead>
      <tbody>
        @for (t of tools(); track t.name) {
          <tr>
            <td><strong>{{ t.title }}</strong><code>{{ t.name }}</code></td>
            <td>{{ t.requiresApproval ? 'Escritura con aprobación' : 'Lectura' }}</td>
            <td><input type="number" min="1" max="1000" [(ngModel)]="t.maxPerMinute" [disabled]="!canEdit" [attr.aria-label]="'Máximo por minuto de ' + t.title"></td>
            <td><input type="number" min="1" max="20000" [(ngModel)]="t.maxPerHour" [disabled]="!canEdit" [attr.aria-label]="'Máximo por hora de ' + t.title"></td>
            <td><input type="checkbox" [(ngModel)]="t.enabled" [disabled]="!canEdit" [attr.aria-label]="'Encender ' + t.title"></td>
            <td>@if (canEdit) { <button (click)="save(t)">Guardar</button> }</td>
          </tr>
        }
      </tbody>
    </table></div>`,
})
export class ToolsComponent implements OnInit {
  private readonly api = inject(PasarelaApi);
  readonly canEdit = inject(PASARELA_IDENTITY).roles().includes('ADMIN_PASARELA');
  readonly tools = signal<Tool[]>([]);
  readonly message = signal('');

  ngOnInit() {
    this.api.tools().subscribe({ next: t => this.tools.set(t), error: e => this.message.set(explain(e)) });
  }

  save(tool: Tool) {
    this.api.saveTool(tool).subscribe({
      next: () => this.message.set(`${tool.title}: cambio guardado y auditado.`),
      error: e => { this.message.set(explain(e)); this.ngOnInit(); },
    });
  }
}

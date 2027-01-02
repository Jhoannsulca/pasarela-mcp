import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { PasarelaApi, Tool, explain } from './api';
import { PASARELA_IDENTITY } from './identity';
import { DOMAINS, word } from './labels';
import { Draft, LoadingComponent, Notice, NoticeComponent, SaveComponent } from './ui';

const between = (value: number | null, max: number) => Number.isInteger(value) && value! >= 1 && value! <= max;

@Component({
  standalone: true,
  imports: [FormsModule, LoadingComponent, NoticeComponent, SaveComponent],
  template: `
    <header class="page">
      <div><h1>Herramientas</h1>
        <p class="lead">Lo único que la IA puede usar. Apagar una la retira de inmediato. Su contrato y su aprobación se definen en el código.</p></div>
      @if (rows()) { <p class="count"><strong>{{ on() }}</strong> de {{ rows()!.length }} encendidas</p> }
    </header>
    <app-notice [value]="notice()" (closed)="notice.set(null)" />
    @if (rows()) {
      <div class="scroll"><table class="stack">
        <thead><tr><th>Herramienta</th><th>Tipo</th><th>Por minuto</th><th>Por hora</th><th>Encendida</th><th>Último cambio</th></tr></thead>
        @for (g of groups(); track g.name) {
          <tbody>
            <tr class="group"><th colspan="6" scope="rowgroup">{{ g.name }}</th></tr>
            @for (d of g.rows; track d.value.name) {
              <tr [class.changed]="d.dirty" [class.off]="!d.value.enabled">
                <td class="main"><strong>{{ d.value.title }}</strong><p>{{ d.value.description }}</p><code>{{ d.value.name }}</code></td>
                <td data-l="Tipo"><span class="tag" [class.warn]="d.value.requiresApproval">{{ d.value.requiresApproval ? 'Escribe con aprobación' : 'Solo lectura' }}</span></td>
                <td data-l="Por minuto">
                  @if (canEdit) { <input type="number" min="1" max="1000" [(ngModel)]="d.value.maxPerMinute" [attr.aria-invalid]="!minuteOk(d.value)" [attr.aria-label]="'Máximo por minuto de ' + d.value.title"> }
                  @else { {{ d.value.maxPerMinute }} }
                  @if (!minuteOk(d.value)) { <small class="error">De 1 a 1000</small> }</td>
                <td data-l="Por hora">
                  @if (canEdit) { <input type="number" min="1" max="20000" [(ngModel)]="d.value.maxPerHour" [attr.aria-invalid]="!hourOk(d.value)" [attr.aria-label]="'Máximo por hora de ' + d.value.title"> }
                  @else { {{ d.value.maxPerHour }} }
                  @if (!hourOk(d.value)) { <small class="error">De 1 a 20 000</small> }</td>
                <td data-l="Encendida">
                  @if (canEdit) { <input type="checkbox" class="switch" [(ngModel)]="d.value.enabled" [attr.aria-label]="'Encender ' + d.value.title"> }
                  @else { <span class="tag" [class.good]="d.value.enabled">{{ d.value.enabled ? 'Sí' : 'No' }}</span> }</td>
                <td data-l="Último cambio" class="last">
                  <app-save [dirty]="d.dirty" [invalid]="!minuteOk(d.value) || !hourOk(d.value)" [busy]="d.busy" [label]="d.value.title"
                    [by]="d.value.updatedBy" [at]="d.value.updatedAt" (save)="save(d)" (undo)="d.undo()" /></td>
              </tr>
            }
          </tbody>
        }
      </table></div>
    } @else { <app-loading [error]="error()" (retry)="load()" /> }`,
})
export class ToolsComponent implements OnInit {
  private readonly api = inject(PasarelaApi);
  private readonly identity = inject(PASARELA_IDENTITY);
  readonly canEdit = this.identity.roles().includes('ADMIN_PASARELA');
  readonly rows = signal<Draft<Tool>[] | null>(null);
  readonly groups = computed(() => {
    const rows = this.rows() ?? [];
    return [...new Set(rows.map(r => r.value.domain))].map(d => ({ name: DOMAINS[d] ?? word(d), rows: rows.filter(r => r.value.domain === d) }));
  });
  readonly notice = signal<Notice | null>(null);
  readonly error = signal('');

  on = () => this.rows()?.filter(r => r.value.enabled).length;
  minuteOk = (t: Tool) => between(t.maxPerMinute, 1000);
  hourOk = (t: Tool) => between(t.maxPerHour, 20000);

  ngOnInit() { this.load(); }

  load() {
    this.error.set('');
    this.api.tools().subscribe({ next: t => this.rows.set(t.map(x => new Draft(x))), error: e => this.error.set(explain(e)) });
  }

  save(draft: Draft<Tool>) {
    const sent = { ...draft.value };
    draft.busy = true;
    this.api.saveTool(sent).subscribe({
      next: () => { draft.busy = false; draft.commit(sent, this.identity.name?.() ?? 'Tú'); this.notice.set({ text: `${sent.title}: cambio guardado y auditado.` }); },
      error: e => { draft.busy = false; this.notice.set({ text: explain(e), bad: true }); },
    });
  }
}

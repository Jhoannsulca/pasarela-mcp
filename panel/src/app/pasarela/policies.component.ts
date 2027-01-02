import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable, forkJoin } from 'rxjs';
import { Grant, PasarelaApi, RiskParameter, explain } from './api';
import { PASARELA_IDENTITY } from './identity';
import { ROLES, RULES, role, word } from './labels';
import { Draft, LoadingComponent, Notice, NoticeComponent, SaveComponent } from './ui';

const TIME = /^([01]\d|2[0-3]):[0-5]\d$|^24:00$/;

@Component({
  standalone: true,
  imports: [FormsModule, LoadingComponent, NoticeComponent, SaveComponent],
  template: `
    <header class="page">
      <div><h1>Políticas</h1><p class="lead">Quién puede usar cada herramienta, cuándo y con qué límites de riesgo.</p></div>
    </header>
    <app-notice [value]="notice()" (closed)="notice.set(null)" />
    @if (grants().length) {
      <div class="section">
        <div><h2>Permisos</h2><p class="lead">Sin una fila activa no hay acceso. El horario usa la hora de Lima.</p></div>
        <label class="field">Ver el rol
          <select [ngModel]="chosen()" (ngModelChange)="chosen.set($event)">
            <option value="">Todos</option>
            @for (r of roles(); track r) { <option [value]="r">{{ name(r) }}</option> }
          </select></label>
      </div>
      <div class="scroll"><table class="stack">
        <thead><tr><th>Herramienta</th><th>Agencias</th><th>Desde</th><th>Hasta</th><th>Activo</th><th>Último cambio</th></tr></thead>
        @for (g of groups(); track g.role) {
          <tbody>
            <tr class="group"><th colspan="6" scope="rowgroup">{{ name(g.role) }}&ngsp;<small>{{ about(g.role) }}</small></th></tr>
            @for (d of g.rows; track d.value.tool) {
              <tr [class.changed]="d.dirty" [class.off]="!d.value.enabled">
                <td class="main"><strong>{{ titles()[d.value.tool] || d.value.tool }}</strong><code>{{ d.value.tool }}</code></td>
                <td data-l="Agencias">
                  @if (!d.value.tool.startsWith('riesgo_')) { <span class="muted">No aplica</span> }
                  @else if (canEdit) {
                    <select [(ngModel)]="d.value.agencyScope" [attr.aria-label]="'Agencias de ' + describe(d.value)">
                      <option value="OWN">Solo la propia</option><option value="ALL">Todas</option>
                    </select>
                  } @else { {{ word(d.value.agencyScope) }} }</td>
                <td data-l="Desde">
                  @if (canEdit) { <input class="time" maxlength="5" [(ngModel)]="d.value.allowedFrom" [attr.aria-invalid]="!!wrong(d.value)" [attr.aria-label]="'Desde, ' + describe(d.value)"> }
                  @else { {{ d.value.allowedFrom }} }</td>
                <td data-l="Hasta">
                  @if (canEdit) { <input class="time" maxlength="5" [(ngModel)]="d.value.allowedTo" [attr.aria-invalid]="!!wrong(d.value)" [attr.aria-label]="'Hasta, ' + describe(d.value)"> }
                  @else { {{ d.value.allowedTo }} }
                  @if (wrong(d.value); as w) { <small class="error">{{ w }}</small> }</td>
                <td data-l="Activo">
                  @if (canEdit) { <input type="checkbox" class="switch" [(ngModel)]="d.value.enabled" [attr.aria-label]="'Activar ' + describe(d.value)"> }
                  @else { <span class="tag" [class.good]="d.value.enabled">{{ word(d.value.enabled) }}</span> }</td>
                <td data-l="Último cambio" class="last">
                  <app-save [dirty]="d.dirty" [invalid]="!!wrong(d.value)" [busy]="d.busy" [label]="describe(d.value)"
                    [by]="d.value.updatedBy" [at]="d.value.updatedAt" (save)="saveGrant(d)" (undo)="d.undo()" /></td>
              </tr>
            }
          </tbody>
        }
      </table></div>

      <div class="section"><div><h2>Reglas de riesgo</h2>
        <p class="lead">Valores ilustrativos. En uso real los propone la Unidad de Riesgos y los aprueba el Consejo de Administración.</p></div></div>
      <div class="scroll"><table class="stack">
        <thead><tr><th>Tipo de crédito</th><th>Valor</th><th>Equivale a</th><th>Referencia</th><th>Último cambio</th></tr></thead>
        @for (g of rules(); track g.code) {
          <tbody>
            <tr class="group"><th colspan="5" scope="rowgroup">{{ g.name }}&ngsp;<small>{{ g.about }}</small></th></tr>
            @for (d of g.rows; track d.value.creditType) {
              <tr [class.changed]="d.dirty">
                <td class="main"><strong>{{ word(d.value.creditType) }}</strong></td>
                <td data-l="Valor">
                  @if (canEdit) { <input type="number" min="0" step="0.01" [(ngModel)]="d.value.value" [attr.aria-label]="g.name + ', ' + word(d.value.creditType)"> }
                  @else { {{ d.value.value }} }</td>
                <td data-l="Equivale a">{{ equals(d.value) }}</td>
                <td data-l="Referencia" class="muted">{{ d.value.legalRef }}</td>
                <td data-l="Último cambio" class="last">
                  <app-save [dirty]="d.dirty" [invalid]="d.value.value === null" [busy]="d.busy" [label]="g.name + ', ' + word(d.value.creditType)"
                    [by]="d.value.updatedBy" [at]="d.value.updatedAt" (save)="saveRule(d)" (undo)="d.undo()" /></td>
              </tr>
            }
          </tbody>
        }
      </table></div>
    } @else { <app-loading [error]="error()" (retry)="load()" /> }`,
})
export class PoliciesComponent implements OnInit {
  private readonly api = inject(PasarelaApi);
  private readonly identity = inject(PASARELA_IDENTITY);
  readonly canEdit = this.identity.roles().includes('ADMIN_PASARELA');
  readonly grants = signal<Draft<Grant>[]>([]);
  readonly parameters = signal<Draft<RiskParameter>[]>([]);
  readonly titles = signal<Record<string, string>>({});
  readonly chosen = signal('');
  readonly notice = signal<Notice | null>(null);
  readonly error = signal('');

  readonly roles = computed(() => [...new Set(this.grants().map(d => d.value.role))]);
  readonly groups = computed(() => this.roles().filter(r => !this.chosen() || r === this.chosen())
    .map(r => ({ role: r, rows: this.grants().filter(d => d.value.role === r) })));
  readonly rules = computed(() => {
    const codes = [...new Set(this.parameters().map(d => d.value.code))];
    const order = Object.keys(RULES);
    return codes.sort((a, b) => order.indexOf(a) - order.indexOf(b))
      .map(code => ({ code, name: RULES[code]?.name ?? word(code), about: RULES[code]?.about ?? '', rows: this.parameters().filter(d => d.value.code === code) }));
  });

  word = word;
  name = role;
  about = (code: string) => ROLES[code]?.about ?? '';
  describe = (g: Grant) => `${role(g.role)} en ${this.titles()[g.tool] ?? g.tool}`;

  wrong(g: Grant): string {
    if (!TIME.test(g.allowedFrom) || !TIME.test(g.allowedTo)) return 'Usa HH:MM, hasta 24:00';
    return g.allowedFrom < g.allowedTo ? '' : 'Debe ser posterior al inicio';
  }

  equals({ code, value }: RiskParameter): string {
    if (value === null) return '—';
    switch (RULES[code]?.unit) {
      case 'percent': return `${+(value * 100).toFixed(2)} %`;
      case 'months': return `${value} meses`;
      case 'entities': return value === 1 ? '1 entidad' : `${value} entidades`;
      default: return '—';
    }
  }

  ngOnInit() { this.load(); }

  load() {
    this.error.set('');
    forkJoin([this.api.tools(), this.api.grants(), this.api.riskParameters()]).subscribe({
      next: ([tools, grants, parameters]) => {
        this.titles.set(Object.fromEntries(tools.map(t => [t.name, t.title])));
        this.grants.set(grants.map(g => new Draft(g)));
        this.parameters.set(parameters.map(p => new Draft(p)));
      },
      error: e => this.error.set(explain(e)),
    });
  }

  saveGrant(draft: Draft<Grant>) { this.save(draft, sent => this.api.saveGrant(sent)); }
  saveRule(draft: Draft<RiskParameter>) { this.save(draft, sent => this.api.saveRiskParameter(sent)); }

  private save<T extends Grant | RiskParameter>(draft: Draft<T>, send: (sent: T) => Observable<void>) {
    const sent = { ...draft.value };
    draft.busy = true;
    send(sent).subscribe({
      next: () => { draft.busy = false; draft.commit(sent, this.identity.name?.() ?? 'Tú'); this.notice.set({ text: 'Cambio guardado y auditado.' }); },
      error: e => { draft.busy = false; this.notice.set({ text: explain(e), bad: true }); },
    });
  }
}

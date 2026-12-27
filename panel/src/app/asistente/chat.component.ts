import { JsonPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, ElementRef, afterNextRender, Injector, computed, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import { DemoSession } from '../demo/demo-session';
import { explain } from '../pasarela/api';
import { Conversations, Engine, OllamaStatus, Step } from './conversations';

const CREDIT = ['Evalúa al socio S-0002', '¿Y si S-0001 toma una cuota de 500?', '¿Cuánto debe el socio S-0007?', 'Evalúa al socio S-0004', '¿Qué tickets hay abiertos?'];
const SUPPORT = ['¿Hay algún servicio caído?', '¿Cómo vuelvo atrás la actualización de PostgreSQL?', 'Resume el ticket TK-1005', 'Crea un ticket porque falló el respaldo nocturno', '¿Ya se creó?'];

/** Chat de ejemplo. Muestra cómo usaría la pasarela alguien desde la intranet y qué ocurre en cada paso. */
@Component({
  standalone: true,
  imports: [FormsModule, JsonPipe],
  template: `
    <section class="chat">
      <h1>Asistente</h1>
      <div class="actions">
        <label for="engine">Quién responde</label>
        <select id="engine" name="engine" [ngModel]="engine()" (ngModelChange)="choose($event)" [disabled]="busy()">
          <option value="SIMULADA">IA simulada</option>
          <option value="OLLAMA">IA real en esta computadora (Ollama)</option>
        </select>
      </div>
      @if (engine() === 'SIMULADA') {
        <p class="message"><strong>IA simulada.</strong> Responde con reglas fijas, sin costo y sin internet. Las llamadas a la pasarela, los permisos y la auditoría funcionan de verdad, con datos ficticios.</p>
      } @else { @if (ollama(); as o) {
        @if (o.ready) {
          <p class="message"><strong>IA real: {{ o.model }}.</strong> Corre en tu computadora, sin costo. Puede tardar un minuto o más, y puede equivocarse: compara su texto con lo que respondió la pasarela.</p>
        } @else {
          <p class="message" role="status"><strong>La IA real no está lista.</strong> {{ o.detail }} <button class="secondary" (click)="check()">Comprobar otra vez</button></p>
        }
      } @else { <p class="message">Buscando Ollama…</p> } }

      <div aria-live="polite">
        @for (m of messages(); track $index) {
          <div class="bubble" [class.mine]="m.author === 'persona'">{{ m.text }}</div>
          @if (m.reply; as r) {
            <details>
              <summary>Qué pasó por detrás{{ r.steps.length ? '' : ' (no se consultó ningún dato)' }}</summary>
              <ol>
                <li>El asistente se conectó a la pasarela por MCP con tu identidad y pidió la lista de herramientas. Tu rol ve {{ r.tools.length }}:
                  <span class="names">@for (t of r.tools; track t.name) { <code class="inline">{{ t.name }}</code> }</span></li>
                @for (s of r.steps; track $index) {
                  <li>La IA eligió <code class="inline">{{ s.tool }}</code> con estos datos: <code class="inline">{{ compact(s) }}</code></li>
                  @if (s.error) { <li>La pasarela <strong>rechazó</strong> la llamada en {{ s.millis }} ms y lo dejó en la auditoría: <code class="inline">{{ s.error }}</code></li> }
                  @else {
                    <li>La pasarela revisó permisos, horario y límites, obtuvo los datos, ocultó los personales y lo auditó, en {{ s.millis }} ms. Respondió:
                      <pre tabindex="0" role="region" aria-label="Respuesta de la pasarela">{{ s.result | json }}</pre></li>
                  }
                  @if (r.simulated) { <li>La IA explicó ese resultado en palabras. No calculó nada.</li> }
                } @empty { <li>La IA respondió sin usar ninguna.</li> }
                @if (!r.simulated && r.steps.length) { <li>La IA leyó lo anterior y redactó su respuesta. El dato válido es el de la pasarela.</li> }
              </ol>
            </details>
          }
        }
        @if (busy()) { <p class="lead">{{ engine() === 'OLLAMA' ? 'La IA está pensando en tu computadora. Puede tardar un minuto o más…' : 'Consultando…' }}</p> }
      </div>
      @if (error()) { <p class="message" role="alert">{{ error() }}</p> }

      <div class="examples">
        @for (e of examples; track e) { <button class="secondary" [disabled]="busy()" (click)="send(e)">{{ e }}</button> }
      </div>
      <form class="actions" (ngSubmit)="send(draft)" #end>
        <input name="draft" class="grow" maxlength="1000" autocomplete="off" placeholder="Escribe tu pregunta" aria-label="Tu pregunta" [(ngModel)]="draft">
        <button [disabled]="busy()">Enviar</button>
      </form>
    </section>`,
})
export class ChatComponent {
  private readonly conversations = inject(Conversations);
  private readonly session = inject(DemoSession);
  private readonly injector = inject(Injector);
  private readonly end = viewChild.required<ElementRef<HTMLElement>>('end');
  private readonly person = this.session.user()!.usuario;
  readonly examples = ['ANALISTA_CREDITO', 'JEFE_RIESGOS'].includes(this.session.user()!.rol) ? CREDIT : SUPPORT;
  readonly messages = computed(() => this.conversations.all()[this.person] ?? []);
  readonly engine = this.conversations.engine;
  readonly ollama = signal<OllamaStatus | null>(null);
  readonly busy = signal(false);
  readonly error = signal('');
  draft = '';

  constructor() { if (this.engine() === 'OLLAMA') this.check(); }

  choose(engine: Engine) {
    this.engine.set(engine);
    this.error.set('');
    if (engine === 'OLLAMA') this.check();
  }

  check() {
    this.ollama.set(null);
    this.conversations.ollama().subscribe({
      next: status => this.ollama.set(status),
      error: e => this.ollama.set({ model: '', ready: false, detail: explain(e) }),
    });
  }

  compact = (step: Step) => JSON.stringify(step.arguments);

  send(text: string) {
    text = text.trim();
    if (!text || this.busy()) return;
    const previous = this.messages();
    this.conversations.add(this.person, { author: 'persona', text });
    this.draft = '';
    this.error.set('');
    this.busy.set(true);
    this.scroll();
    this.conversations.ask(text, previous).pipe(finalize(() => this.busy.set(false))).subscribe({
      next: reply => { this.conversations.add(this.person, { author: 'asistente', text: reply.text, reply }); this.scroll(); },
      error: (e: HttpErrorResponse) => { this.error.set(explain(e)); if (e.status === 401) this.conversations.expired(); },
    });
  }

  private scroll() {
    afterNextRender(() => this.end().nativeElement.scrollIntoView({ block: 'end' }), { injector: this.injector });
  }
}

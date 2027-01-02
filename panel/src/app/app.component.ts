import { Component, ElementRef, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { DemoSession, DemoUser } from './demo/demo-session';
import { IconComponent, IconName } from './pasarela/ui';

const HOME: Record<string, string> = { ADMIN_PASARELA: '/herramientas', AUDITOR: '/auditoria', SUPERVISOR_TI: '/aprobaciones' };

interface Link { path: string; text: string; icon: IconName; }
const CHAT: Link = { path: '/asistente', text: 'Asistente', icon: 'chat' };
const APPROVALS: Link = { path: '/aprobaciones', text: 'Aprobaciones', icon: 'inbox' };
const MANUAL: Link = { path: '/manual', text: 'Manual', icon: 'book' };
const CONTROL: Link[] = [
  { path: '/herramientas', text: 'Herramientas', icon: 'tools' },
  { path: '/politicas', text: 'Políticas', icon: 'shield' },
  { path: '/auditoria', text: 'Auditoría', icon: 'list' },
];

const AREAS = [
  { name: 'Créditos y riesgos', about: 'Consultan al asistente sobre socios', roles: ['ANALISTA_CREDITO', 'JEFE_RIESGOS'] },
  { name: 'Tecnología', about: 'Consultan servicios, piden y aprueban tickets', roles: ['AGENTE_TI', 'SUPERVISOR_TI'] },
  { name: 'Control', about: 'Revisan y administran la pasarela', roles: ['AUDITOR', 'ADMIN_PASARELA'] },
];

/** Marco de la demostración. En la intranet se usan solo las rutas de `pasarela/`. */
@Component({
  selector: 'app-root',
  standalone: true,
  imports: [IconComponent, RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    @if (session.user(); as user) {
      <a class="skip" href="#contenido" (click)="skip($event)">Ir al contenido</a>
      <div class="shell">
        <header class="side">
          <span class="brand"><img src="icono.svg" alt="" width="28" height="28">Pasarela MCP</span>
          <nav aria-label="Principal">
            @for (l of links(); track l.path) {
              <a [routerLink]="l.path" routerLinkActive="active" ariaCurrentWhenActive="page"><app-icon [name]="l.icon" />{{ l.text }}</a>
            }
          </nav>
          <div class="user">
            <span class="avatar" aria-hidden="true">{{ user.usuario[0] }}</span>
            <span class="who"><strong>{{ user.usuario }}</strong><small>{{ user.descripcion }}</small></span>
            <button type="button" class="leave" title="Salir" (click)="leave()"><app-icon name="exit" /><span>Salir</span></button>
          </div>
        </header>
        <main #content id="contenido" tabindex="-1"><router-outlet /></main>
      </div>
    } @else if (readingManual()) {
      <main class="reading"><router-outlet /></main>
    } @else {
      <div class="entry">
        <section class="pitch">
          <span class="brand"><img src="icono.svg" alt="" width="36" height="36">Pasarela MCP</span>
          <h1><span>La IA pregunta. </span><span>La pasarela decide.</span></h1>
          <p>Un asistente consulta los sistemas de la cooperativa solo a través de este control. Cada llamada se revisa y queda registrada.</p>
          <ol class="flow">
            <li><strong>Una persona pregunta</strong><span>con su propio rol y su agencia</span></li>
            <li><strong>La IA elige qué consultar</strong><span>de una lista cerrada de herramientas</span></li>
            <li class="gate"><strong>La pasarela revisa</strong>
              <span class="checks"><b>Permiso</b><b>Horario</b><b>Límite de uso</b><b>Datos personales ocultos</b><b>Registro</b></span></li>
            <li><strong>Los sistemas responden</strong><span>y la decisión final es de una persona</span></li>
          </ol>
        </section>
        <main class="people">
          <h2>¿Con quién quieres entrar?</h2>
          <p class="lead">Demostración con datos ficticios, sin contraseña. Cada persona ve algo distinto.</p>
          @if (session.ended()) { <p class="message" role="status">Tu sesión venció. Vuelve a entrar.</p> }
          @if (message()) { <p class="message bad" role="alert">{{ message() }} <button type="button" class="secondary" (click)="load()">Reintentar</button></p> }
          @for (a of areas(); track a.name) {
            <section>
              <h3>{{ a.name }}</h3><p>{{ a.about }}</p>
              @for (u of a.users; track u.usuario) {
                <button type="button" class="person" [disabled]="entering()" (click)="enter(u)">
                  <span class="avatar" aria-hidden="true">{{ u.usuario[0] }}</span>
                  <span class="who"><strong>{{ u.usuario }}</strong><small>{{ u.descripcion }}</small></span>
                  <app-icon name="arrow" />
                </button>
              }
            </section>
          }
          <p class="more"><app-icon name="book" /><a routerLink="/manual">Leer el manual de uso</a></p>
        </main>
      </div>
    }`,
})
export class AppComponent implements OnInit {
  readonly session = inject(DemoSession);
  private readonly router = inject(Router);
  private readonly content = viewChild<ElementRef<HTMLElement>>('content');
  private readonly users = signal<DemoUser[]>([]);
  readonly areas = computed(() => AREAS.map(a => ({ ...a, users: this.users().filter(u => a.roles.includes(u.rol)) })).filter(a => a.users.length));
  readonly message = signal('');
  readonly entering = signal(false);

  /** El manual se puede leer sin entrar. */
  readonly readingManual = toSignal(this.router.events.pipe(
    filter(e => e instanceof NavigationEnd), map(e => (e as NavigationEnd).urlAfterRedirects.startsWith('/manual'))), { initialValue: false });

  readonly links = computed(() => {
    const role = this.session.user()?.rol ?? '';
    // Administración y auditoría no usan herramientas: solo trabajan en el panel.
    if (role === 'ADMIN_PASARELA' || role === 'AUDITOR') return [...CONTROL, MANUAL];
    return role === 'SUPERVISOR_TI' ? [APPROVALS, CHAT, MANUAL] : [CHAT, MANUAL];
  });

  ngOnInit() { this.load(); }

  load() {
    this.message.set('');
    this.session.users().subscribe({
      next: users => this.users.set(users),
      error: () => this.message.set('No hay conexión con la pasarela, o el perfil de demostración está apagado.'),
    });
  }

  enter(user: DemoUser) {
    this.entering.set(true);
    this.message.set('');
    this.session.enter(user.usuario).subscribe({
      next: () => { this.entering.set(false); this.router.navigateByUrl(HOME[user.rol] ?? '/asistente'); },
      error: () => { this.entering.set(false); this.message.set('No se pudo entrar.'); },
    });
  }

  skip(event: Event) {
    event.preventDefault();
    this.content()?.nativeElement.focus();
  }

  leave() {
    this.session.leave();
    this.router.navigateByUrl('/');
  }
}

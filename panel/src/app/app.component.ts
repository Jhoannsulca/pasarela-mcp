import { Component, OnInit, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { DemoSession, DemoUser } from './demo/demo-session';

const HOME: Record<string, string> = { ADMIN_PASARELA: '/herramientas', AUDITOR: '/auditoria', SUPERVISOR_TI: '/aprobaciones' };
/** Estos roles no usan herramientas: solo trabajan en el panel. */
const WITHOUT_CHAT = ['ADMIN_PASARELA', 'AUDITOR'];

/** Marco de la demostración. En la intranet se usan solo las rutas de `pasarela/`. */
@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    @if (session.user(); as user) {
      <nav>
        <strong>Pasarela MCP</strong>
        @if (user.rol === 'SUPERVISOR_TI') { <a routerLink="/aprobaciones" routerLinkActive="active">Aprobaciones</a> }
        @if (usesChat(user)) { <a routerLink="/asistente" routerLinkActive="active">Asistente</a> } @else {
          <a routerLink="/herramientas" routerLinkActive="active">Herramientas</a>
          <a routerLink="/politicas" routerLinkActive="active">Políticas</a>
          <a routerLink="/auditoria" routerLinkActive="active">Auditoría</a>
        }
        <a routerLink="/manual" routerLinkActive="active">Manual</a>
        <span class="user">{{ user.descripcion }}</span>
        <button class="secondary" (click)="leave()">Salir</button>
      </nav>
    }
    @if (session.user() || readingManual()) {
      <main><router-outlet /></main>
    } @else {
      <main class="login">
        <h1>Pasarela MCP</h1>
        <p class="lead">Demostración con datos ficticios. Elige con qué persona entrar.</p>
        @for (u of users(); track u.usuario) {
          <button class="person" (click)="enter(u)"><strong>{{ u.usuario }}</strong><span>{{ u.descripcion }}</span></button>
        }
        <p><a routerLink="/manual">Leer el manual de uso</a></p>
        @if (message()) { <p class="message" role="status">{{ message() }}</p> }
      </main>
    }`,
})
export class AppComponent implements OnInit {
  readonly session = inject(DemoSession);
  private readonly router = inject(Router);
  readonly users = signal<DemoUser[]>([]);
  readonly message = signal('');

  /** El manual se puede leer sin entrar. */
  readonly readingManual = toSignal(this.router.events.pipe(
    filter(e => e instanceof NavigationEnd), map(e => (e as NavigationEnd).urlAfterRedirects.startsWith('/manual'))), { initialValue: false });

  usesChat = (user: DemoUser) => !WITHOUT_CHAT.includes(user.rol);

  ngOnInit() {
    this.session.users().subscribe({
      next: users => this.users.set([...users.filter(u => this.usesChat(u)), ...users.filter(u => !this.usesChat(u))]),
      error: () => this.message.set('No hay conexión con la pasarela, o el perfil de demostración está apagado.'),
    });
  }

  enter(user: DemoUser) {
    this.session.enter(user.usuario).subscribe({
      next: () => this.router.navigateByUrl(HOME[user.rol] ?? '/asistente'),
      error: () => this.message.set('No se pudo entrar.'),
    });
  }

  leave() {
    this.session.expired();
    this.router.navigateByUrl('/');
  }
}

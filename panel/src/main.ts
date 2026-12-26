import { inject } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { AppComponent } from './app/app.component';
import { DemoSession } from './app/demo/demo-session';
import { PASARELA_IDENTITY } from './app/pasarela/identity';
import { pasarelaInterceptor } from './app/pasarela/interceptor';

bootstrapApplication(AppComponent, {
  providers: [
    provideRouter([
      {
        path: 'asistente', canMatch: [() => inject(DemoSession).user() !== null],
        loadComponent: () => import('./app/asistente/chat.component').then(m => m.ChatComponent),
      },
      { path: '', loadChildren: () => import('./app/pasarela/pasarela.routes').then(m => m.PASARELA_ROUTES) },
      { path: '**', redirectTo: '' },
    ]),
    provideHttpClient(withInterceptors([pasarelaInterceptor])),
    // Al integrar el panel en la intranet, aquí va el servicio de sesión de la intranet.
    { provide: PASARELA_IDENTITY, useExisting: DemoSession },
  ],
}).catch(error => console.error(error));

import { inject } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { PreloadAllModules, provideRouter, withPreloading } from '@angular/router';
import { AppComponent } from './app/app.component';
import { DemoSession } from './app/demo/demo-session';
import { PASARELA_IDENTITY } from './app/pasarela/identity';
import { pasarelaInterceptor } from './app/pasarela/interceptor';

bootstrapApplication(AppComponent, {
  providers: [
    provideRouter([
      {
        path: 'asistente', title: 'Asistente · Pasarela MCP', canMatch: [() => inject(DemoSession).user() !== null],
        loadComponent: () => import('./app/asistente/chat.component').then(m => m.ChatComponent),
      },
      { path: '', loadChildren: () => import('./app/pasarela/pasarela.routes').then(m => m.PASARELA_ROUTES) },
      { path: '**', redirectTo: '' },
      // Las pantallas son pequeñas: se descargan en segundo plano para que cambiar de menú sea inmediato.
    ], withPreloading(PreloadAllModules)),
    provideHttpClient(withInterceptors([pasarelaInterceptor])),
    // Al integrar el panel en la intranet, aquí va el servicio de sesión de la intranet.
    { provide: PASARELA_IDENTITY, useExisting: DemoSession },
  ],
}).catch(error => console.error(error));

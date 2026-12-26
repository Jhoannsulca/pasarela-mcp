import { InjectionToken } from '@angular/core';

/** Lo único que el panel necesita saber de la sesión. La intranet lo implementa con su propio JWT. */
export interface PasarelaIdentity {
  token(): string | null;
  /** Roles de la pasarela: ADMIN_PASARELA, AUDITOR, SUPERVISOR_TI... Solo ordenan la vista; decide el backend. */
  roles(): string[];
  /** El backend rechazó el token. */
  expired(): void;
}

export const PASARELA_IDENTITY = new InjectionToken<PasarelaIdentity>('PASARELA_IDENTITY');

/** Dirección base de la API. En la intranet, la ruta del API Gateway. */
export const PASARELA_API = new InjectionToken<string>('PASARELA_API', { providedIn: 'root', factory: () => '/api' });

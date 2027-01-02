import { inject } from '@angular/core';
import { CanMatchFn, Routes } from '@angular/router';
import { PASARELA_IDENTITY } from './identity';

const oneOf = (...roles: string[]): CanMatchFn => () => inject(PASARELA_IDENTITY).roles().some(r => roles.includes(r));
const administration = [oneOf('ADMIN_PASARELA', 'AUDITOR')];

/** Rutas del panel. La intranet puede montarlas con loadChildren. */
export const PASARELA_ROUTES: Routes = [
  { path: 'auditoria', title: 'Auditoría · Pasarela MCP', canMatch: administration, loadComponent: () => import('./audit.component').then(m => m.AuditComponent) },
  { path: 'herramientas', title: 'Herramientas · Pasarela MCP', canMatch: administration, loadComponent: () => import('./tools.component').then(m => m.ToolsComponent) },
  { path: 'politicas', title: 'Políticas · Pasarela MCP', canMatch: administration, loadComponent: () => import('./policies.component').then(m => m.PoliciesComponent) },
  { path: 'aprobaciones', title: 'Aprobaciones · Pasarela MCP', canMatch: [oneOf('SUPERVISOR_TI')], loadComponent: () => import('./approvals.component').then(m => m.ApprovalsComponent) },
  { path: 'manual', title: 'Manual · Pasarela MCP', loadComponent: () => import('./manual.component').then(m => m.ManualComponent) },
];

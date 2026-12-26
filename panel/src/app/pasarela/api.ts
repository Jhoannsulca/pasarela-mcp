import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { PASARELA_API } from './identity';

export interface Tool {
  name: string; title: string; domain: string; access: string; requiresApproval: boolean; description: string;
  enabled: boolean; maxPerMinute: number; maxPerHour: number; updatedBy: string; updatedAt: string;
}
export interface Grant {
  tool: string; role: string; agencyScope: 'OWN' | 'ALL'; allowedFrom: string; allowedTo: string; enabled: boolean;
  updatedBy: string; updatedAt: string;
}
export interface RiskParameter { code: string; creditType: string; value: number; legalRef: string; updatedBy: string; updatedAt: string; }
export interface Approval {
  id: string; tool: string; arguments: Record<string, unknown>; requestedBy: string; requestedAt: string; expiresAt: string;
  status: string; decidedBy: string | null; decidedAt: string | null; comment: string | null; resultRef: string | null;
}
export interface AuditEvent {
  id: number; occurredAt: string; traceId: string; actor: string; roles: string; eventType: string; tool: string | null;
  reason: string | null; details: Record<string, unknown>; durationMs: number | null; hash: string;
}
export interface Verification { intact: boolean; total: number; firstBadId: number | null; headHash: string | null; }

@Injectable({ providedIn: 'root' })
export class PasarelaApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(PASARELA_API);

  tools = () => this.http.get<Tool[]>(`${this.base}/tools`);
  saveTool = (t: Tool) => this.http.put<void>(`${this.base}/tools/${t.name}`,
    { enabled: t.enabled, maxPerMinute: t.maxPerMinute, maxPerHour: t.maxPerHour });
  grants = () => this.http.get<Grant[]>(`${this.base}/grants`);
  saveGrant = (g: Grant) => this.http.put<void>(`${this.base}/grants/${g.tool}/${g.role}`,
    { agencyScope: g.agencyScope, allowedFrom: g.allowedFrom, allowedTo: g.allowedTo, enabled: g.enabled });
  riskParameters = () => this.http.get<RiskParameter[]>(`${this.base}/risk-parameters`);
  saveRiskParameter = (p: RiskParameter) => this.http.put<void>(`${this.base}/risk-parameters/${p.code}/${p.creditType}`, { value: p.value });
  approvals = () => this.http.get<Approval[]>(`${this.base}/approvals`);
  decide = (id: string, approve: boolean, comment: string) => this.http.post<Approval>(`${this.base}/approvals/${id}/decision`, { approve, comment });
  retry = (id: string) => this.http.post<Approval>(`${this.base}/approvals/${id}/retry`, null);
  verify = () => this.http.get<Verification>(`${this.base}/audit/verify`);
  audit(filter: { actor?: string; type?: string; trace?: string; before?: number }) {
    let params = new HttpParams().set('limit', 50);
    for (const [key, value] of Object.entries(filter)) if (value) params = params.set(key, value);
    return this.http.get<AuditEvent[]>(`${this.base}/audit`, { params });
  }
}

export function explain(error: HttpErrorResponse): string {
  if (error.status === 0) return 'No hay conexión con la pasarela.';
  if (error.status === 401) return 'Tu sesión venció. Vuelve a entrar.';
  if (error.status === 403) return 'Tu rol no permite esta acción.';
  return error.error?.detail ?? 'No se pudo completar la acción.';
}

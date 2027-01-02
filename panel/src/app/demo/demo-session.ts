import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { tap } from 'rxjs';
import { PasarelaIdentity } from '../pasarela/identity';

export interface DemoUser { usuario: string; rol: string; agencia: string; descripcion: string; }

/** SOLO DEMOSTRACIÓN: entra sin contraseña. El token queda en memoria y se pierde al recargar. */
@Injectable({ providedIn: 'root' })
export class DemoSession implements PasarelaIdentity {
  private readonly http = inject(HttpClient);
  private accessToken: string | null = null;
  readonly user = signal<DemoUser | null>(null);
  /** El acceso terminó sin que la persona lo pidiera. */
  readonly ended = signal(false);

  users = () => this.http.get<DemoUser[]>('/demo/users');

  enter(usuario: string) {
    return this.http.post<{ access_token: string; usuario: DemoUser }>('/demo/token', null, { params: { usuario } }).pipe(
      tap(r => { this.accessToken = r.access_token; this.user.set(r.usuario); this.ended.set(false); }));
  }

  token = () => this.accessToken;
  roles = () => { const user = this.user(); return user ? [user.rol] : []; };
  name = () => this.user()?.usuario ?? null;
  expired() { this.leave(); this.ended.set(true); }
  leave() { this.accessToken = null; this.user.set(null); this.ended.set(false); }
}

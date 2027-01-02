import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { PASARELA_IDENTITY } from '../pasarela/identity';

export interface Step { tool: string; arguments: Record<string, unknown>; result: unknown; error: string | null; millis: number; }
export interface Reply { text: string; simulated: boolean; tools: { name: string; title: string }[]; steps: Step[]; }
export type Engine = 'SIMULADA' | 'OLLAMA';
export interface OllamaStatus { model: string; ready: boolean; detail: string | null; }
export interface Message { author: 'persona' | 'asistente'; text: string; reply?: Reply; }

/** Conversaciones en memoria, una por persona. Se pierden al recargar la página. */
@Injectable({ providedIn: 'root' })
export class Conversations {
  private readonly http = inject(HttpClient);
  private readonly identity = inject(PASARELA_IDENTITY);
  readonly all = signal<Record<string, Message[]>>({});
  readonly engine = signal<Engine>('SIMULADA');

  add(person: string, message: Message) {
    this.all.update(all => ({ ...all, [person]: [...(all[person] ?? []), message] }));
  }

  clear(person: string) { this.all.update(all => ({ ...all, [person]: [] })); }

  ask(text: string, previous: Message[]) {
    const history = previous.slice(-20).map(m => ({ author: m.author, text: m.text.slice(0, 4000) }));
    return this.http.post<Reply>('/asistente-api/mensajes', { text, history, engine: this.engine() },
      { headers: { Authorization: `Bearer ${this.identity.token()}` } });
  }

  ollama() { return this.http.get<OllamaStatus>('/asistente-api/ollama'); }

  expired() { this.identity.expired(); }
}

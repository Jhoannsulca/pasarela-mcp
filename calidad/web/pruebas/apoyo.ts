import { APIRequestContext, Page, expect } from '@playwright/test';

/** Lo que cada persona de la demostración debe ver al entrar, y nada más. */
export const PERSONAS = {
  ana: { inicio: '/asistente', menu: ['Asistente', 'Manual'] },
  nora: { inicio: '/asistente', menu: ['Asistente', 'Manual'] },
  raul: { inicio: '/asistente', menu: ['Asistente', 'Manual'] },
  tomas: { inicio: '/asistente', menu: ['Asistente', 'Manual'] },
  sonia: { inicio: '/aprobaciones', menu: ['Aprobaciones', 'Asistente', 'Manual'] },
  elena: { inicio: '/auditoria', menu: ['Herramientas', 'Políticas', 'Auditoría', 'Manual'] },
  admin: { inicio: '/herramientas', menu: ['Herramientas', 'Políticas', 'Auditoría', 'Manual'] },
};
export type Persona = keyof typeof PERSONAS;

export async function entrar(page: Page, persona: Persona) {
  // Recargar borraría la conversación, que vive en la memoria de la página.
  if (page.url() === 'about:blank' || new URL(page.url()).pathname !== '/') await page.goto('/');
  await page.locator('button.person').filter({ has: page.getByText(persona, { exact: true }) }).click();
  await expect(page).toHaveURL(new RegExp(PERSONAS[persona].inicio + '$'));
}

export async function salir(page: Page) {
  await page.getByRole('button', { name: 'Salir' }).click();
  await expect(page.locator('button.person').first()).toBeVisible();
}

export const ir = (page: Page, menu: string) => page.getByRole('navigation').getByRole('link', { name: menu }).click();

/** Escribe en el chat y devuelve la última respuesta. */
export async function preguntar(page: Page, texto: string) {
  const respuestas = page.locator('.bubble:not(.mine)');
  const antes = await respuestas.count();
  await page.getByLabel('Tu pregunta').fill(texto);
  await page.getByRole('button', { name: 'Enviar' }).click();
  await expect(respuestas).toHaveCount(antes + 1);
  return respuestas.last();
}

export async function cabeceras(request: APIRequestContext, persona: Persona) {
  const respuesta = await request.post('/demo/token', { params: { usuario: persona } });
  return { Authorization: `Bearer ${(await respuesta.json()).access_token}` };
}

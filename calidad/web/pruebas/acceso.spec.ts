import { readFileSync } from 'node:fs';
import { expect, test } from '@playwright/test';
import { PERSONAS, Persona, entrar, ir, salir } from './apoyo';

for (const persona of Object.keys(PERSONAS) as Persona[]) {
  test(`${persona} ve solo el menú de su rol`, async ({ page }) => {
    await entrar(page, persona);
    await expect(page.getByRole('navigation').getByRole('link')).toHaveText(PERSONAS[persona].menu);
  });
}

test('sin entrar, una dirección interna lleva a la entrada', async ({ page }) => {
  for (const ruta of ['/auditoria', '/herramientas', '/aprobaciones', '/asistente']) {
    await page.goto(ruta);
    await expect(page.locator('button.person')).toHaveCount(7);
    await expect(page.getByRole('navigation')).toHaveCount(0);
  }
});

test('ninguna pantalla deja errores en el navegador', async ({ page }) => {
  const errores: string[] = [];
  page.on('console', m => { if (m.type() === 'error') errores.push(m.text()); });
  page.on('pageerror', e => errores.push(e.message));
  await entrar(page, 'admin');
  for (const menu of ['Políticas', 'Auditoría', 'Manual', 'Herramientas']) await ir(page, menu);
  await salir(page);
  await entrar(page, 'sonia');
  await ir(page, 'Asistente');
  await expect(page.getByLabel('Tu pregunta')).toBeVisible();
  expect(errores).toEqual([]);
});

test('salir borra la sesión', async ({ page }) => {
  await entrar(page, 'elena');
  await salir(page);
  await page.goBack();
  await expect(page.getByRole('heading', { name: 'Auditoría' })).toHaveCount(0);
});

test('si la sesión vence, la entrada lo explica', async ({ page }) => {
  await entrar(page, 'elena');
  await page.route('**/api/audit?**', ruta => ruta.fulfill({ status: 401 }));
  await page.getByRole('button', { name: 'Filtrar' }).click();
  await expect(page.getByText('Tu sesión venció. Vuelve a entrar.')).toBeVisible();
  await expect(page.locator('button.person')).toHaveCount(7);
});

test('el token no queda guardado en el navegador', async ({ page, context }) => {
  await entrar(page, 'ana');
  const guardado = await page.evaluate(() => JSON.stringify([{ ...localStorage }, { ...sessionStorage }]));
  expect(guardado).toBe('[{},{}]');
  expect(await context.cookies()).toEqual([]);
});

test('el manual se lee sin entrar y se adapta al rol', async ({ page }) => {
  await page.goto('/');
  await page.getByRole('link', { name: 'Leer el manual de uso' }).click();
  await expect(page.getByRole('heading', { name: 'Manual de uso' })).toBeVisible();
  await page.getByRole('link', { name: 'Volver a la entrada' }).click();
  await entrar(page, 'sonia');
  await page.getByRole('link', { name: 'Manual' }).click();
  await expect(page.locator('details[open] summary')).toHaveText(['Consultar servicios y pedir un ticket', 'Aprobar o rechazar solicitudes']);
});

test('el manual abre al escribir su dirección', async ({ page }) => {
  await page.goto('/manual');
  await expect(page.getByRole('heading', { name: 'Manual de uso' })).toBeVisible();
});

test('el manual de GitHub dice lo mismo que el del panel', async ({ page }) => {
  const publicado = readFileSync(process.env.MANUAL ?? '../../docs/manual.md', 'utf8').replaceAll('**', '');
  await page.goto('/manual');
  const textos = await page.locator('details').locator('summary, p, li, dt, dd').allTextContents();
  expect(textos.length).toBeGreaterThan(30);
  expect(textos.map(t => t.trim()).filter(t => !publicado.includes(t))).toEqual([]);
});

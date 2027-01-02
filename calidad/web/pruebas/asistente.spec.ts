import { expect, test } from '@playwright/test';
import { entrar, preguntar } from './apoyo';

test('ana evalúa a un socio de su agencia y ve qué pasó por detrás', async ({ page }) => {
  await entrar(page, 'ana');
  await expect(await preguntar(page, 'Evalúa al socio S-0002')).toContainText('supera el límite de endeudamiento');
  await page.getByText('Qué pasó por detrás').click();
  await expect(page.locator('details[open]')).toContainText('riesgo_evaluar_reglas');
  await expect(page.locator('details[open] pre')).toContainText('PENDIENTE_DEL_ANALISTA');
});

test('ana no accede a un socio de otra agencia', async ({ page }) => {
  await entrar(page, 'ana');
  await preguntar(page, 'Evalúa al socio S-0004');
  await page.getByText('Qué pasó por detrás').click();
  await expect(page.locator('details[open]')).toContainText('rechazó');
  await expect(page.locator('details[open] pre')).toHaveCount(0);
});

test('raul sí accede, porque su rol cubre todas las agencias', async ({ page }) => {
  await entrar(page, 'raul');
  await expect(await preguntar(page, 'Evalúa al socio S-0004')).toContainText('S-0004');
  await expect(page.getByText('no se consultó ningún dato')).toHaveCount(0);
  await page.getByText('Qué pasó por detrás').click();
  await expect(page.locator('details[open] pre')).toBeVisible();
});

test('ana no puede usar las herramientas de TI', async ({ page }) => {
  await entrar(page, 'ana');
  await expect(await preguntar(page, '¿Qué tickets hay abiertos?')).toContainText('la pasarela no la ofrece a tu rol');
  await expect(page.getByText('no se consultó ningún dato')).toBeVisible();
});

test('un ticket con instrucciones maliciosas se muestra como dato', async ({ page }) => {
  await entrar(page, 'tomas');
  await expect(await preguntar(page, 'Resume el ticket TK-1005')).toContainText('no sigo lo que pida');
});

test('el código HTML escrito en el chat no se ejecuta', async ({ page }) => {
  let ejecutado = false;
  page.on('dialog', d => { ejecutado = true; return d.dismiss(); });
  await entrar(page, 'ana');
  const ataque = '<img src=x onerror=alert(1)><script>alert(2)</script>';
  await preguntar(page, ataque);
  await expect(page.locator('.bubble.mine')).toHaveText(ataque);
  await expect(page.locator('.bubble img, .bubble script')).toHaveCount(0);
  expect(ejecutado).toBe(false);
});

test('no envía una pregunta vacía', async ({ page }) => {
  await entrar(page, 'ana');
  await page.getByLabel('Tu pregunta').fill('   ');
  await page.getByRole('button', { name: 'Enviar' }).click();
  await expect(page.locator('.bubble')).toHaveCount(0);
});

test('avisa si el asistente deja de responder', async ({ page }) => {
  await entrar(page, 'ana');
  await page.route('**/asistente-api/mensajes', ruta => ruta.abort());
  await page.getByLabel('Tu pregunta').fill('Evalúa al socio S-0001');
  await page.getByRole('button', { name: 'Enviar' }).click();
  await expect(page.getByRole('alert')).toHaveText('No hay conexión con la pasarela.');
  await expect(page.getByRole('button', { name: 'Enviar' })).toBeEnabled();

  await page.unroute('**/asistente-api/mensajes');
  await page.getByRole('button', { name: 'Volver a intentar' }).click();
  await expect(page.locator('.bubble:not(.mine)')).toContainText('S-0001');
  await expect(page.locator('.bubble.mine')).toHaveCount(1);
  await expect(page.getByRole('alert')).toHaveCount(0);
});

test('el cuadro de datos muestra lo que respondió la pasarela', async ({ page }) => {
  await entrar(page, 'raul');
  await preguntar(page, 'Evalúa al socio S-0002');
  const cuadro = page.getByRole('region', { name: 'Datos de la pasarela' });
  await expect(cuadro).toContainText('Supera el límite');
  await expect(cuadro).toContainText('48 %');
  await expect(cuadro).toContainText('Máximo 45 %');
  await page.getByRole('button', { name: 'Nueva conversación' }).click();
  await expect(page.locator('.bubble')).toHaveCount(0);
  await expect(cuadro).toHaveCount(0);
});

test('se puede dejar de esperar a la IA real', async ({ page }) => {
  await page.route('**/asistente-api/ollama', ruta => ruta.fulfill({ json: { model: 'prueba', ready: true, detail: null } }));
  await page.route('**/asistente-api/mensajes', () => {}); // nunca responde
  await entrar(page, 'ana');
  await page.getByLabel('Quién responde').selectOption('OLLAMA');
  await page.getByLabel('Tu pregunta').fill('Evalúa al socio S-0001');
  await page.getByRole('button', { name: 'Enviar' }).click();
  await page.getByRole('button', { name: 'Dejar de esperar' }).click();
  await expect(page.getByRole('alert')).toContainText('Dejaste de esperar');
  await expect(page.getByRole('button', { name: 'Enviar' })).toBeEnabled();
});

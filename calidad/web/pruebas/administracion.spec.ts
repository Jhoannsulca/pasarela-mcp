import { expect, test } from '@playwright/test';
import { cabeceras, entrar, ir, preguntar, salir } from './apoyo';

const HERRAMIENTA = 'ti_estado_servicios';

test('apagar una herramienta la retira de inmediato', async ({ page, request }) => {
  const fila = () => page.getByRole('row').filter({ hasText: HERRAMIENTA });
  try {
    await entrar(page, 'admin');
    await fila().getByRole('checkbox').uncheck();
    await fila().getByRole('button', { name: 'Guardar' }).click();
    await expect(page.getByRole('status')).toBeVisible();
    await salir(page);

    await entrar(page, 'tomas');
    await expect(await preguntar(page, '¿Hay algún servicio caído?')).toContainText('la pasarela no la ofrece a tu rol');
  } finally {
    const headers = await cabeceras(request, 'admin');
    const lista = await (await request.get('/api/tools', { headers })).json();
    const { maxPerMinute, maxPerHour } = lista.find((h: { name: string }) => h.name === HERRAMIENTA);
    const respuesta = await request.put(`/api/tools/${HERRAMIENTA}`, { headers, data: { enabled: true, maxPerMinute, maxPerHour } });
    expect(respuesta.ok()).toBe(true);
  }
});

test('elena mira las políticas, pero no puede cambiarlas', async ({ page }) => {
  await entrar(page, 'elena');
  for (const menu of ['Herramientas', 'Políticas']) {
    await ir(page, menu);
    await expect(page.getByRole('heading', { name: menu })).toBeVisible();
    await expect(page.getByRole('row').nth(1)).toBeVisible();
    await expect(page.getByRole('button', { name: 'Guardar' })).toHaveCount(0);
    expect(await page.locator('main input:enabled, main select:enabled').count()).toBe(0);
  }
});

test('la cadena de auditoría está íntegra y los rechazos quedan registrados', async ({ page }) => {
  await entrar(page, 'ana');
  await preguntar(page, 'Evalúa al socio S-0004');
  await salir(page);

  await entrar(page, 'elena');
  await page.getByRole('button', { name: 'Verificar cadena' }).click();
  await expect(page.getByText('Cadena íntegra')).toBeVisible();
  await page.getByLabel('Persona').fill('ana');
  await page.getByLabel('Tipo de evento').selectOption('DENEGADA');
  await page.getByRole('button', { name: 'Filtrar' }).click();
  const filas = page.locator('tbody tr');
  await expect(filas.filter({ hasNotText: 'DENEGADA' })).toHaveCount(0);
  await expect(filas.first()).toContainText('OTRA_AGENCIA');
});

test('un código de traza mal escrito se explica', async ({ page }) => {
  await entrar(page, 'elena');
  await page.getByLabel('Código de traza').fill("1' OR '1'='1");
  await page.getByRole('button', { name: 'Filtrar' }).click();
  await expect(page.getByRole('status')).toHaveText('El código de traza no tiene el formato correcto.');
});

import AxeBuilder from '@axe-core/playwright';
import { Page, expect, test } from '@playwright/test';
import { entrar, ir, preguntar } from './apoyo';

async function revisar(page: Page) {
  const { violations } = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa']).analyze();
  expect(violations.map(v => `${v.id}: ${v.help} (${v.nodes.map(n => n.target).join(', ')})`)).toEqual([]);
}

for (const colorScheme of ['light', 'dark'] as const) {
  test.describe(`tema ${colorScheme === 'light' ? 'claro' : 'oscuro'}`, () => {
    test.use({ colorScheme });

    test('entrada y manual', async ({ page }) => {
      await page.goto('/');
      await expect(page.locator('button.person')).toHaveCount(7);
      await revisar(page);
      await page.goto('/manual');
      await expect(page.getByRole('heading', { name: 'Manual de uso' })).toBeVisible();
      await revisar(page);
    });

    test('chat', async ({ page }) => {
      await entrar(page, 'ana');
      await preguntar(page, 'Evalúa al socio S-0001');
      await page.getByText('Qué pasó por detrás').click();
      await revisar(page);
    });

    test('panel', async ({ page }) => {
      await entrar(page, 'admin');
      for (const menu of ['Herramientas', 'Políticas', 'Auditoría']) {
        await ir(page, menu);
        await expect(page.locator('tbody tr').first()).toBeVisible();
        await revisar(page);
      }
    });

    test('aprobaciones', async ({ page }) => {
      await entrar(page, 'sonia');
      await expect(page.locator('article, main p').first()).toBeVisible();
      await revisar(page);
    });
  });
}

test('en un celular nada se sale de la pantalla', async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  const sobra = () => page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
  await page.goto('/manual');
  expect(await sobra(), 'manual').toBe(0);
  await entrar(page, 'ana');
  await preguntar(page, 'Evalúa al socio S-0001');
  await page.getByText('Qué pasó por detrás').click();
  expect(await sobra(), 'chat').toBe(0);
  await page.getByRole('button', { name: 'Salir' }).click();
  await entrar(page, 'admin');
  for (const menu of ['Políticas', 'Auditoría', 'Herramientas']) {
    await ir(page, menu);
    await expect(page.locator('tbody tr').first()).toBeVisible();
    expect(await sobra(), menu).toBe(0);
  }
});

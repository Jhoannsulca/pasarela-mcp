import { Page, expect, test } from '@playwright/test';
import { cabeceras, entrar, preguntar, salir } from './apoyo';

/** Solo letras: la pasarela oculta los números largos porque podrían ser un DNI o una cuenta. */
const marca = () => Array.from({ length: 8 }, () => 'abcdefghjkmnpqrstuvwxyz'[Math.floor(Math.random() * 23)]).join('');

async function pedir(page: Page, asunto: string) {
  await entrar(page, 'tomas');
  await expect(await preguntar(page, `Crea un ticket porque ${asunto}`)).toContainText('El ticket todavía no existe');
}
const solicitud = (page: Page, asunto: string) => page.locator('article').filter({ hasText: asunto }).first();

test('un ticket solo se crea cuando otra persona lo aprueba', async ({ page }) => {
  const asunto = `falló el respaldo ${marca()}`;
  await pedir(page, asunto);
  await expect(await preguntar(page, '¿Ya se creó?')).toContainText('pendiente');
  await salir(page);

  await entrar(page, 'sonia');
  await solicitud(page, asunto).getByRole('button', { name: 'Aprobar y crear' }).click();
  await expect(page.getByRole('status')).toHaveText(/^Ticket TK-\d+ creado\.$/);
  await expect(solicitud(page, asunto)).toContainText('Ejecutada');
  await salir(page);

  await entrar(page, 'tomas');
  await expect(await preguntar(page, '¿Ya se creó?')).toContainText(/Su código es TK-\d+/);
});

test('una solicitud rechazada no crea nada', async ({ page }) => {
  const asunto = `sobra este pedido ${marca()}`;
  await pedir(page, asunto);
  await salir(page);

  await entrar(page, 'sonia');
  const pedido = solicitud(page, asunto);
  await pedido.getByPlaceholder('Comentario').fill('No corresponde');
  await pedido.getByRole('button', { name: 'Rechazar' }).click();
  await expect(pedido).toContainText('Rechazada');
  await expect(pedido).toContainText('No corresponde');
  await expect(pedido).not.toContainText('Ticket creado');
});

test('sonia no puede aprobar lo que ella misma pidió', async ({ page, request }) => {
  const asunto = `yo lo pido y yo lo apruebo ${marca()}`;
  await entrar(page, 'sonia');
  await page.getByRole('link', { name: 'Asistente' }).click();
  await preguntar(page, `Crea un ticket porque ${asunto}`);
  await page.getByRole('link', { name: 'Aprobaciones' }).click();
  await expect(solicitud(page, asunto)).toContainText('debe decidirlo otra persona');
  await expect(solicitud(page, asunto).getByRole('button')).toHaveCount(0);

  // La pantalla no ofrece el botón, pero quien lo impide es el servidor.
  const headers = await cabeceras(request, 'sonia');
  const lista: { id: string; arguments: { asunto: string } }[] = await (await request.get('/api/approvals', { headers })).json();
  const { id } = lista.find(s => s.arguments.asunto.toLowerCase().includes(asunto))!;
  const respuesta = await request.post(`/api/approvals/${id}/decision`, { headers, data: { approve: true, comment: '' } });
  expect(respuesta.status()).toBe(409);
  await page.getByRole('button', { name: 'Actualizar' }).click();
  await expect(solicitud(page, asunto)).toContainText('Pendiente');
});

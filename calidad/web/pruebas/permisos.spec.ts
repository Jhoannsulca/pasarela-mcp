import { expect, test } from '@playwright/test';
import { PERSONAS, Persona, cabeceras } from './apoyo';

/** La pantalla puede esconder un botón, pero quien decide es el servidor. Aquí se le pregunta directamente. */
const LECTURA: Persona[] = ['elena', 'admin'];
const RUTAS: [string, Persona[]][] = [
  ['/api/tools', LECTURA],
  ['/api/grants', LECTURA],
  ['/api/risk-parameters', LECTURA],
  ['/api/audit', LECTURA],
  ['/api/audit/verify', LECTURA],
  ['/api/approvals', ['sonia']],
];

for (const [ruta, permitidas] of RUTAS) {
  test(`GET ${ruta} responde solo a ${permitidas.join(' y ')}`, async ({ request }) => {
    expect((await request.get(ruta)).status(), 'sin token').toBe(401);
    expect((await request.get(ruta, { headers: { Authorization: 'Bearer inventado' } })).status(), 'token falso').toBe(401);
    for (const persona of Object.keys(PERSONAS) as Persona[]) {
      const respuesta = await request.get(ruta, { headers: await cabeceras(request, persona) });
      expect(respuesta.status(), persona).toBe(permitidas.includes(persona) ? 200 : 403);
    }
  });
}

test('elena no puede cambiar una herramienta aunque llame a la API', async ({ request }) => {
  const respuesta = await request.put('/api/tools/riesgo_resumen_deuda', {
    headers: await cabeceras(request, 'elena'), data: { enabled: false, maxPerMinute: 1, maxPerHour: 1 },
  });
  expect(respuesta.status()).toBe(403);
});

test('un token alterado no sirve', async ({ request }) => {
  const { Authorization } = await cabeceras(request, 'ana');
  const [cabecera, datos, firma] = Authorization.split('.');
  const cambiado = JSON.parse(Buffer.from(datos, 'base64url').toString());
  cambiado.roles = ['ADMIN_PASARELA'];
  const falso = [cabecera, Buffer.from(JSON.stringify(cambiado)).toString('base64url'), firma].join('.');
  expect((await request.get('/api/tools', { headers: { Authorization: falso } })).status()).toBe(401);
});

test('la página envía las cabeceras de protección', async ({ request }) => {
  const cabecerasPagina = (await request.get('/')).headers();
  expect(cabecerasPagina['content-security-policy']).toContain("default-src 'self'");
  expect(cabecerasPagina['content-security-policy']).not.toContain('unsafe');
  expect(cabecerasPagina['x-content-type-options']).toBe('nosniff');
  expect(cabecerasPagina['referrer-policy']).toBe('no-referrer');
  expect(cabecerasPagina['server']).toBe('nginx');
});

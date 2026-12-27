import { defineConfig, devices } from '@playwright/test';

const informes = process.env.INFORMES ?? '../informes';

export default defineConfig({
  testDir: 'pruebas',
  // Las pruebas comparten la misma base de datos y la pasarela limita las llamadas por persona.
  workers: 1,
  forbidOnly: !!process.env.CI,
  timeout: 30_000,
  outputDir: `${informes}/web-detalle`,
  reporter: [
    ['list'],
    ['json', { outputFile: `${informes}/web.json` }],
    ['html', { outputFolder: `${informes}/web`, open: 'never' }],
  ],
  use: {
    baseURL: process.env.OBJETIVO ?? 'http://localhost:4200',
    locale: 'es-PE',
    timezoneId: 'America/Lima',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  projects: [{ name: 'chromium', use: devices['Desktop Chrome'] }],
});

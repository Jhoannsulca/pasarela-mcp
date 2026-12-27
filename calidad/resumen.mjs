// Junta los informes que existan en informes/resumen.md. En GitHub también los muestra en la página de la ejecución.
import { appendFileSync, existsSync, readFileSync, readdirSync, writeFileSync } from 'node:fs';

const carpeta = new URL('informes/', import.meta.url);
const leer = nombre => existsSync(new URL(nombre, carpeta)) ? JSON.parse(readFileSync(new URL(nombre, carpeta), 'utf8')) : null;
const celda = texto => String(texto ?? '').replace(/\|/g, '\\|').replace(/\s+/g, ' ');
const filas = [];
const detalle = [];

const web = leer('web.json');
if (web) {
  const { expected, unexpected, flaky, skipped } = web.stats;
  filas.push(['Web (Playwright)', unexpected ? 'Falla' : 'Pasa', `${expected} pasan, ${unexpected} fallan, ${flaky} inestables, ${skipped} omitidas`]);
}

const codigo = leer('codigo.json');
if (codigo) {
  filas.push(['Código (Semgrep)', codigo.results.length ? 'Falla' : 'Pasa', `${codigo.results.length} hallazgos en ${codigo.paths.scanned.length} archivos`]);
  for (const r of codigo.results) detalle.push(['Código', r.extra.severity, r.check_id.split('.').at(-1), `${r.path}:${r.start.line}`]);
}

const informes = existsSync(carpeta) ? readdirSync(carpeta).filter(n => /^dependencias-.*\.json$/.test(n)).sort() : [];
if (informes.length) {
  let porCorregir = 0, sinCorreccion = 0, aceptadas = 0;
  for (const nombre of informes) {
    for (const r of leer(nombre).Results ?? []) {
      aceptadas += (r.ExperimentalModifiedFindings ?? []).length;
      const hallazgos = [
        ...(r.Vulnerabilities ?? []).map(v => ({ id: v.VulnerabilityID, nivel: v.Severity, donde: `${v.PkgName} ${v.InstalledVersion}`, corregir: v.FixedVersion })),
        ...(r.Misconfigurations ?? []).map(m => ({ id: m.ID, nivel: m.Severity, donde: r.Target, corregir: m.Resolution })),
        ...(r.Secrets ?? []).map(s => ({ id: s.RuleID, nivel: s.Severity, donde: `${r.Target}:${s.StartLine}`, corregir: 'quitar' })),
      ].filter(h => ['HIGH', 'CRITICAL'].includes(h.nivel));
      for (const h of hallazgos) {
        h.corregir ? porCorregir++ : sinCorreccion++;
        detalle.push(['Dependencias', h.nivel, h.id, `${h.donde}. ${h.corregir ? `Corrección: ${h.corregir}` : 'Sin corrección publicada'}`]);
      }
    }
  }
  filas.push(['Dependencias (Trivy)', porCorregir ? 'Falla' : 'Pasa', `Altas y críticas: ${porCorregir} por corregir, ${sinCorreccion} sin corrección publicada. Aceptadas con motivo: ${aceptadas}`]);
}

const ataque = leer('ataque.json');
if (ataque) {
  const alertas = ataque.site.flatMap(s => s.alerts.map(a => ({ ...a, sitio: s['@name'] })));
  const cuantas = codigo => alertas.filter(a => a.riskcode === codigo).length;
  filas.push(['Ataque (ZAP)', cuantas('3') ? 'Falla' : 'Pasa', `${cuantas('3')} de riesgo alto, ${cuantas('2')} medio, ${cuantas('1')} bajo, ${cuantas('0')} informativas`]);
  for (const a of alertas) if (a.riskcode !== '0') detalle.push(['Ataque', a.riskdesc, a.name, a.sitio]);
}

const tabla = (titulos, cuerpo) => [titulos, titulos.map(() => '---'), ...cuerpo].map(f => `| ${f.map(celda).join(' | ')} |`).join('\n');
const texto = `## Laboratorio de calidad y seguridad\n\n${filas.length ? tabla(['Revisión', 'Resultado', 'Detalle'], filas) : 'Todavía no hay informes.'}\n`
  + (detalle.length ? `\n### Hallazgos\n\n${tabla(['Revisión', 'Nivel', 'Hallazgo', 'Dónde'], detalle)}\n` : '');
writeFileSync(new URL('resumen.md', carpeta), texto);
if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, texto);
console.log(texto);

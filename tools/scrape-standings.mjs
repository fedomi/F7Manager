// Descarga la clasificación pública de la Liga Diario y la guarda en data/clasificacion.json.
// Uso: cd tools && npm install && npx playwright install chromium && node scrape-standings.mjs
// Lee la página como un navegador normal (no usa su API interna) y valida los datos antes de guardar.
import { chromium } from 'playwright';
import { readFileSync, writeFileSync, existsSync, mkdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..');
const URL = 'https://ligasfutbolsiete.com/liga-diario-2026-2027/clasificacion';
const OUT = join(ROOT, 'data', 'clasificacion.json');
const EXTRACT = readFileSync(join(ROOT, 'app', 'src', 'main', 'assets', 'extract_standings.js'), 'utf8');

function madridDate() {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Europe/Madrid' }).format(new Date());
}

function validate(data) {
  const errors = [];
  if (!data.grupos?.length) errors.push('sin grupos');
  for (const g of data.grupos ?? []) {
    if (!g.grupo) errors.push('grupo sin nombre');
    if (!g.clasificacion.length) errors.push(`${g.grupo}: sin equipos`);
    for (const r of g.clasificacion) {
      const where = `${g.grupo} / ${r.equipo}`;
      if (!r.equipo) errors.push(`${where}: sin nombre`);
      if (r.puntos !== 3 * r.ganados + r.empatados) errors.push(`${where}: puntos`);
      if (r.jugados !== r.ganados + r.empatados + r.perdidos) errors.push(`${where}: jugados`);
      if (r.diferencia_goles !== r.goles_favor - r.goles_contra) errors.push(`${where}: diferencia de goles`);
    }
  }
  return errors;
}

const browser = await chromium.launch();
try {
  const page = await browser.newPage({ viewport: { width: 1280, height: 900 } });
  await page.goto(URL, { waitUntil: 'domcontentloaded', timeout: 60_000 });
  await page.waitForFunction(() => document.querySelectorAll('table tbody tr').length > 0, null, { timeout: 45_000 });
  await page.waitForTimeout(1500); // deja terminar de pintar todas las tablas
  const extracted = await page.evaluate(EXTRACT);

  const previous = existsSync(OUT) ? JSON.parse(readFileSync(OUT, 'utf8')) : {};
  const data = {
    liga: previous.liga ?? 'Liga Diario 2026-2027',
    torneo: extracted.torneo || previous.torneo || '',
    fuente: URL,
    fecha_consulta: madridDate(),
    leyenda_resultados: { V: 'victoria', E: 'empate', D: 'derrota' },
    grupos: extracted.grupos,
  };
  const errors = validate(data);
  if (errors.length) {
    console.error('Datos no válidos, no se guarda nada:\n- ' + errors.join('\n- '));
    process.exit(1);
  }
  mkdirSync(dirname(OUT), { recursive: true });
  writeFileSync(OUT, JSON.stringify(data, null, 2) + '\n', 'utf8');
  console.log(`OK: ${data.grupos.length} grupos, ${data.grupos.reduce((n, g) => n + g.clasificacion.length, 0)} equipos -> ${OUT}`);
} finally {
  await browser.close();
}

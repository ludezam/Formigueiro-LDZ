const MANIFEST = 'https://raw.githubusercontent.com/ludezam/Formigueiro-LDZ/main/content/manifest.json';
const PACK_PREFIX = 'https://raw.githubusercontent.com/ludezam/Formigueiro-LDZ/main/content/figures-v';
const STORAGE_KEY = 'formigueiro-web-content-v1';
const MAX_BYTES = 512000;

export function validatePack(pack) {
  if (!pack || !Number.isSafeInteger(pack.version) || pack.version < 1 || !Array.isArray(pack.figures)) return null;
  const figures = [], names = new Set();
  for (const f of pack.figures.slice(0, 100)) {
    if (!f || typeof f.name !== 'string' || !f.name.trim() || f.name.length > 60 ||
        !Array.isArray(f.rows) || f.rows.length < 4 || f.rows.length > 30 ||
        !f.rows.every(row => typeof row === 'string' && /^[.A-H]{1,30}$/.test(row)) ||
        Math.max(...f.rows.map(row => row.length)) < 4 ||
        new Set(f.rows.join('').replace(/[^A-H]/g, '')).size < 3 || names.has(f.name)) continue;
    names.add(f.name); figures.push({ name: f.name, rows: f.rows.slice() });
  }
  return figures.length ? { version: pack.version, figures } : null;
}
export function cachedPack(storage) {
  try { return validatePack(JSON.parse(storage.getItem(STORAGE_KEY))); } catch { return null; }
}
async function readJson(url, fetcher, signal) {
  const response = await fetcher(url, { cache: 'no-cache', signal });
  if (!response.ok) throw new Error('Download indisponível');
  const body = await response.text();
  if (new TextEncoder().encode(body).length > MAX_BYTES) throw new Error('Pacote muito grande');
  return JSON.parse(body);
}
export async function checkPack(storage, fetcher = globalThis.fetch) {
  const current = cachedPack(storage);
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 10000);
  try {
    const manifest = await readJson(MANIFEST, fetcher, controller.signal);
    if (!Number.isSafeInteger(manifest.version) || manifest.version <= (current?.version || 0) ||
        manifest.url !== PACK_PREFIX + manifest.version + '.json') return null;
    const pack = validatePack(await readJson(manifest.url, fetcher, controller.signal));
    if (!pack || pack.version !== manifest.version) return null;
    try { storage.setItem(STORAGE_KEY, JSON.stringify(pack)); } catch { /* still usable this session */ }
    return pack;
  } catch { return null; }
  finally { clearTimeout(timer); }
}

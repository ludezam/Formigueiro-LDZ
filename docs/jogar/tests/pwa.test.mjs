import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile, access } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import vm from 'node:vm';

const root = new URL('../', import.meta.url);
const source = await readFile(new URL('sw.js', root), 'utf8');
function worker() {
  const handlers = {};
  const context = vm.createContext({
    self: { addEventListener: (name, handler) => { handlers[name] = handler; } },
    URL, Response,
    caches: { open: async () => ({ match: async () => new Response(new Uint8Array([0, 1, 2, 3, 4])) }) },
    fetch: async () => new Response('network')
  });
  vm.runInContext(source, context);
  return { context, handlers };
}
test('arquivos do cache offline existem', async () => {
  const { context } = worker();
  const files = vm.runInContext('FILES', context);
  for (const file of files) {
    const url = new URL(file, root);
    if (url.href === root.href) continue;
    url.search = '';
    await access(fileURLToPath(url));
  }
});
test('áudio offline aceita intervalos e rejeita intervalos inválidos', async () => {
  const { context } = worker();
  const request = range => ({ url: 'https://example.com/audio.wav', headers: new Headers({ range }) });
  const response = await context.cachedResponse(request('bytes=1-3'));
  assert.equal(response.status, 206);
  assert.equal(response.headers.get('content-range'), 'bytes 1-3/5');
  assert.deepEqual([...new Uint8Array(await response.arrayBuffer())], [1, 2, 3]);
  assert.equal((await context.cachedResponse(request('bytes=9-'))).status, 416);
});
test('manifesto usa caminhos relativos e ícones instaláveis', async () => {
  const manifest = JSON.parse(await readFile(new URL('manifest.webmanifest', root), 'utf8'));
  assert.equal(manifest.scope, './');
  assert.equal(manifest.display, 'standalone');
  for (const size of ['192x192', '512x512']) {
    const icon = manifest.icons.find(item => item.sizes === size && item.purpose === 'any');
    assert.ok(icon);
    await access(fileURLToPath(new URL(icon.src, root)));
  }
});

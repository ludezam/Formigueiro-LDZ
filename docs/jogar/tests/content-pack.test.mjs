import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { validatePack, cachedPack, checkPack } from '../content-pack.js';
import { GameEngine } from '../game-engine.js';

const pack = JSON.parse(await readFile(new URL('../../../content/figures-v2.json', import.meta.url), 'utf8'));
function storage() {
  const map = new Map();
  return { getItem: k => map.get(k) ?? null, setItem: (k,v) => map.set(k,v), removeItem: k => map.delete(k) };
}
test('pacote atende aos limites dos APKs e do PWA', () => {
  assert.equal(validatePack(pack).figures.length, 13);
  assert.ok(new TextEncoder().encode(JSON.stringify(pack)).length < 512000);
  for (const f of pack.figures) {
    assert.ok(f.rows.length >= 4 && f.rows.length <= 30);
    assert.ok(f.rows.every(row => /^[.A-H]{1,30}$/.test(row)));
  }
});
test('atualiza uma vez, guarda offline e ignora falhas ou URLs externas', async () => {
  const s = storage(), url = 'https://raw.githubusercontent.com/ludezam/Formigueiro-LDZ/main/content/figures-v2.json';
  const fetcher = async address => ({ok:true, text:async()=>JSON.stringify(address.endsWith('manifest.json') ? {version:2,url} : pack)});
  assert.equal((await checkPack(s,fetcher)).version,2);
  assert.equal(cachedPack(s).version,2);
  assert.equal(await checkPack(s,fetcher),null);
  assert.equal(await checkPack(s,async()=>{throw Error('offline');}),null);
  assert.equal(cachedPack(s).version,2);
  const malicious = async()=>({ok:true,text:async()=>JSON.stringify({version:3,url:'https://example.com/figures.json'})});
  assert.equal(await checkPack(s,malicious),null);
});
test('figuras baixadas entram no catálogo sem duplicar nomes', () => {
  const engine = new GameEngine({storage:storage(),random:()=>0.5});
  engine.newRun();
  engine.setFigures(pack.figures);
  const names = engine.figures.map(f=>f.name);
  assert.equal(new Set(names).size,names.length);
  for (const f of pack.figures) assert.ok(names.includes(f.name));
  assert.ok(engine._bag.some(name=>pack.figures.some(f=>f.name===name)));
});
test('cada novo mosaico gera uma fila solucionável', () => {
  const engine = new GameEngine({storage:storage(),random:()=>0.37});
  engine.setFigures(pack.figures);
  for (const figure of pack.figures) {
    engine.newRun();
    engine._bag=[figure.name];
    engine._startFigure();
    assert.equal(engine.state.figureName,figure.name);
    let steps=0, col=0;
    while(engine.state.cleaned<1 && steps++<30000) {
      assert.notEqual(engine.state.phase,'gameover',figure.name);
      if(!engine.state.slots.some(Boolean) && !engine.state.ants.length) {
        for(let i=0;i<3;i++) if(engine.chooseOption((col+i)%3)) { col=(col+i+1)%3; break; }
      }
      engine.update(250);
    }
    assert.equal(engine.state.cleaned,1,figure.name);
  }
});

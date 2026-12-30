import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { validatePack } from '../content-pack.js';
import { GameEngine } from '../game-engine.js';

const pack = JSON.parse(await readFile(new URL('../../../content/figures-v3.json', import.meta.url), 'utf8'));

function connectedCells(rows) {
  const cells = new Set();
  rows.forEach((row, y) => [...row].forEach((c, x) => { if (c !== '.') cells.add(`${x},${y}`); }));
  const visited = new Set(), todo = cells.size ? [cells.values().next().value] : [];
  while (todo.length) {
    const key = todo.pop();
    if (visited.has(key) || !cells.has(key)) continue;
    visited.add(key);
    const [x, y] = key.split(',').map(Number);
    todo.push(`${x-1},${y}`, `${x+1},${y}`, `${x},${y-1}`, `${x},${y+1}`);
  }
  return [visited.size, cells.size];
}

test('arte v3 é válida, compacta e conectada por lados', () => {
  assert.equal(pack.version, 3);
  assert.equal(validatePack(pack)?.figures.length, pack.figures.length);
  assert.ok(pack.figures.length >= 10);
  assert.ok(new TextEncoder().encode(JSON.stringify(pack)).length < 512000);
  for (const figure of pack.figures) {
    const [connected, total] = connectedCells(figure.rows);
    assert.equal(connected, total, figure.name);
  }
});

test('todas as figuras v3 geram partidas solucionáveis no motor web', () => {
  const storage = { getItem: () => null, setItem: () => {}, removeItem: () => {} };
  const engine = new GameEngine({ storage, random: () => 0.37 });
  engine.setFigures(pack.figures);
  for (const figure of pack.figures) {
    engine.newRun();
    engine._bag = [figure.name];
    engine._startFigure();
    assert.equal(engine.state.figureName, figure.name);
    let steps = 0, col = 0;
    while (engine.state.cleaned < 1 && steps++ < 30000) {
      assert.notEqual(engine.state.phase, 'gameover', figure.name);
      if (!engine.state.slots.some(Boolean) && !engine.state.ants.length) {
        for (let i = 0; i < 3; i++) {
          if (engine.chooseOption((col + i) % 3)) { col = (col + i + 1) % 3; break; }
        }
      }
      engine.update(250);
    }
    assert.equal(engine.state.cleaned, 1, figure.name);
  }
});

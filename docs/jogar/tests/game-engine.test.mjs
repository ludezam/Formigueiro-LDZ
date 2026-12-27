import test from 'node:test';
import assert from 'node:assert/strict';
import { GameEngine, BLACK_COLOR, FIGURES } from '../game-engine.js';

function makeEngine(seed = 1) {
  let n = seed;
  const values = new Map();
  const storage = {
    getItem: k => values.get(k) ?? null,
    setItem: (k,v) => values.set(k,v),
    removeItem: k => values.delete(k)
  };
  const random = () => ((n = (Math.imul(n, 1664525) + 1013904223) >>> 0) / 4294967296);
  return {engine: new GameEngine({storage,random}), storage};
}

test('só a primeira linha pode ser escolhida e as colunas sobem', () => {
  const {engine:e}=makeEngine();
  e.newRun();
  const next=e.state.options[3];
  assert.equal(e.chooseOption(3),false);
  assert.equal(e.chooseOption(0),true);
  assert.equal(e.state.options[0],next);
  assert.ok(e.state.slots[0]);
  assert.equal(e.state.slots.length,5);
  e.chooseOption(1); e.chooseOption(2); e.chooseOption(0); e.chooseOption(1);
  assert.equal(e.state.speed,2);
});

test('rotas usam somente células livres e passos ortogonais', () => {
  const {engine:e}=makeEngine(22);
  e.newRun();
  for(let i=0;i<3;i++) e.chooseOption(i);
  let seen=0;
  for(let i=0;i<150;i++) {
    e.update(16);
    for(const ant of e.state.ants) {
      if(ant.stage!=='out') continue;
      seen++;
      for(let j=0;j<ant.route.length;j++) {
        const {x,y}=ant.route[j], r=Math.floor(y), c=Math.floor(x);
        assert.ok((e.state.board[r]?.[c] ?? -1)<0);
        if(j) {
          const prev=ant.route[j-1];
          assert.equal(Math.abs(x-prev.x)+Math.abs(y-prev.y),1);
        }
      }
    }
  }
  assert.ok(seen>0);
});

test('salva, restaura e identifica derrota', () => {
  const {engine:e,storage}=makeEngine(5);
  e.newRun(); e.chooseOption(0);
  const copy=new GameEngine({storage});
  assert.equal(copy.resumeRun(),true);
  assert.equal(copy.state.figureName,e.state.figureName);
  assert.deepEqual(copy.state.slots,e.state.slots);
  const absent=Array.from({length:9},(_,i)=>i).find(c=>copy._find(c)<0);
  assert.notEqual(absent,undefined);
  copy.state.slots=Array.from({length:5},()=>({color:absent,total:1,remaining:1}));
  copy.update(16);
  assert.equal(copy.state.phase,'gameover');
  assert.equal(copy.hasCurrentRun(),false);
});

test('sequência segura completa figuras sem repetição e cria marco 10', () => {
  const {engine:e,storage}=makeEngine(1234);
  e.newRun();
  const names=[];
  let nextCol=0, iterations=0;
  while(e.state.cleaned<10 && iterations++<100000) {
    if(e.state.phase==='celebrate') {
      e.update(250);
      continue;
    }
    assert.equal(e.state.phase,'playing');
    if(!e.state.slots.some(Boolean) && !e.state.ants.length) {
      if(!names.length || names[names.length-1]!==e.state.figureName) {
        names.push(e.state.figureName);
        nextCol=0;
      }
      for(let k=0;k<3;k++) {
        const col=(nextCol+k)%3;
        if(e.chooseOption(col)) { nextCol=(col+1)%3; break; }
      }
    }
    e.update(250);
  }
  assert.ok(iterations<100000,'a sequência deve terminar');
  assert.equal(e.state.cleaned,10);
  assert.equal(new Set(names.slice(0,FIGURES.length)).size,FIGURES.length);
  assert.equal(e.state.checkpoint,10);
  const restored=new GameEngine({storage});
  assert.equal(restored.resumeCheckpoint(),true);
  assert.equal(restored.state.cleaned,10);
  assert.equal(restored.state.phase,'playing');
});

test('sequência planejada termina com cinco grupos simultâneos', () => {
  for(let seed=1;seed<=10;seed++) {
    const {engine:e}=makeEngine(seed);
    e.newRun();
    let col=0, peak=0, steps=0;
    while(e.state.cleaned<1 && steps++<20000) {
      assert.notEqual(e.state.phase,'gameover', 'derrota na sequência da fila');
      if(e.state.phase==='playing' && e.state.slots.some(g=>!g)) {
        for(let k=0;k<3;k++) {
          const candidate=(col+k)%3;
          if(e.chooseOption(candidate)) { col=(candidate+1)%3; break; }
        }
      }
      peak=Math.max(peak,e.state.slots.filter(Boolean).length);
      e.update(100);
    }
    assert.equal(e.state.cleaned,1,'a figura deve terminar');
    assert.equal(peak,5,'os cinco espaços devem ser usados simultaneamente');
  }
});

import { GameEngine, COLORS, BLACK_COLOR } from './game-engine.js?v=0263';
import { GameRenderer } from './renderer.js?v=0263';
import { cachedPack, checkPack } from './content-pack.js?v=0263';

const $ = id => document.getElementById(id);
const engine = new GameEngine();
let contentStorage = null;
try { contentStorage = localStorage; } catch { /* armazenamento indisponível */ }
const savedPack = cachedPack(contentStorage);
if (savedPack) engine.setFigures(savedPack.figures);
async function refreshFigures() {
  if (!navigator.onLine || !contentStorage) return;
  const pack = await checkPack(contentStorage);
  if (!pack) return;
  engine.setFigures(pack.figures);
  const notice = document.getElementById('pack-notice');
  notice.textContent = 'Novos mosaicos disponíveis nas próximas fases.';
  notice.hidden = false;
  setTimeout(() => { notice.hidden = true; }, 8000);
}
window.addEventListener('online', refreshFigures);
const optionButtons = [], slotElements = [];
const colorNames = ['rosa', 'ciano', 'lima', 'laranja', 'roxo', 'amarelo', 'verde', 'azul', 'preto'];
const shapeNames = ['círculo', 'triângulo', 'quadrado', 'losango', 'estrela', 'hexágono', 'folha', 'onda', 'contorno'];
const shapes = [
  '<circle cx="50" cy="50" r="36"/>',
  '<path d="M50 9 92 83H8Z"/>',
  '<rect x="18" y="18" width="64" height="64" rx="9"/>',
  '<path d="M50 7 93 50 50 93 7 50Z"/>',
  '<path d="m50 6 11 30 32 1-25 20 9 31-27-19-27 19 9-31L7 37l32-1Z"/>',
  '<path d="M29 13h42l22 37-22 37H29L7 50Z"/>',
  '<path d="M50 6Q103 45 50 94  -3 45 50 6Z"/>',
  '<path d="M9 58Q31 16 52 50T91 42" fill="none" stroke="currentColor" stroke-width="14" stroke-linecap="round"/>',
  '<circle cx="50" cy="50" r="39"/>'
];
const antMark = '<g transform="translate(27 2) scale(.46)" fill="#f8e6d1" stroke="#f8e6d1" stroke-width="3" stroke-linecap="round"><ellipse cx="32" cy="52" rx="9" ry="7"/><circle cx="48" cy="50" r="5"/><circle cx="63" cy="47" r="8"/><path d="m42 47-7-9m10 15-9 9m18-16 1-11m-1 19 4 10m10-24 8-8m-6 14 9 5" fill="none"/></g>';
function badge(group) {
  if (!group || !COLORS[group.color]) return '';
  const color = group.color;
  return '<span class="badge' + (color === BLACK_COLOR ? ' black-badge' : '') + '" aria-hidden="true"><svg viewBox="0 0 100 100" style="color:' +
    COLORS[color][0] + '" fill="currentColor"><g transform="translate(0 4)" style="color:' +
    COLORS[color][1] + '">' + shapes[color] + '</g>' + shapes[color] + (color === BLACK_COLOR ? antMark : '') +
    '</svg><span class="number">' + group.remaining + '</span></span>';
}
function groupLabel(group) {
  return group ? 'Grupo ' + colorNames[group.color] + ', ' + shapeNames[group.color] + ', ' + group.remaining + (group.remaining === 1 ? ' formiga' : ' formigas') : 'Espaço vazio';
}
function announce(message) { $('status').textContent = message; }
for (let i = 0; i < 5; i++) {
  const el = document.createElement('div');
  el.className = 'slot'; el.setAttribute('role', 'img');
  $('slots').append(el); slotElements.push(el);
}
for (let i = 0; i < 9; i++) {
  const el = document.createElement('button');
  el.type = 'button'; el.className = 'option' + (i >= 3 ? ' preview' : '');
  if (i < 3) el.addEventListener('click', () => select(i));
  else el.disabled = true;
  $('options').append(el); optionButtons.push(el);
}

function readPref(key, fallback) {
  try { const v = localStorage.getItem(key); return v === null ? fallback : v === 'true'; }
  catch { return fallback; }
}
function writePref(key, value) { try { localStorage.setItem(key, String(value)); } catch { /* storage unavailable */ } }
class GameAudio {
  constructor() {
    this.musicOn = readPref('formigueiro-web-music', false);
    this.effectsOn = readPref('formigueiro-web-effects', true);
    this.music = null; this.win = null; this.winning = false; this.paused = false;
    this.last = {}; this.effects = new Map();
  }
  make(name, volume) {
    const a = new Audio('./assets/formigueiro_' + name + '.wav');
    a.volume = volume; a.preload = 'auto'; return a;
  }
  play(a) { if (a) { const p = a.play(); if (p?.catch) p.catch(() => {}); } }
  syncMusic() {
    if (this.musicOn && !this.paused && !this.winning && !document.hidden) {
      if (!this.music) { this.music = this.make('music_wood', .5); this.music.loop = true; }
      this.play(this.music);
    } else this.music?.pause();
  }
  event(name) {
    if (this.paused || document.hidden) return;
    if (name === 'win') {
      if (!this.musicOn && !this.effectsOn) return;
      this.music?.pause();
      if (!this.win) {
        this.win = this.make('win_party', .62);
        this.win.addEventListener('ended', () => { this.winning = false; this.syncMusic(); });
        this.win.addEventListener('error', () => { this.winning = false; this.syncMusic(); });
      }
      this.winning = true; this.win.currentTime = 0; this.play(this.win); return;
    }
    if (!this.effectsOn) return;
    const names = {step:'ant_steps', block:'block_pick', group:'group_done', lose:'lose_soft'};
    if (!names[name]) return;
    const now = performance.now(), minimum = name === 'step' ? 300 : name === 'block' ? 100 : 0;
    if (now - (this.last[name] ?? -Infinity) < minimum) return;
    this.last[name] = now;
    if (!this.effects.has(name)) this.effects.set(name, this.make(names[name], .62));
    const a = this.effects.get(name); a.currentTime = 0; this.play(a);
  }
  setPaused(value) {
    this.paused = value;
    if (value) {
      this.music?.pause();
      if (this.winning) { this.win?.pause(); this.winning = false; }
    }
    this.syncMusic();
  }
}
const sound = new GameAudio();
function updateAudioButtons() {
  $('music-toggle').textContent = sound.musicOn ? 'Música ligada' : 'Música desligada';
  $('music-toggle').setAttribute('aria-pressed', String(sound.musicOn));
  $('effects-toggle').textContent = sound.effectsOn ? 'Efeitos ligados' : 'Efeitos desligados';
  $('effects-toggle').setAttribute('aria-pressed', String(sound.effectsOn));
}
$('music-toggle').addEventListener('click', () => {
  sound.musicOn = !sound.musicOn; writePref('formigueiro-web-music', sound.musicOn);
  if (!sound.musicOn && sound.winning) { sound.win?.pause(); sound.winning = false; }
  sound.syncMusic(); updateAudioButtons();
});
$('effects-toggle').addEventListener('click', () => {
  sound.effectsOn = !sound.effectsOn; writePref('formigueiro-web-effects', sound.effectsOn); updateAudioButtons();
});
updateAudioButtons();
document.addEventListener('pointerdown', () => { if (sound.musicOn) sound.syncMusic(); }, { once: true });
document.addEventListener('keydown', () => { if (sound.musicOn) sound.syncMusic(); }, { once: true });

const renderer = new GameRenderer($('board'), $('travel'), $('playfield'), slotElements);
let paused = false, panelType = '', hudSignature = '', lastPhase = '', lastTime = 0, celebrationStart = 0;
const panel = $('panel');
function setPaused(value) {
  paused = value; lastTime = 0; sound.setPaused(value);
  if (value) engine.save();
}
function select(col) {
  if (paused) return;
  const group = engine.state.options[col];
  if (engine.chooseOption(col)) {
    sound.event('step'); announce(groupLabel(group) + ' enviado para um espaço.');
    updateHud();
  }
}
function updateHud() {
  const s = engine.state;
  const signature = JSON.stringify([s.figureName, s.cleaned, s.best, s.checkpoint, s.speed, s.options, s.slots, s.phase]);
  if (signature === hudSignature) return;
  hudSignature = signature;
  $('figure-name').textContent = s.figureName || 'Formigueiro';
  $('mosaic-number').textContent = 'Mosaico ' + (s.cleaned + 1);
  $('board').setAttribute('aria-label', 'Mosaico ' + (s.figureName || 'atual') + ' de blocos coloridos e contorno preto');
  $('speed-badge').hidden = s.speed !== 2;
  const occupied = s.slots.filter(Boolean).length;
  $('slot-count').textContent = occupied + ' / 5';
  for (let i = 0; i < 5; i++) {
    const el = slotElements[i], group = s.slots[i], key = JSON.stringify(group);
    if (el.dataset.key === key) continue;
    el.dataset.key = key; el.classList.toggle('occupied', !!group);
    el.innerHTML = badge(group); el.setAttribute('aria-label', 'Espaço ' + (i + 1) + ', ' + groupLabel(group));
  }
  for (let i = 0; i < 9; i++) {
    const el = optionButtons[i], group = s.options[i], key = JSON.stringify(group);
    if (el.dataset.key !== key) { el.dataset.key = key; el.innerHTML = badge(group); }
    el.classList.toggle('available', i < 3 && !!group && occupied < 5);
    el.disabled = i >= 3 || !group || occupied >= 5 || s.phase !== 'playing';
    el.setAttribute('aria-label', (i < 3 ? 'Escolher ' : 'Próximo grupo, ') + groupLabel(group));
  }
  $('best').textContent = 'Recorde ' + s.best;
  $('checkpoint').textContent = s.checkpoint ? 'Marco ' + s.checkpoint : 'Sem marco';
  $('pause').disabled = s.phase === 'gameover';
}
function openPanel(type) {
  panelType = type; setPaused(true);
  const body = $('panel-body');
  if (type === 'help') {
    body.innerHTML = '<h2 id="panel-title">Como jogar</h2><img class="dialog-art" src="./assets/home-mascot.jpg?v=027" alt="">' +
      '<ul><li>Escolha um dos três grupos da primeira linha. Ele ocupa um dos cinco espaços.</li>' +
      '<li>As formigas retiram blocos da sua cor quando há um caminho livre pela borda. O contorno preto também precisa ser retirado.</li>' +
      '<li>Cor e símbolo identificam cada grupo. As linhas de baixo sobem conforme você joga.</li>' +
      '<li>Evite lotar os cinco espaços sem uma cor disponível. A cada 10 mosaicos, um marco é salvo neste navegador.</li></ul>' +
      '<div class="dialog-actions"><button class="primary-button" data-action="close">Voltar ao jogo</button></div>';
  } else if (type === 'pause') {
    body.innerHTML = '<h2 id="panel-title">Partida pausada</h2><p>Seu progresso está salvo neste navegador.</p>' +
      '<div class="dialog-actions"><button class="primary-button" data-action="close">Continuar</button>' +
      '<button class="secondary-button" data-action="confirm">Nova sequência</button></div>';
  } else if (type === 'confirm') {
    body.innerHTML = '<h2 id="panel-title">Começar uma nova sequência?</h2><p>A partida atual e seu marco serão apagados deste navegador.</p>' +
      '<div class="dialog-actions"><button class="primary-button" data-action="new">Começar nova sequência</button>' +
      '<button class="secondary-button" data-action="' + (engine.state.phase === 'gameover' ? 'gameover' : 'pause') + '">Cancelar</button></div>';
  } else if (type === 'gameover') {
    body.innerHTML = '<h2 id="panel-title">Poxa, ficamos com fome por sua causa...</h2><p>Você limpou ' +
      engine.state.cleaned + ' mosaicos nesta sequência.</p><div class="dialog-actions">' +
      (engine.hasCheckpoint() ? '<button class="primary-button" data-action="checkpoint">Voltar ao marco</button>' : '') +
      '<button class="secondary-button" data-action="confirm">Nova sequência</button></div>';
  }
  $('close-panel').hidden = type === 'gameover';
  if (!panel.open) panel.showModal();
  body.querySelector('button')?.focus();
}
function closePanel() {
  if (panelType === 'gameover') return;
  if (engine.state.phase === 'gameover') { openPanel('gameover'); return; }
  panel.close(); panelType = ''; setPaused(false);
}
$('help').addEventListener('click', () => openPanel('help'));
$('pause').addEventListener('click', () => openPanel('pause'));
$('close-panel').addEventListener('click', closePanel);
panel.addEventListener('cancel', event => { event.preventDefault(); closePanel(); });
$('panel-body').addEventListener('click', event => {
  const action = event.target.closest('[data-action]')?.dataset.action;
  if (!action) return;
  if (action === 'close') closePanel();
  else if (action === 'pause' || action === 'confirm' || action === 'gameover') openPanel(action);
  else if (action === 'new' || action === 'checkpoint') {
    if (action === 'new') engine.newRun();
    else if (!engine.resumeCheckpoint()) engine.newRun();
    panelType = ''; panel.close(); setPaused(false);
    renderer.dirty = true; hudSignature = ''; lastPhase = engine.state.phase; updateHud();
  }
});
document.addEventListener('keydown', event => {
  if (panel.open || event.altKey || event.ctrlKey || event.metaKey) return;
  if (event.key === '1' || event.key === '2' || event.key === '3') {
    event.preventDefault(); select(Number(event.key) - 1); return;
  }
  const index = optionButtons.indexOf(document.activeElement);
  if (index >= 0 && index < 3 && (event.key === 'ArrowLeft' || event.key === 'ArrowRight')) {
    event.preventDefault();
    const direction = event.key === 'ArrowRight' ? 1 : -1;
    for (let n = 1; n <= 3; n++) {
      const next = (index + direction * n + 3) % 3;
      if (!optionButtons[next].disabled) { optionButtons[next].focus(); break; }
    }
  }
});
document.addEventListener('visibilitychange', () => {
  lastTime = 0;
  if (document.hidden) { engine.save(); sound.music?.pause(); }
  else if (!paused) sound.syncMusic();
});
window.addEventListener('pagehide', () => engine.save());

if (!engine.hasSavedRun() || !engine.resumeRun()) engine.newRun();
updateHud();
refreshFigures();
function frame(time) {
  const dt = lastTime ? Math.min(80, Math.max(0, time - lastTime)) : 0;
  lastTime = time;
  if (!paused && !document.hidden) engine.update(dt);
  const events = engine.drainEvents();
  for (const event of events) {
    if (event === 'block' || event === 'win') renderer.dirty = true;
    sound.event(event);
  }
  const phase = engine.state.phase;
  if (phase !== lastPhase) {
    if (phase === 'celebrate') { celebrationStart = time; announce('Mosaico limpo!'); }
    if (phase === 'gameover') { announce('Partida encerrada.'); openPanel('gameover'); }
    lastPhase = phase;
  }
  $('celebration').hidden = phase !== 'celebrate';
  renderer.drawBoard(engine.state);
  renderer.drawMotion(engine.state, phase === 'celebrate' ? time - celebrationStart : time);
  updateHud();
  requestAnimationFrame(frame);
}
requestAnimationFrame(frame);

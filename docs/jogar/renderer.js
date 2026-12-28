import { COLORS, BLACK_COLOR } from './game-engine.js?v=0263';

const clamp = (n, a, b) => Math.max(a, Math.min(b, n));
const distance = (a, b) => Math.hypot(b.x - a.x, b.y - a.y);
function rounded(ctx, x, y, w, h, radius) {
  const r = Math.min(radius, w / 2, h / 2);
  ctx.moveTo(x + r, y); ctx.arcTo(x + w, y, x + w, y + h, r);
  ctx.arcTo(x + w, y + h, x, y + h, r);
  ctx.arcTo(x, y + h, x, y, r); ctx.arcTo(x, y, x + w, y, r); ctx.closePath();
}

function symbol(ctx, color, x, y, radius, ink) {
  ctx.save();
  ctx.translate(x, y);
  ctx.scale(radius, radius);
  ctx.fillStyle = ink;
  ctx.strokeStyle = ink;
  ctx.lineWidth = .18;
  ctx.lineJoin = 'round';
  ctx.lineCap = 'round';
  ctx.beginPath();
  if (color === 0) ctx.arc(0, 0, .72, 0, Math.PI * 2);
  else if (color === 1) { ctx.moveTo(0, -1); ctx.lineTo(1, .75); ctx.lineTo(-1, .75); ctx.closePath(); }
  else if (color === 2) { rounded(ctx, -.75, -.75, 1.5, 1.5, .15); }
  else if (color === 3) { ctx.moveTo(0, -1); ctx.lineTo(1, 0); ctx.lineTo(0, 1); ctx.lineTo(-1, 0); ctx.closePath(); }
  else if (color === 4 || color === 5) {
    const points = color === 4 ? 10 : 6;
    for (let i = 0; i < points; i++) {
      const a = -Math.PI / 2 + i * Math.PI * 2 / points;
      const r = color === 4 && i % 2 ? .45 : .94;
      const px = Math.cos(a) * r, py = Math.sin(a) * r;
      if (i === 0) ctx.moveTo(px, py); else ctx.lineTo(px, py);
    }
    ctx.closePath();
  } else if (color === 6) {
    ctx.moveTo(0, -1); ctx.quadraticCurveTo(1.35, -.1, 0, 1);
    ctx.quadraticCurveTo(-1.35, -.1, 0, -1); ctx.closePath();
  } else if (color === 7) {
    ctx.moveTo(-.9, .2); ctx.bezierCurveTo(-.3, -1, .35, 1, .9, -.2);
    ctx.stroke(); ctx.restore(); return;
  } else {
    ctx.arc(0, 0, .8, 0, Math.PI * 2);
  }
  ctx.fill();
  ctx.restore();
}

function ant(ctx, x, y, size, color, angle, time, reduced) {
  ctx.save();
  ctx.translate(x, y);
  ctx.rotate(angle);
  ctx.scale(size, size);
  ctx.lineCap = 'round';
  ctx.lineJoin = 'round';
  ctx.strokeStyle = '#173a45';
  ctx.lineWidth = .055;
  const swing = reduced ? 0 : Math.sin(time / 75) * .12;
  ctx.beginPath();
  for (let i = 0; i < 3; i++) {
    const xx = -.24 + i * .22, d = i % 2 ? swing : -swing;
    ctx.moveTo(xx, 0); ctx.lineTo(xx - .15, -.25 - d); ctx.lineTo(xx - .27, -.40 - d);
    ctx.moveTo(xx, 0); ctx.lineTo(xx - .15, .25 + d); ctx.lineTo(xx - .27, .40 + d);
  }
  ctx.moveTo(.34, -.08); ctx.quadraticCurveTo(.43, -.34, .62, -.37);
  ctx.moveTo(.34, .08); ctx.quadraticCurveTo(.43, .34, .62, .37);
  ctx.stroke();
  for (const [xx, r] of [[-.30, .25], [0, .17], [.29, .24]]) {
    ctx.beginPath(); ctx.arc(xx, 0, r, 0, Math.PI * 2);
    ctx.fillStyle = '#173a45'; ctx.fill();
    ctx.beginPath(); ctx.arc(xx, 0, r * .82, 0, Math.PI * 2);
    ctx.fillStyle = color === BLACK_COLOR ? '#202b30' : COLORS[color][0]; ctx.fill();
  }
  ctx.beginPath(); ctx.arc(.36, -.07, .055, 0, Math.PI * 2); ctx.fillStyle = '#fff5e5'; ctx.fill();
  ctx.beginPath(); ctx.arc(.38, -.07, .025, 0, Math.PI * 2); ctx.fillStyle = '#173a45'; ctx.fill();
  ctx.restore();
}

function perimeterDistance(rect, p) {
  const { l, t, r, b } = rect, w = r - l, h = b - t;
  const d = [Math.abs(p.y - t), Math.abs(p.x - r), Math.abs(p.y - b), Math.abs(p.x - l)];
  const side = d.indexOf(Math.min(...d));
  if (side === 0) return clamp(p.x - l, 0, w);
  if (side === 1) return w + clamp(p.y - t, 0, h);
  if (side === 2) return w + h + clamp(r - p.x, 0, w);
  return 2 * w + h + clamp(b - p.y, 0, h);
}
function perimeterPoint(rect, d) {
  const { l, t, r, b } = rect, w = r - l, h = b - t, total = 2 * (w + h);
  d = ((d % total) + total) % total;
  if (d <= w) return { x: l + d, y: t };
  d -= w;
  if (d <= h) return { x: r, y: t + d };
  d -= h;
  if (d <= w) return { x: r - d, y: b };
  return { x: l, y: b - (d - w) };
}
function perimeterPath(rect, from, to) {
  const w = rect.r - rect.l, h = rect.b - rect.t, total = 2 * (w + h);
  const a = perimeterDistance(rect, from), z = perimeterDistance(rect, to);
  let delta = ((z - a) % total + total) % total;
  if (delta > total / 2) delta -= total;
  const corners = [0, w, w + h, 2 * w + h];
  const crossed = [];
  for (const corner of corners) for (const shift of [-total, 0, total]) {
    const d = corner + shift;
    if ((delta > 0 && d > a && d < a + delta) || (delta < 0 && d < a && d > a + delta)) crossed.push(d);
  }
  crossed.sort((x, y) => delta > 0 ? x - y : y - x);
  return [perimeterPoint(rect, a), ...crossed.map(d => perimeterPoint(rect, d)), perimeterPoint(rect, z)];
}
function along(points, progress) {
  let total = 0;
  for (let i = 1; i < points.length; i++) total += distance(points[i - 1], points[i]);
  let remaining = clamp(progress, 0, 1) * total;
  for (let i = 1; i < points.length; i++) {
    const a = points[i - 1], b = points[i], len = distance(a, b);
    if (len < .01) continue;
    if (remaining <= len || i === points.length - 1) {
      const t = clamp(remaining / len, 0, 1);
      return { x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t, angle: Math.atan2(b.y - a.y, b.x - a.x) };
    }
    remaining -= len;
  }
  return { ...points[points.length - 1], angle: 0 };
}

export class GameRenderer {
  constructor(boardCanvas, travelCanvas, playfield, slots) {
    this.boardCanvas = boardCanvas;
    this.travelCanvas = travelCanvas;
    this.playfield = playfield;
    this.slots = slots;
    this.boardContext = boardCanvas.getContext('2d');
    this.travelContext = travelCanvas.getContext('2d');
    this.geometry = null;
    this.dirty = true;
    this.reduced = matchMedia('(prefers-reduced-motion: reduce)').matches;
    this.observer = new ResizeObserver(() => { this.dirty = true; this.geometry = null; });
    this.observer.observe(playfield);
    this.observer.observe(boardCanvas);
    this.lastBoard = null;
  }

  sizeCanvas(canvas, ctx) {
    const rect = canvas.getBoundingClientRect();
    const ratio = Math.min(2, window.devicePixelRatio || 1);
    const width = Math.max(1, Math.round(rect.width * ratio));
    const height = Math.max(1, Math.round(rect.height * ratio));
    if (canvas.width !== width || canvas.height !== height) {
      canvas.width = width; canvas.height = height;
    }
    ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
    return { width: rect.width, height: rect.height };
  }

  drawBoard(state) {
    const board = state.board;
    if (!board?.length || !board[0]?.length) return;
    const rect = this.boardCanvas.getBoundingClientRect();
    const rows = board.length, cols = board[0].length;
    if (!this.geometry || this.geometry.width !== rect.width || this.geometry.height !== rect.height ||
        this.geometry.rows !== rows || this.geometry.cols !== cols) {
      const cell = Math.max(1, Math.min((rect.width - 48) / (cols + 1), (rect.height - 48) / (rows + 1)));
      const x = (rect.width - cols * cell) / 2, y = (rect.height - rows * cell) / 2;
      this.geometry = { width: rect.width, height: rect.height, rows, cols, cell, x, y };
      this.dirty = true;
    }
    if (this.lastBoard !== board) { this.lastBoard = board; this.dirty = true; }
    if (!this.dirty) return;
    this.sizeCanvas(this.boardCanvas, this.boardContext);
    const ctx = this.boardContext, g = this.geometry, c = g.cell;
    ctx.clearRect(0, 0, g.width, g.height);
    for (let r = 0; r < rows; r++) for (let col = 0; col < cols; col++) {
      const color = board[r][col];
      if (color < 0) continue;
      const x = g.x + col * c, y = g.y + r * c, inset = Math.max(.7, c * .035);
      ctx.beginPath(); rounded(ctx, x + inset, y + inset, c - inset * 2, c - inset * 2, c * .11);
      ctx.fillStyle = COLORS[color][0]; ctx.fill();
      ctx.strokeStyle = '#30444555'; ctx.lineWidth = Math.max(.7, c * .018); ctx.stroke();
      symbol(ctx, color, x + c / 2, y + c / 2, c * .26, '#fff1dfdf');
    }
    ctx.beginPath();
    for (let i = 0; i < state.outline.length; i++) {
      if (!state.outline[i]) continue;
      const tile = Math.floor(i / 4), side = i % 4;
      const x = g.x + (tile % cols) * c, y = g.y + Math.floor(tile / cols) * c;
      if (side === 0) { ctx.moveTo(x, y); ctx.lineTo(x + c, y); }
      else if (side === 1) { ctx.moveTo(x + c, y); ctx.lineTo(x + c, y + c); }
      else if (side === 2) { ctx.moveTo(x + c, y + c); ctx.lineTo(x, y + c); }
      else { ctx.moveTo(x, y + c); ctx.lineTo(x, y); }
    }
    ctx.strokeStyle = '#171b1c'; ctx.lineWidth = Math.max(1.4, c * .045); ctx.stroke();
    const nx = g.x + (cols + .5) * c, ny = g.y + (rows + .5) * c;
    const n = Math.min(17, c * .43);
    ctx.beginPath(); ctx.moveTo(nx - n, ny + n * .25);
    ctx.quadraticCurveTo(nx, ny - n * .9, nx + n, ny + n * .25); ctx.closePath();
    ctx.fillStyle = '#b87743'; ctx.fill();
    ctx.beginPath(); ctx.ellipse(nx, ny + n * .12, n * .44, n * .22, 0, 0, Math.PI * 2);
    ctx.fillStyle = '#633c2c'; ctx.fill();
    this.dirty = false;
  }

  drawMotion(state, time) {
    const ctx = this.travelContext, size = this.sizeCanvas(this.travelCanvas, ctx);
    ctx.clearRect(0, 0, size.width, size.height);
    const g = this.geometry;
    if (g && state.phase === 'celebrate') {
      const field = this.playfield.getBoundingClientRect(), board = this.boardCanvas.getBoundingClientRect();
      const left = board.left - field.left, top = board.top - field.top;
      ctx.save(); ctx.beginPath(); ctx.rect(left, top, g.width, g.height); ctx.clip();
      for (let i = 0; i < 42; i++) {
        const x = left + ((i * 97 + (this.reduced ? 0 : time * .035 * (i % 3 + 1))) % g.width);
        const y = top + ((i * 61 + (this.reduced ? 0 : time * .075 * (i % 2 + 1))) % g.height);
        ctx.save(); ctx.translate(x, y); ctx.rotate(i * .7 + (this.reduced ? 0 : time / 500));
        ctx.fillStyle = COLORS[i % 8][0]; ctx.fillRect(-3, -2, 6, 4); ctx.restore();
      }
      for (let i = 0; i < 5; i++) {
        const x = left + g.width * (.22 + i * .14);
        const y = top + g.height * .83 + (this.reduced ? 0 : Math.sin(time / 150 + i) * 5);
        ant(ctx, x, y, Math.min(23, g.width / 18), i, 0, time + i * 80, this.reduced);
      }
      ctx.restore();
      return;
    }
    if (!g || !state.ants?.length) return;
    const field = this.playfield.getBoundingClientRect(), board = this.boardCanvas.getBoundingClientRect();
    const ox = board.left - field.left + g.x, oy = board.top - field.top + g.y, c = g.cell;
    const rect = { l: ox - .5 * c, t: oy - .5 * c, r: ox + (g.cols + .5) * c, b: oy + (g.rows + .5) * c };
    const nest = { x: rect.r, y: rect.b };
    const gridPoint = p => ({ x: ox + p.x * c, y: oy + p.y * c });
    for (const a of state.ants) {
      if (!a.route?.length) continue;
      const route = a.route.map(gridPoint);
      const base = g.rows * g.cols, edge = a.target - base;
      const tile = edge >= 0 ? Math.floor(edge / 4) : a.target;
      const col = tile % g.cols, row = Math.floor(tile / g.cols);
      let tx = col + .5, ty = row + .5;
      if (edge >= 0) {
        const side = edge % 4;
        if (side === 0) ty = row;
        if (side === 1) tx = col + 1;
        if (side === 2) ty = row + 1;
        if (side === 3) tx = col;
      }
      const target = gridPoint({ x: tx, y: ty });
      let points;
      if (a.stage === 'out') {
        const slot = this.slots[a.slot]?.getBoundingClientRect();
        if (!slot) continue;
        const start = { x: slot.left + slot.width / 2 - field.left, y: slot.top + slot.height / 2 - field.top };
        const desktop = start.x > rect.r;
        const anchor = desktop
          ? { x: rect.r, y: clamp(start.y, rect.t, rect.b) }
          : { x: clamp(start.x, rect.l, rect.r), y: rect.b };
        const bend = desktop ? { x: rect.r, y: start.y } : { x: start.x, y: rect.b };
        points = [start, bend, anchor, ...perimeterPath(rect, anchor, route[0]), ...route, target];
      } else {
        points = [target, ...route.slice().reverse(), ...perimeterPath(rect, route[0], nest), nest];
      }
      const p = along(points, a.progress);
      const size = Math.max(12, c * .49);
      ant(ctx, p.x, p.y, size, a.color, p.angle, time + a.target * 37, this.reduced);
      if (a.stage === 'home') {
        ctx.beginPath(); rounded(ctx, p.x + size * .16, p.y - size * .43, size * .30, size * .30, size * .05);
        ctx.fillStyle = COLORS[a.color][0]; ctx.fill(); ctx.strokeStyle = '#173a45'; ctx.lineWidth = 1; ctx.stroke();
      }
    }
  }
}

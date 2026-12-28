// Formigueiro LDZ — regras compartilhadas pela interface web.
export const SLOT_COUNT = 5, BLACK_COLOR = 8;

// Coordinates used by routes refer to cell centers in the padded grid.
const DR = [-1, 1, 0, 0], DC = [0, 0, -1, 1], SIDE = [0, 2, 3, 1];
const RUN = 'formigueiro-web-run-v1', CHECK = 'formigueiro-web-checkpoint-v1', BEST = 'formigueiro-web-best-v1';
const clone = value => JSON.parse(JSON.stringify(value));
const blank = () => ({phase:'home',board:[],outline:[],options:Array(9).fill(null),slots:Array(5).fill(null),ants:[],figureName:'',cleaned:0,best:0,checkpoint:0,speed:1});

export class GameEngine {
  constructor({storage, random = Math.random} = {}) {
    if (storage === undefined) {
      try { storage = globalThis.localStorage; } catch { storage = null; }
    }
    this.storage = storage || null;
    this.random = random;
    this.figures = FIGURES.slice();
    this.state = blank();
    this.state.best = Number(this._read(BEST)) || 0;
    const checkpoint = this._json(CHECK);
    this.state.checkpoint = checkpoint?.cleaned || 0;
    this._bag = [];
    this._queue = [];
    this._events = [];
    this._nextSearch = Array(5).fill(0);
    this._clock = 0;
    this._saveElapsed = 0;
    this._endRush = false;
    this._topo = null;
    this._celebration = 0;
  }

  _read(key) { try { return this.storage?.getItem(key) ?? null; } catch { return null; } }
  _write(key, value) { try { this.storage?.setItem(key, value); } catch { /* private browsing */ } }
  _remove(key) { try { this.storage?.removeItem(key); } catch { /* private browsing */ } }
  _json(key) { try { const value=this._read(key); return value ? JSON.parse(value) : null; } catch { return null; } }
  _event(name) { if (this._events.length < 100) this._events.push(name); }
  setFigures(figures) {
    const catalog = new Map(FIGURES.map(f => [f.name, f]));
    for (const figure of figures) if (!catalog.has(figure.name)) catalog.set(figure.name, figure);
    const previous = new Set(this.figures.map(f => f.name));
    if (this._bag.length) {
      for (const name of catalog.keys()) if (!previous.has(name) && name !== this.state.figureName) this._bag.push(name);
      this._shuffle(this._bag);
    }
    this.figures = [...catalog.values()];
  }
  drainEvents() { return this._events.splice(0); }
  hasSavedRun() { return !!this._read(RUN) || this.hasCheckpoint(); }
  hasCurrentRun() { return !!this._read(RUN); }
  hasCheckpoint() { return !!this._read(CHECK); }
  showHome() { if (this.state.phase === 'playing') this.save(); this.state.phase='home'; this.state.ants=[]; }

  newRun() {
    this._remove(RUN); this._remove(CHECK);
    this.state=blank();
    this.state.best=Number(this._read(BEST)) || 0;
    this._bag=[]; this._events=[]; this._endRush=false;
    this._startFigure();
    this.state.phase='playing';
    this.save();
    return true;
  }
  resumeRun() { return this._restore(this._json(RUN)) || this.resumeCheckpoint(); }
  resumeCheckpoint() { return this._restore(this._json(CHECK)); }
  _restore(snap) {
    if (!snap || !Array.isArray(snap.board) || !snap.board.length || !Array.isArray(snap.board[0]) ||
        !snap.board[0].length || snap.board.length>30 || snap.board[0].length>30 ||
        !snap.board.every(r=>Array.isArray(r)&&r.length===snap.board[0].length&&r.every(c=>Number.isInteger(c)&&c>=-1&&c<8)) ||
        !Array.isArray(snap.outline) || snap.outline.length!==snap.board.length*snap.board[0].length*4 ||
        !Array.isArray(snap.options) || snap.options.length!==9 || !Array.isArray(snap.slots) || snap.slots.length!==5 ||
        !Array.isArray(snap.queue) || !Array.isArray(snap.bag)) return false;
    this.state={...blank(),board:clone(snap.board),outline:snap.outline.map(Boolean),
      options:clone(snap.options),slots:clone(snap.slots),figureName:String(snap.figureName||''),
      cleaned:Math.max(0,Number(snap.cleaned)||0),best:Number(this._read(BEST))||0,
      checkpoint:this._json(CHECK)?.cleaned||0,phase:'playing'};
    this._queue=clone(snap.queue); this._bag=snap.bag.slice();
    this._clock=0; this._nextSearch=Array(5).fill(0); this._saveElapsed=0;
    this._endRush=!!snap.endRush; this._topo=null;
    this._speed(); this.save();
    return true;
  }
  save() {
    if (this.state.phase!=='playing' || !this.state.board.length) return;
    const s=this.state;
    this._write(RUN,JSON.stringify({board:s.board,outline:s.outline,options:s.options,slots:s.slots,
      figureName:s.figureName,cleaned:s.cleaned,queue:this._queue,bag:this._bag,endRush:this._endRush}));
  }
  _rand(n) { return Math.min(n-1,Math.max(0,Math.floor(this.random()*n))); }
  _shuffle(a) {
    for(let i=a.length-1;i>0;i--) { const j=this._rand(i+1); [a[i],a[j]]=[a[j],a[i]]; }
    return a;
  }
  _nextFigure() {
    if (!this._bag.length) {
      this._bag=this._shuffle(this.figures.map(f=>f.name));
      if (this._bag.length>1 && this._bag[0]===this.state.figureName)
        [this._bag[0],this._bag[1]]=[this._bag[1],this._bag[0]];
    }
    const desired=Math.min(8,3+Math.min(5,Math.floor(this.state.cleaned/3))+this._rand(2));
    let distance=Infinity, choices=[];
    for(let i=0;i<this._bag.length;i++) {
      const f=this.figures.find(x=>x.name===this._bag[i]);
      if(!f || (this._bag.length>1 && f.name===this.state.figureName)) continue;
      const kinds=new Set(f.rows.join('').replace(/[^A-H]/g,'')).size, d=Math.abs(kinds-desired);
      if(d<distance) { distance=d; choices=[]; }
      if(d===distance) choices.push(i);
    }
    if(!choices.length) { this._bag=[]; return this._nextFigure(); }
    const name=this._bag.splice(choices[this._rand(choices.length)],1)[0];
    return this.figures.find(f=>f.name===name);
  }
  _startFigure() {
    const s=this.state, f=this._nextFigure(), cols=Math.max(...f.rows.map(r=>r.length));
    s.figureName=f.name;
    s.board=f.rows.map(row=>Array.from({length:cols},(_,c)=> {
      const ch=row[c]||'.'; return ch>='A'&&ch<='H' ? ch.charCodeAt(0)-65 : -1;
    }));
    const used=[...new Set(s.board.flat().filter(c=>c>=0))];
    const positions=[];
    for(let r=0;r<s.board.length;r++) for(let c=0;c<cols;c++) {
      if(s.board[r][c]>=0) continue;
      let adjacent=false, near=false;
      for(let dr=-2;dr<=2;dr++) for(let dc=-2;dc<=2;dc++) {
        if((s.board[r+dr]?.[c+dc]??-1)<0) continue;
        const d=Math.abs(dr)+Math.abs(dc);
        if(d<=1) adjacent=true;
        if(d===2) near=true;
      }
      if(!adjacent&&near) positions.push([r,c]);
    }
    this._shuffle(positions);
    let added=0, limit=Math.min(8,2+Math.floor(s.cleaned/2));
    for(const [r,c] of positions) {
      if(added>=limit||!used.length) break;
      if(DR.some((dr,i)=>(s.board[r+dr]?.[c+DC[i]]??-1)>=0)) continue;
      s.board[r][c]=used[this._rand(used.length)]; added++;
    }
    s.outline=Array(s.board.length*cols*4).fill(false);
    this._topo=null;
    const outside=this._topology();
    for(let r=0;r<s.board.length;r++) for(let c=0;c<cols;c++) if(s.board[r][c]>=0) {
      const base=(r*cols+c)*4;
      for(let d=0;d<4;d++) {
        const nr=r+DR[d]+1,nc=c+DC[d]+1;
        if(outside.parent[nr*outside.w+nc]>=0) s.outline[base+SIDE[d]]=true;
      }
    }
    this._topo=null;
    this._queue=this._safePlan();
    s.options=Array.from({length:9},()=>this._queue.shift()||null);
    s.slots=Array(5).fill(null); s.ants=[];
    this._nextSearch=Array(5).fill(0); this._clock=0; this._endRush=false; this._saveElapsed=0;
    s.speed=1;
  }
  _edge(r,c,side) {
    const b=this.state.board, cols=b[0].length;
    return r>=0&&r<b.length&&c>=0&&c<cols&&this.state.outline[(r*cols+c)*4+side]===true;
  }
  _blocked(r,c,nr,nc,d) {
    return this._edge(r-1,c-1,SIDE[d]) || this._edge(nr-1,nc-1,(SIDE[d]+2)%4);
  }
  _topology() {
    if(this._topo) return this._topo;
    const b=this.state.board, h=b.length+2,w=b[0].length+2;
    const parent=new Int32Array(h*w).fill(-1), distance=new Int32Array(h*w).fill(-1), queue=new Int32Array(h*w);
    let head=0,tail=0;
    const seed=(r,c)=>{const p=r*w+c;parent[p]=p;distance[p]=0;queue[tail++]=p;};
    for(let c=0;c<w;c++){seed(0,c);seed(h-1,c);}
    for(let r=1;r<h-1;r++){seed(r,0);seed(r,w-1);}
    while(head<tail) {
      const pos=queue[head++],r=Math.floor(pos/w),c=pos%w;
      for(let d=0;d<4;d++){
        const nr=r+DR[d],nc=c+DC[d],n=nr*w+nc;
        if(nr<0||nr>=h||nc<0||nc>=w||parent[n]>=0||this._blocked(r,c,nr,nc,d)) continue;
        if(nr!==0&&nc!==0&&nr!==h-1&&nc!==w-1&&b[nr-1][nc-1]>=0) continue;
        parent[n]=pos;distance[n]=distance[pos]+1;queue[tail++]=n;
      }
    }
    return this._topo={parent,distance,w,h};
  }
  _targetRoute(index) {
    const b=this.state.board, cols=b[0].length, count=b.length*cols, t=this._topology();
    let best=-1,dist=Infinity;
    if(index>=count) {
      const edge=index-count;
      if(!this.state.outline[edge]) return [];
      const cell=Math.floor(edge/4),side=edge%4,r=Math.floor(cell/cols)+1,c=cell%cols+1;
      const d=side===0?0:side===1?3:side===2?1:2;
      for(const n of [r*t.w+c,(r+DR[d])*t.w+c+DC[d]]) {
        if(t.distance[n]>=0&&t.distance[n]<dist){best=n;dist=t.distance[n];}
      }
    } else {
      const r=Math.floor(index/cols)+1,c=index%cols+1;
      if(b[r-1]?.[c-1]<0) return [];
      for(let d=0;d<4;d++){
        const nr=r+DR[d],nc=c+DC[d],n=nr*t.w+nc;
        if(t.distance[n]>=0&&!this._blocked(r,c,nr,nc,d)&&t.distance[n]<dist){best=n;dist=t.distance[n];}
      }
    }
    if(best<0) return [];
    const route=[];
    for(let p=best;;p=t.parent[p]) {
      route.push({x:p%t.w-.5,y:Math.floor(p/t.w)-.5});
      if(t.parent[p]===p) break;
    }
    return route.reverse();
  }
  _find(color, reserved=null) {
    const b=this.state.board,cols=b[0].length,count=b.length*cols,t=this._topology();
    if(color===BLACK_COLOR) {
      for(let e=0;e<this.state.outline.length;e++){
        const index=count+e;
        if(!this.state.outline[e] || reserved?.has(index)) continue;
        const cell=Math.floor(e/4),side=e%4,r=Math.floor(cell/cols)+1,c=cell%cols+1;
        const d=side===0?0:side===1?3:side===2?1:2;
        if(t.parent[r*t.w+c]>=0||t.parent[(r+DR[d])*t.w+c+DC[d]]>=0) return index;
      }
      return -1;
    }
    for(let r=0;r<b.length;r++) for(let c=0;c<cols;c++) {
      const index=r*cols+c;
      if(b[r][c]!==color || reserved?.has(index)) continue;
      for(let d=0;d<4;d++){
        const pr=r+1,pc=c+1,nr=pr+DR[d],nc=pc+DC[d];
        if(t.parent[nr*t.w+nc]>=0&&!this._blocked(pr,pc,nr,nc,d)) return index;
      }
    }
    return -1;
  }
  _isTargetExposed(index,color) {
    const b=this.state.board, cols=b[0].length, count=b.length*cols, t=this._topology();
    if(color===BLACK_COLOR) {
      const edge=index-count;
      if(edge<0||!this.state.outline[edge]) return false;
      const cell=Math.floor(edge/4),side=edge%4,r=Math.floor(cell/cols)+1,c=cell%cols+1;
      const d=side===0?0:side===1?3:side===2?1:2;
      return t.parent[r*t.w+c]>=0||t.parent[(r+DR[d])*t.w+c+DC[d]]>=0;
    }
    if(index<0||index>=count) return false;
    const r=Math.floor(index/cols),c=index%cols;
    if(b[r][c]!==color) return false;
    for(let d=0;d<4;d++){
      const pr=r+1,pc=c+1,nr=pr+DR[d],nc=pc+DC[d];
      if(t.parent[nr*t.w+nc]>=0&&!this._blocked(pr,pc,nr,nc,d)) return true;
    }
    return false;
  }
  _findForGroup(group,reserved) {
    // Prefer the targets used to construct the solvable plan. This keeps
    // simultaneous ants from changing its order when a new cell is exposed.
    for(const target of group.targets||[])
      if(!reserved?.has(target)&&this._isTargetExposed(target,group.color)) return target;
    if(group.targets?.some(target=>reserved?.has(target))) return -1;
    return this._find(group.color,reserved);
  }
  _removeTarget(index) {
    const b=this.state.board,cols=b[0].length,count=b.length*cols;
    if(index>=count) {
      const edge=index-count;
      if(!this.state.outline[edge]) return false;
      this.state.outline[edge]=false;
    } else {
      const r=Math.floor(index/cols),c=index%cols;
      if(index<0||b[r]?.[c]<0||b[r]?.[c]===undefined) return false;
      b[r][c]=-1;
    }
    this._topo=null;
    return true;
  }
  _safePlan() {
    const s=this.state, board=clone(s.board), outline=s.outline.slice(), plan=[];
    while(true) {
      const colors=[];
      for(let color=0;color<=BLACK_COLOR;color++) if(this._find(color)>=0) colors.push(color);
      if(!colors.length) break;
      const color=colors[this._rand(colors.length)];
      const typical=Math.max(5,18-Math.min(13,s.cleaned));
      const max=color===BLACK_COLOR ? 5+this._rand(10) : 1+this._rand(this._rand(5)===0?30:typical);
      let count=0;
      const targets=[];
      while(count<max) {
        const target=this._find(color);
        if(target<0||!this._removeTarget(target)) break;
        targets.push(target); count++;
      }
      if(count) plan.push({color,total:count,remaining:count,targets});
    }
    s.board=board; s.outline=outline; this._topo=null;
    return plan;
  }
  _speed() {
    const s=this.state;
    if(s.phase!=='playing') { s.speed=1; return; }
    if(!this._queue.length && s.options.every(g=>!g) && s.slots.some(Boolean)) this._endRush=true;
    s.speed=this._endRush || s.slots.every(Boolean) ? 2 : 1;
  }
  chooseOption(col) {
    const s=this.state;
    if(s.phase!=='playing'||!Number.isInteger(col)||col<0||col>2||!s.options[col]) return false;
    const slot=s.slots.findIndex(g=>!g);
    if(slot<0) return false;
    s.slots[slot]=s.options[col];
    s.options[col]=s.options[col+3];
    s.options[col+3]=s.options[col+6];
    s.options[col+6]=this._queue.shift()||null;
    this._speed(); this.save();
    return true;
  }
  _total() {
    const s=this.state;
    let count=0;
    for(const row of s.board) for(const c of row) if(c>=0) count++;
    for(const edge of s.outline) if(edge) count++;
    return count;
  }
  _finish() {
    const s=this.state;
    s.cleaned++;
    if(s.cleaned>s.best) { s.best=s.cleaned; this._write(BEST,String(s.best)); }
    this._startFigure();
    this.save();
    if(s.cleaned%10===0) {
      const raw=this._read(RUN);
      if(raw) { this._write(CHECK,raw); s.checkpoint=s.cleaned; }
    }
    s.phase='celebrate'; this._celebration=3600; s.speed=1; this._event('win');
  }
  update(dtMs) {
    const s=this.state;
    const dt=Number.isFinite(dtMs) ? Math.max(0,Math.min(250,dtMs)) : 0;
    if(s.phase==='celebrate') {
      this._celebration-=dt;
      if(this._celebration<=0) { s.phase='playing'; this.save(); }
      return;
    }
    if(s.phase!=='playing'||!dt) return;
    this._speed();
    this._clock+=dt*s.speed;
    let changed=false;
    for(let i=s.ants.length-1;i>=0;i--) {
      const ant=s.ants[i], elapsed=this._clock-ant._started;
      const duration=ant.stage==='out'?1200:1250;
      ant.progress=Math.max(0,Math.min(1,elapsed/duration));
      if(elapsed<duration) continue;
      if(ant.stage==='out') {
        const group=s.slots[ant.slot];
        if(!group || group.color!==ant.color || !this._removeTarget(ant.target)) {
          s.ants.splice(i,1); continue;
        }
        changed=true; group.remaining--;
        if(group.remaining<=0) { s.slots[ant.slot]=null; this._event('group'); }
        this._event('block');
        ant.stage='home'; ant.slot=-1; ant.progress=0; ant._started=this._clock;
      } else { s.ants.splice(i,1); this._event('step'); }
    }
    const reserved=new Set(s.ants.filter(a=>a.stage==='out').map(a=>a.target));
    for(let slot=0;slot<5;slot++) {
      const group=s.slots[slot];
      if(!group||this._clock<this._nextSearch[slot]) continue;
      this._nextSearch[slot]=this._clock+160;
      let launched=s.ants.filter(a=>a.stage==='out'&&a.slot===slot).length;
      while(launched<Math.min(2,group.remaining)&&s.ants.length<10) {
        const target=this._findForGroup(group,reserved);
        if(target<0) break;
        const route=this._targetRoute(target);
        if(!route.length) break;
        s.ants.push({slot,target,color:group.color,stage:'out',progress:0,route,
          _started:this._clock+slot*40+launched*120});
        reserved.add(target); launched++; this._event('step');
      }
    }
    if(changed) {
      this._saveElapsed+=dt;
      if(this._saveElapsed>=500) { this.save(); this._saveElapsed=0; }
    }
    if(this._total()===0 && s.ants.length===0) { this._finish(); return; }
    if(s.slots.every(Boolean) && this._total()>0 && !s.slots.some(g=>this._find(g.color)>=0)) {
      s.phase='gameover'; s.speed=1; this._remove(RUN); this._event('lose'); return;
    }
    this._speed();
  }
}
export const COLORS = [['#e93488','#9c245c'],['#13afc2','#087a8a'],['#bcd33c','#72831b'],['#f2a63b','#9e5d13'],['#9569c8','#5a3e86'],['#f3d44f','#9e8010'],['#4eaa66','#28653a'],['#486ead','#2b426b'],['#101619','#030607']];
export const FIGURES = [{"name":"Maçã","rows":[".......DG.......",".......DGGGG....","......DGGGG.....","....AAA.AAAA....","..AFAAAAAAAAAA..",".AFAAAAAAAAAAAA.",".AFAAAAAAAAAAAA.",".AAAAAAAAAAAAAA.",".AAAAAAAAAAAAAA.","..AAAAAAAAAAAA..","...AAAAAAAAAA...","....AAA..AAA...."]},{"name":"Peixe","rows":[".....BBB.........","...BBBBBBB.....D.","..BBBBBBBBBB..DD.","..BFHBBBBBBBBBDD.",".BBHHBBBBBBBBBDD.",".BBBBBBBBBBBBBD..","..BBBBBBBBBB..DD.","...BBBBBBB.....D.",".....BBB........."]},{"name":"Besouro","rows":["....H......H....",".....H....H.....","......HHHH......",".....HFFHFH.....","......HHHH......","...H.AAHAAA.H...","....HAAHAAAH....","..HHAAEHAAEHH...","....AAAHAAAA....","...HAAAHAAAAH...","..H.AAEHEAA..H..",".....AAHAA......","......AAA......."]},{"name":"Casa","rows":["..........DDD...",".......E..DDD...","......EEE.DDD...",".....EEEEEDDD...","....EEEEEEEEE...","...EEEEEEEEEEE..","..EEEEEEEEEEEEE.",".EEEEEEEEEEEEEEE","..FFFFFFFFFFFFF.","..FBBBFFFBBBFFF.","..FBBBFFFBBBFFF.","..FFFFFFFFFFFFF.","..FFFFDDDDDFFFF.","..FFFFDDFDDFFFF.","..FFFFDDDDDFFFF."]},{"name":"Flor","rows":["......AAAA......","....AAAAAAAA....","...AAAAFFAAAA...","..AAAAFFFFAAAA..","...AAAAFFAAAA...","....AAAAAAAA....","......AGGA......",".......GG.......","...CC..GG..CC...","...CCCCGGCCCC...","....CCCGGCCC....",".......GG.......",".....DDDDDD.....","......DDDD......","......DDDD......"]},{"name":"Coruja","rows":[".HH..........HH.",".HHHH......HHHH.",".HEDHHHHHHHEDHH.",".HEEEHHHHEEEEHH.",".HEFFHEEHEFFEH..","..EFHFEHEFHFE...","..EFFFEHEFFFE...","...EEEDEDEEE....","...HHHDDHHH.....","..HHEEEEEEHH....","..HHEBAABEHHA...","..HHEABBAEHH....","...HEBAABEH.....","....HEEEEH......","...DDD..DDD....."]},{"name":"Veleiro","rows":[".......H........","......GH........",".....GGH..E.....","....GGGH..EE....","...GGGGH..EEE...","..CCGGGH..EEEE..",".CCCCGGH..EEEEE.",".......H........","DDDDDDDDDDDDDDDD",".DDDDDDDDDDDDDD.","..FFFFFFFFFFFF..","....BBBBBBBB...."]},{"name":"Borboleta","rows":[".....H....H.....","......H..H......","..AAA..HH..AAA..",".AADDD.HH.DDDAA.","AADFFDDHHDDFFDAA","ADFFBDDHHDDBFFDA","AADDDDAHHAADDDDA","..EEAAAHHAAAEE..",".EEBBBEHHEBBBEE.","EEBBCEEHHEECBBEE",".EECCGEHHEGCCEE.","..EEGEE..EEGEE..","...EEE....EEE..."]}];

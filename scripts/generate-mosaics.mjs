import { readFile, writeFile } from 'node:fs/promises';

// Draw at cell resolution so each color keeps its own region in the game.
const size = 26;
function drawing(name, paint) {
  const grid = Array.from({ length: size }, () => Array(size).fill('.'));
  function fill(color, inside) {
    for (let y = 0; y < size; y++) for (let x = 0; x < size; x++)
      if (inside(x, y)) grid[y][x] = color;
  }
  function ellipse(c, x, y, rx, ry) {
    fill(c, (a,b) => ((a-x)/rx)**2 + ((b-y)/ry)**2 <= 1);
  }
  function rect(c, x, y, w, h) {
    fill(c, (a,b) => a >= x && a < x+w && b >= y && b < y+h);
  }
  function poly(c, points) {
    fill(c, (x,y) => {
      let inside = false;
      for (let i=0,j=points.length-1;i<points.length;j=i++) {
        const [xi,yi]=points[i], [xj,yj]=points[j];
        if ((yi>y)!==(yj>y) && x < (xj-xi)*(y-yi)/(yj-yi)+xi) inside=!inside;
      }
      return inside;
    });
  }
  function line(c, x1,y1,x2,y2, radius=.7) {
    const dx=x2-x1, dy=y2-y1, length=dx*dx+dy*dy;
    fill(c,(x,y) => {
      const t=length ? Math.max(0,Math.min(1,((x-x1)*dx+(y-y1)*dy)/length)) : 0;
      return (x-x1-t*dx)**2+(y-y1-t*dy)**2 <= radius**2;
    });
  }
  paint({ellipse,rect,poly,line});
  const occupied = [];
  for(let y=0;y<size;y++) for(let x=0;x<size;x++) if(grid[y][x]!=='.') occupied.push([x,y]);
  const xs=occupied.map(p=>p[0]), ys=occupied.map(p=>p[1]);
  const left=Math.min(...xs), right=Math.max(...xs), top=Math.min(...ys), bottom=Math.max(...ys);
  const rows=grid.slice(top,bottom+1).map(row=>row.slice(left,right+1).join(''));
  return {name,rows};
}

const figures = [
  drawing('Abacaxi', ({ellipse,poly,line}) => {
    poly('G',[[12,10],[4,3],[10,5],[9,0],[13,5],[16,0],[16,5],[22,2],[16,10]]);
    poly('C',[[12,9],[9,4],[13,7],[17,3],[15,10]]);
    ellipse('D',13,17,8,8); ellipse('F',12,16,7,7);
    for(let y=11;y<=22;y+=4) for(let x=7;x<=19;x+=4) {
      if(((x-12)/7)**2+((y-16)/7)**2<.8) {
        line('D',x-1,y,x+1,y+2,.65); line('D',x+1,y,x-1,y+2,.65);
      }
    }
  }),
  drawing('Fatia de melancia', ({poly,ellipse}) => {
    poly('G',[[2,5],[24,5],[23,13],[19,20],[13,24],[7,20],[3,13]]);
    poly('C',[[3,5],[23,5],[21,13],[17,19],[13,21],[8,18],[5,12]]);
    poly('A',[[4,5],[22,5],[20,12],[16,17],[13,19],[9,16],[6,11]]);
    for(const [x,y] of [[8,8],[13,7],[18,8],[10,12],[16,12],[13,15]]) ellipse('H',x,y,.8,1.4);
  }),
  drawing('Foguete', ({poly,ellipse,rect}) => {
    poly('D',[[9,18],[16,18],[17,22],[13,25],[12,22],[9,24]]);
    poly('F',[[11,19],[15,19],[13,23]]);
    poly('A',[[9,12],[4,17],[4,21],[10,18]]);
    poly('A',[[16,12],[21,17],[21,21],[15,18]]);
    poly('C',[[13,1],[17,7],[18,13],[16,19],[9,19],[7,13],[9,7]]);
    poly('E',[[13,1],[17,7],[9,7]]);
    rect('B',9,16,7,2); ellipse('H',13,11,3,3); ellipse('F',13,11,1.7,1.7);
  }),
  drawing('Tartaruga', ({ellipse,poly,line}) => {
    ellipse('G',5,16,3,2); ellipse('G',9,21,3,2); ellipse('G',17,21,3,2);
    poly('G',[[3,13],[0,17],[5,16]]); ellipse('G',22,13,3,3);
    ellipse('H',22,12,1,1); ellipse('G',13,15,9,6); ellipse('C',13,13,8,6);
    poly('G',[[10,10],[15,10],[17,13],[15,16],[10,16],[8,13]]);
    for(const [a,b,c,d] of [[10,10,8,8],[15,10,17,8],[17,13,21,13],[15,16,18,18],[10,16,8,18],[8,13,5,13]]) line('F',a,b,c,d);
  }),
  drawing('Castelo', ({poly,rect,ellipse}) => {
    rect('E',3,11,20,13); rect('D',2,7,6,17); rect('D',18,7,6,17);
    rect('F',9,6,8,18);
    poly('A',[[1,8],[5,2],[9,8]]); poly('A',[[17,8],[21,2],[25,8]]);
    poly('B',[[8,7],[13,1],[18,7]]);
    for(const x of [3,6,10,14,19,22]) rect('H',x,10,2,3);
    ellipse('H',13,20,3,4); rect('H',10,20,6,4);
    rect('C',2,23,22,2);
  }),
  drawing('Joaninha', ({ellipse,line,rect}) => {
    line('H',9,7,6,3); line('H',16,7,19,3);
    for(const y of [11,15,19]) { line('H',6,y,2,y+2); line('H',19,y,23,y+2); }
    ellipse('H',13,7,5,4); ellipse('A',13,15,8,9); rect('H',12,8,2,16);
    for(const [x,y] of [[8,11],[7,16],[10,20],[17,11],[18,16],[16,20]]) ellipse('H',x,y,1.5,1.5);
    ellipse('F',11,6,1,1); ellipse('F',15,6,1,1);
  }),
  drawing('Submarino', ({ellipse,rect,poly,line}) => {
    poly('D',[[5,13],[1,9],[1,19],[6,17]]);
    rect('D',10,7,8,5); rect('F',11,6,5,3); line('H',14,6,14,3,1); line('H',14,3,18,3,1);
    ellipse('D',13,15,11,6); ellipse('F',13,14,10,5);
    for(const x of [8,13,18]) { ellipse('H',x,14,2.1,2.1); ellipse('B',x,14,1.2,1.2); }
    rect('E',5,19,15,2);
  }),
  drawing('Peixe tropical', ({ellipse,poly,line}) => {
    poly('A',[[8,13],[1,5],[2,13],[1,21],[9,17]]);
    poly('E',[[9,9],[12,3],[18,8]]); poly('E',[[9,18],[12,23],[17,19]]);
    ellipse('B',15,13,9,7); poly('F',[[10,8],[13,7],[11,19],[8,17]]);
    poly('A',[[15,7],[18,8],[16,20],[13,20]]);
    ellipse('F',21,12,2,2); ellipse('H',22,12,1,1);
    line('H',22,16,24,15,.7);
  }),
  drawing('Xícara de chá', ({ellipse,rect,poly}) => {
    ellipse('E',21,13,4,5); ellipse('.',21,13,2,3);
    ellipse('B',12,21,11,2); ellipse('C',12,20,9,2);
    poly('A',[[3,10],[20,10],[18,17],[15,20],[8,20],[5,17]]);
    ellipse('E',11.5,10,8.5,2.5); ellipse('D',11.5,10,6.5,1.4);
    rect('F',8,14,7,2);
    rect('C',8,4,2,4); rect('B',13,2,2,5);
  }),
  drawing('Girassol', ({ellipse,poly,rect}) => {
    rect('G',12,12,3,13);
    poly('G',[[12,22],[5,17],[3,18],[7,22],[12,23]]);
    poly('C',[[14,20],[20,16],[23,17],[20,21],[15,22]]);
    for(let i=0;i<10;i++) {
      const a=i*Math.PI/5, x=13+7*Math.cos(a), y=9+7*Math.sin(a);
      ellipse('D',x,y,2.6,2.6); ellipse('F',x,y-.5,1.8,1.8);
    }
    ellipse('D',13,9,4.5,4.5); ellipse('E',13,9,3.3,3.3);
    for(const [x,y] of [[12,8],[14,8],[13,10]]) ellipse('F',x,y,.7,.7);
  }),
  drawing('Barco pirata', ({poly,rect,line,ellipse}) => {
    rect('H',12,2,2,17);
    poly('F',[[11,3],[3,14],[11,14]]);
    poly('A',[[15,4],[23,13],[15,13]]);
    ellipse('H',18,9,2,2); ellipse('F',18,9,1.2,1.2);
    poly('D',[[1,16],[24,16],[20,22],[7,22]]);
    rect('F',6,18,14,2);
    for(const x of [8,12,16]) ellipse('H',x,19,1,1);
    poly('A',[[14,2],[20,3],[14,5]]);
    line('B',2,24,23,24,1);
  })
];

const previous = JSON.parse(await readFile(new URL('../content/figures-v1.json', import.meta.url), 'utf8'));
const pack = {version: 2, figures: [...previous.figures, ...figures]};
await writeFile(new URL('../content/figures-v2.json', import.meta.url), JSON.stringify(pack, null, 2)+'\n');

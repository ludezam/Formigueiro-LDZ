import { writeFile } from 'node:fs/promises';

// Pixel art drawn on a 26 × 26 grid. Dots are empty space.
// All details are painted on an existing silhouette, so highlights cannot
// create disconnected tiles. Check four-way connectivity before exporting.
const size = 26;
function drawing(name, paint) {
  const grid = Array.from({ length: size }, () => Array(size).fill('.'));
  let detail = false;
  function fill(color, inside) {
    for (let y = 0; y < size; y++) for (let x = 0; x < size; x++)
      if ((!detail || grid[y][x] !== '.') && inside(x, y)) grid[y][x] = color;
  }
  function ellipse(c, x, y, rx, ry) {
    fill(c, (a, b) => ((a-x)/rx)**2 + ((b-y)/ry)**2 <= 1);
  }
  function rect(c, x, y, w, h) {
    fill(c, (a, b) => a >= x && a < x+w && b >= y && b < y+h);
  }
  function poly(c, points) {
    fill(c, (x, y) => {
      let inside = false;
      for (let i = 0, j = points.length-1; i < points.length; j = i++) {
        const [xi, yi] = points[i], [xj, yj] = points[j];
        if ((yi > y) !== (yj > y) && x < (xj-xi)*(y-yi)/(yj-yi)+xi) inside = !inside;
      }
      return inside;
    });
  }
  function line(c, x1, y1, x2, y2, r = .8) {
    const dx = x2-x1, dy = y2-y1, length = dx*dx+dy*dy;
    fill(c, (x, y) => {
      const t = length ? Math.max(0, Math.min(1, ((x-x1)*dx+(y-y1)*dy)/length)) : 0;
      return (x-x1-t*dx)**2+(y-y1-t*dy)**2 <= r*r;
    });
  }
  paint({ ellipse, rect, poly, line, fill, details: () => { detail = true; } });
  let cells = [];
  for (let y = 0; y < size; y++) for (let x = 0; x < size; x++)
    if (grid[y][x] !== '.') cells.push([x, y]);
  // Polygon rasterization can leave a diagonal tip one tile away from its
  // neighbor. Keep the main four-connected silhouette and reject large losses.
  const seen = new Set(), components = [];
  for (const [sx, sy] of cells) {
    if (seen.has(sx + ',' + sy)) continue;
    const component = [], queue = [[sx, sy]];
    while (queue.length) {
      const [x, y] = queue.pop(), key = x + ',' + y;
      if (seen.has(key) || grid[y]?.[x] === undefined || grid[y][x] === '.') continue;
      seen.add(key);
      component.push([x, y]);
      queue.push([x-1,y], [x+1,y], [x,y-1], [x,y+1]);
    }
    components.push(component);
  }
  components.sort((a, b) => b.length-a.length);
  const removed = cells.length-components[0].length;
  if (removed > 5) throw new Error(name + ' has too many disconnected tiles: ' + removed);
  for (const component of components.slice(1))
    for (const [x, y] of component) grid[y][x] = '.';
  cells = components[0];
  const xs = cells.map(p => p[0]), ys = cells.map(p => p[1]);
  const left = Math.min(...xs), right = Math.max(...xs);
  const top = Math.min(...ys), bottom = Math.max(...ys);
  return { name, rows: grid.slice(top, bottom+1).map(row => row.slice(left, right+1).join('')) };
}

const figures = [
  drawing('Maçã madura', ({ellipse,poly,line,details}) => {
    ellipse('A',9,13,6.5,8.5);
    ellipse('A',16,13,6.5,8.5);
    ellipse('A',12.5,17,7.5,6.5);
    line('D',12,8,14,3,1.2);
    poly('G', [[13,6],[16,2],[22,1],[20,5],[16,7]]);
    details();
    line('F',6,10,7,8,1.1);
    line('F',6,12,6,14,1);
    line('C',16,4,19,3,.8);
  }),
  drawing('Borboleta listrada', ({ellipse,poly,line,details}) => {
    poly('B', [[12,11],[8,5],[3,3],[1,5],[1,10],[4,14],[7,15],[3,17],[4,21],[8,23],[12,19],[14,15]]);
    poly('B', [[13,11],[17,5],[22,3],[24,5],[24,10],[21,14],[18,15],[22,17],[21,21],[17,23],[13,19],[11,15]]);
    ellipse('E',12.5,15,1.8,6);
    line('D',12,10,10,5,1); line('D',13,10,15,5,1);
    details();
    for (const [x,y,u,v] of [[3,7,9,11],[22,7,16,11],[6,18,10,17],[19,18,15,17]]) line('F',x,y,u,v,1.1);
    ellipse('D',12.5,10,2,2);
  }),
  drawing('Abacaxi', ({ellipse,poly,fill,details}) => {
    poly('G', [[11,11],[5,4],[10,6],[10,1],[13,5],[17,0],[16,6],[21,3],[17,10],[14,12]]);
    ellipse('D',13,17,7,8);
    ellipse('F',12.5,16.5,5.8,6.8);
    details();
    fill('D', (x,y) => ((x-12.5)/5.8)**2 + ((y-16.5)/6.8)**2 <= 1
      && ((x+y)%5 === 0 || (x-y+30)%5 === 0));
  }),
  drawing('Fatia de melancia', ({poly,ellipse,details}) => {
    poly('G', [[1,5],[24,5],[23,13],[19,20],[13,24],[7,20],[3,13]]);
    poly('C', [[3,6],[22,6],[21,13],[17,19],[13,22],[8,18],[5,12]]);
    poly('A', [[4,6],[21,6],[19,13],[16,17],[13,19],[9,16],[6,11]]);
    details();
    for (const [x,y] of [[8,9],[13,8],[18,9],[10,13],[16,13],[13,16]]) ellipse('H',x,y,.8,1.2);
  }),
  drawing('Foguete', ({poly,ellipse,rect,details}) => {
    poly('D', [[9,18],[16,18],[17,21],[13,25],[11,22],[8,24]]);
    poly('F', [[11,18],[15,18],[13,23]]);
    poly('A', [[9,11],[4,16],[4,21],[10,18]]);
    poly('A', [[16,11],[21,16],[21,21],[15,18]]);
    poly('C', [[13,1],[17,7],[18,13],[16,19],[9,19],[7,13],[9,7]]);
    poly('A', [[13,1],[17,7],[9,7]]);
    details();
    ellipse('H',12.5,11,3.3,3.3); ellipse('B',12.5,11,2,2);
    rect('F',9,17,8,2);
  }),
  drawing('Tartaruga', ({ellipse,poly,details}) => {
    ellipse('G',21,12,4,3);
    ellipse('G',5,13,4,2.2);
    for (const [x,y] of [[8,6],[17,6],[8,19],[17,19]]) ellipse('G',x,y,2.6,3.1);
    ellipse('D',12,12.5,8.4,7.3);
    ellipse('C',12,12,6.8,5.7);
    details();
    poly('G', [[9,9],[14,8],[17,12],[14,16],[9,15],[7,12]]);
    poly('C', [[10,10],[13,10],[15,12],[13,14],[10,14],[9,12]]);
    ellipse('H',22,11,1,1);
  }),
  drawing('Castelo', ({rect,poly,ellipse,details}) => {
    rect('D',4,11,18,12);
    rect('F',5,13,16,8);
    rect('D',2,8,6,15); rect('D',18,8,6,15);
    poly('A', [[1,9],[5,2],[9,9]]);
    poly('A', [[17,9],[21,2],[25,9]]);
    rect('F',9,8,8,13);
    poly('E', [[8,9],[13,3],[18,9]]);
    details();
    for (const x of [4,19]) rect('H',x,11,3,4);
    rect('H',11,10,4,3);
    ellipse('H',13,19,3,4); rect('H',10,19,6,4);
    rect('D',3,21,20,2);
  }),
  drawing('Casa de campo', ({rect,poly,ellipse,details}) => {
    rect('D',17,3,4,9);
    rect('F',5,11,16,12);
    poly('F', [[5,12],[13,5],[21,12]]);
    poly('A', [[1,12],[12,2],[14,2],[25,12],[23,14],[13,5],[3,14]]);
    details();
    rect('D',5,20,16,2);
    rect('G',11,15,5,8);
    ellipse('G',13,15,2,2);
    for (const x of [6,17]) {
      rect('D',x,13,4,5);
      rect('B',x,14,3,3);
      rect('F',x+1,14,1,3);
    }
    ellipse('F',14,19,.8,.8);
  }),
  drawing('Joaninha', ({ellipse,line,details}) => {
    line('H',9,7,6,3,1); line('H',16,7,19,3,1);
    for (const y of [10,15,19]) {
      line('H',7,y,3,y+2,1); line('H',18,y,22,y+2,1);
    }
    ellipse('H',12.5,7,5,4);
    ellipse('A',12.5,14.5,8,8);
    details();
    line('H',12.5,8,12.5,22,1);
    for (const [x,y] of [[8,11],[7,16],[10,19],[17,11],[18,16],[15,19]]) ellipse('H',x,y,1.4,1.4);
    ellipse('F',10,6,1,1); ellipse('F',15,6,1,1);
  }),
  drawing('Submarino', ({ellipse,rect,poly,line,details}) => {
    rect('D',10,6,7,5); line('D',15,7,15,3,1.2); line('D',15,3,19,3,1.2);
    poly('D', [[4,12],[1,9],[1,19],[5,17]]);
    ellipse('F',13,14,11,6);
    details();
    rect('D',4,17,18,2);
    for (const x of [8,13,18]) {
      ellipse('D',x,13,2.2,2.2); ellipse('B',x,13,1.3,1.3);
    }
  }),
  drawing('Peixe tropical', ({ellipse,poly,line,details}) => {
    poly('A', [[8,12],[1,6],[1,19],[8,16]]);
    poly('D', [[9,10],[10,4],[17,7],[19,11]]);
    poly('D', [[10,17],[12,22],[18,18]]);
    ellipse('F',15,13,9,6);
    details();
    poly('A', [[10,7],[13,7],[11,13],[13,19],[10,19],[8,13]]);
    poly('A', [[15,7],[18,8],[16,13],[18,18],[15,19],[13,13]]);
    ellipse('H',20,11,1.5,1.5);
    line('D',21,16,23,15,.8);
  }),
  drawing('Girassol', ({ellipse,poly,line,details}) => {
    line('G',13,14,13,24,1.5);
    poly('G', [[13,21],[8,17],[3,17],[6,21],[12,23]]);
    poly('G', [[13,22],[17,18],[23,17],[20,21],[15,23]]);
    for (const [x,y] of [[12,2],[18,4],[22,8],[21,13],[17,16],[11,17],[6,14],[3,9],[6,4]]) {
      line('F',12,9,x,y,2.1);
    }
    ellipse('D',12,9,5.5,5.5);
    details();
    ellipse('H',12,9,3.5,3.5);
    for (const [x,y] of [[11,7],[14,9],[11,11]]) ellipse('D',x,y,.8,.8);
  }),
];

await writeFile(new URL('../content/figures-v3.json', import.meta.url),
  JSON.stringify({ version: 3, figures }, null, 2) + '\n');

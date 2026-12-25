export const TILE = 16;
export const EMPTY = 0, GROUND = 1, PLATFORM = 2, SPIKES = 3;

/** A level is a grid of tiles with row 0 at the bottom. */
export class Level {
  constructor(width, height) {
    this.width = width;
    this.height = height;
    this.tiles = new Array(width * height).fill(EMPTY);
    this.spawns = [];
    this.startCol = 2;
    this.startRow = 3;
    this.checkpoints = [];
    this.arenaLeft = 0;
    this.arenaRight = 0;
  }
  tile(col, row) {
    if (col < 0 || col >= this.width) return GROUND;
    if (row < 0 || row >= this.height) return EMPTY;
    return this.tiles[row * this.width + col];
  }
  set(col, row, t) {
    if (col >= 0 && col < this.width && row >= 0 && row < this.height) this.tiles[row * this.width + col] = t;
  }
  solid(col, row) {
    const t = this.tile(col, row);
    return t === GROUND || t === PLATFORM;
  }
}

/** Junkyard City: the first level, ending in Robo Smirk's arena. */
export function junkyard() {
  const l = new Level(210, 14);
  const ground = (from, to, top = 2) => {
    for (let c = from; c <= to; c++) for (let r = 0; r <= top; r++) l.set(c, r, GROUND);
  };
  const platform = (from, to, row) => { for (let c = from; c <= to; c++) l.set(c, row, PLATFORM); };
  const batteries = (from, to, row) => { for (let c = from; c <= to; c += 2) l.spawns.push({ kind: 'B', col: c, row }); };
  const spikes = (from, to, row = 3) => { for (let c = from; c <= to; c++) l.set(c, row, SPIKES); };
  const roller = (col, row = 3) => l.spawns.push({ kind: 'r', col, row });
  const drone = (col, row = 6) => l.spawns.push({ kind: 'd', col, row });

  // 1: room to learn running and jumping
  ground(0, 27);
  batteries(8, 14, 3);
  platform(17, 21, 5); batteries(17, 21, 6);
  roller(24);
  // 2: first pits
  ground(31, 45); batteries(28, 30, 6);
  roller(40);
  ground(49, 62); drone(53);
  platform(56, 59, 5); batteries(56, 58, 6);
  // 3: spikes and scrap piles
  ground(63, 92);
  spikes(68, 69);
  ground(75, 77, 4); batteries(75, 77, 6);
  roller(82); roller(88);
  spikes(85, 86);
  // 4: rooftops over a long drop
  platform(95, 99, 3); drone(99, 7);
  platform(103, 107, 4); batteries(103, 107, 5);
  platform(111, 115, 5); drone(114, 8);
  platform(119, 123, 3); batteries(119, 123, 4);
  // 5: the last stretch
  ground(126, 160);
  roller(134); roller(141);
  spikes(146, 147);
  drone(152);
  platform(150, 154, 5); batteries(150, 154, 6);
  ground(164, 209);
  // Robo Smirk's arena
  for (let r = 3; r <= 13; r++) l.set(209, r, GROUND);

  l.checkpoints = [2, 51, 89, 128, 172];
  l.arenaLeft = 178;
  l.arenaRight = 208;
  return l;
}

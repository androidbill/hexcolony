import { TILE, GROUND, PLATFORM, SPIKES } from './level.js';
import { World, PLAYER_HP, BOSS_HP } from './world.js';
import { robot, tiles, DORK_W, DORK_H } from './art.js';
import * as sound from './sound.js';

const VIEW_W = 340, VIEW_H = 200, STEP = 1 / 60;
const LIFT = 32; // extra ground below the level, so thumbs don't cover the action
const view = document.getElementById('game');
const g = view.getContext('2d');

const art = tiles();
const dork = [0, 1, 2].map((s) => robot(8, false, s));
const smirk = [0, 1, 2].map((s) => robot(16, true, s));

const buttons = {
  left: { label: '◀', r: 25 }, right: { label: '▶', r: 25 }, jump: { label: 'JUMP', r: 27 },
  shoot: { label: 'FIRE', r: 23 }, dash: { label: 'DASH', r: 23 }, pause: { label: 'II', r: 12 },
};

let screen = 'title', world = new World(), leftover = 0, clock = 0, shake = 0, last = 0;
let vw = VIEW_W, vh = VIEW_H, scale = 1;
const fingers = new Map(), keys = new Set();

function resize() {
  const dpr = Math.min(window.devicePixelRatio || 1, 3);
  view.width = Math.round(view.clientWidth * dpr);
  view.height = Math.round(view.clientHeight * dpr);
  // always show at least VIEW_W by VIEW_H; wider or taller screens see more
  scale = Math.max(0.01, Math.min(view.width / VIEW_W, view.height / VIEW_H));
  vw = view.width / scale;
  vh = view.height / scale;
  const place = (b, x, y) => Object.assign(b, { x, y });
  place(buttons.left, 32, vh - 32);
  place(buttons.right, 88, vh - 32);
  place(buttons.jump, vw - 33, vh - 33);
  place(buttons.shoot, vw - 89, vh - 29);
  place(buttons.dash, vw - 141, vh - 29);
  place(buttons.pause, vw - 18, 18);
}
new ResizeObserver(resize).observe(view);
resize();

/** Screen position of a pointer in game units (y down). */
function point(e) {
  const box = view.getBoundingClientRect();
  return { x: (e.clientX - box.left) / box.width * vw, y: (e.clientY - box.top) / box.height * vh };
}

// each finger presses only the closest button, with some slack for thumbs
function buttonAt(p) {
  let best = null, score = 14;
  for (const [name, b] of Object.entries(buttons)) {
    const d = Math.hypot(p.x - b.x, p.y - b.y) - b.r;
    if (d < score) { best = name; score = d; }
  }
  return best;
}

function tap() {
  sound.start();
  if (screen === 'title') { world = new World(); screen = 'play'; }
  else if (screen === 'paused') screen = 'play';
  else if (screen === 'win' && clock > 1.5) screen = 'title';
}

function pause() {
  if (screen === 'play') screen = 'paused';
  sound.stop();
  fingers.clear();
  keys.clear();
}

view.addEventListener('pointerdown', (e) => {
  e.preventDefault();
  const p = point(e);
  if (screen !== 'play') return tap();
  sound.start();
  if (buttonAt(p) === 'pause') return pause();
  fingers.set(e.pointerId, p);
});
// thumbs can slide between buttons without lifting
view.addEventListener('pointermove', (e) => { if (fingers.has(e.pointerId)) fingers.set(e.pointerId, point(e)); });
for (const type of ['pointerup', 'pointercancel', 'lostpointercapture']) {
  view.addEventListener(type, (e) => fingers.delete(e.pointerId));
}
view.addEventListener('contextmenu', (e) => e.preventDefault());

addEventListener('keydown', (e) => {
  if (e.code.startsWith('Arrow') || e.code === 'Space') e.preventDefault();
  if (e.repeat) return;
  keys.add(e.code);
  if (e.code === 'Escape') { if (screen === 'play') pause(); }
  else if (e.code === 'Enter' && screen !== 'play') tap();
});
addEventListener('keyup', (e) => keys.delete(e.code));
document.addEventListener('visibilitychange', () => { if (document.hidden) pause(); });
addEventListener('blur', pause);

function controls() {
  const held = new Set([...fingers.values()].map(buttonAt));
  for (const name of Object.keys(buttons)) buttons[name].down = held.has(name);
  const key = (...codes) => codes.some((c) => keys.has(c));
  return {
    left: held.has('left') || key('ArrowLeft', 'KeyA'),
    right: held.has('right') || key('ArrowRight', 'KeyD'),
    jump: held.has('jump') || key('Space', 'ArrowUp', 'KeyW'),
    shoot: held.has('shoot') || key('KeyX', 'KeyJ'),
    dash: held.has('dash') || key('KeyZ', 'KeyK', 'ShiftLeft'),
  };
}

function update(dt) {
  const c = controls();
  leftover += dt;
  while (leftover >= STEP && screen === 'play') {
    leftover -= STEP;
    world.update(STEP, c);
    for (const e of world.events) {
      sound.play(e);
      if (e === 'slam' || e === 'hurt') shake = 0.25;
      if (e === 'win') { screen = 'win'; clock = 0; sound.stop(); sound.play(e); }
    }
  }
  shake = Math.max(0, shake - dt);
}

// ---- drawing ----

function rect(color, x, y, w, h, alpha = 1) {
  g.globalAlpha = alpha;
  g.fillStyle = color;
  g.fillRect(x, y, w, h);
  g.globalAlpha = 1;
}

function text(s, x, y, size = 11, color = '#fff') {
  g.font = `bold ${size}px ui-monospace, Menlo, monospace`;
  g.textAlign = 'center';
  g.textBaseline = 'middle';
  g.fillStyle = color;
  g.fillText(s, x, y);
}

/** Draws an image with its bottom-left at x,y; the robots face left, so flip for right. */
function image(img, x, y, w, h, flip = false) {
  g.save();
  g.translate(x + (flip ? w : 0), y);
  if (flip) g.scale(-1, 1);
  g.imageSmoothingEnabled = img.width > 32; // keep the small pixel sprites crisp
  g.drawImage(img, 0, -h, w, h);
  g.restore();
}

function drawWorld() {
  const level = world.level, p = world.player;
  const maxX = level.width * TILE - vw / 2;
  const middle = p.x + p.w / 2;
  let camX = Math.min(Math.max(middle + p.facing * 30, vw / 2), maxX);
  // once inside the arena the camera stops scrolling back
  // in the arena, frame both brothers without ever losing Dork off the edge
  const boss = world.boss;
  if (boss) {
    camX = (middle + boss.x + boss.w / 2) / 2;
    camX = Math.min(Math.max(camX, middle - vw / 2 + 30), middle + vw / 2 - 30);
    camX = Math.min(Math.max(camX, level.arenaLeft * TILE + vw / 2), maxX);
  }
  const jolt = shake > 0 ? Math.sin(clock * 90) * shake * 12 : 0;
  const from = camX - vw / 2;
  const Y = (y) => vh - LIFT - y + jolt; // world y points up
  const X = (x) => x - from;

  // junk towers that scroll more slowly than the ground
  [[0.2, 54, '#1c2244'], [0.45, 80, '#272f57']].forEach(([depth, spacing, color], layer) => {
    const first = Math.floor(from * depth / spacing) - 1;
    for (let i = first; i < first + vw / spacing + 3; i++) {
      const tall = 50 + (((i * 37 + layer * 53) % 70) + 70) % 70 - layer * 12;
      const bx = i * spacing - from * depth;
      rect(color, bx, Y(tall), spacing * 0.7, tall + LIFT + 20);
      rect('#ffd166', bx + 8, Y(tall - 18), 4, 4, 0.35);
    }
  });

  const firstCol = Math.floor(from / TILE);
  for (let col = firstCol; col <= firstCol + vw / TILE + 1; col++) {
    if (level.tile(col, 0) === GROUND) {
      for (let row = -1; row >= -3; row--) image(art.fill, X(col * TILE), Y(row * TILE), TILE + 0.3, TILE + 0.3);
    }
    for (let row = 0; row < level.height; row++) {
      const t = level.tile(col, row);
      if (t === GROUND) image(level.tile(col, row + 1) === GROUND ? art.fill : art.ground, X(col * TILE), Y(row * TILE), TILE + 0.3, TILE + 0.3);
      else if (t === PLATFORM) image(art.platform, X(col * TILE), Y(row * TILE), TILE + 0.3, TILE);
      else if (t === SPIKES) image(art.spikes, X(col * TILE), Y(row * TILE), TILE, 8);
    }
  }

  for (const b of world.batteries) image(art.battery, X(b.x), Y(b.y + Math.sin(clock * 4 + b.x) * 1.5), b.w, b.h);
  for (const e of world.enemies) {
    g.filter = e.flash > 0 ? 'brightness(2)' : 'none';
    image(e.kind === 'r' ? art.roller : art.drone, X(e.x), Y(e.y), e.w, e.h);
    g.filter = 'none';
  }

  const b = world.boss;
  if (b) {
    const moving = b.move === 'walk' || b.move === 'charge';
    const frame = smirk[moving ? 1 + Math.floor(clock * 6) % 2 : 0];
    const warning = (b.move === 'windup' || b.move === 'aim') && Math.floor(clock * 12) % 2 === 0;
    const squash = b.move === 'crouch' ? 0.82 : 1;
    // a glow behind him when he is about to attack, then a flicker when hit
    if (warning) rect('#ff8a3d', X(b.x - 8), Y(b.y + b.h), b.w + 16, b.h, 0.35);
    g.globalAlpha = b.flash > 0 ? 0.5 : 1;
    image(frame, X(b.x + b.w / 2 - DORK_W), Y(b.y), DORK_W * 2, DORK_H * 2 * squash, b.facing > 0);
    g.globalAlpha = 1;
  }

  if (world.deadTimer <= 0 && (p.invulnerable <= 0 || Math.floor(clock * 16) % 2 === 0)) {
    const frame = dork[!p.onGround ? 1 : p.walk > 0 ? 1 + Math.floor(p.walk * 8) % 2 : 0];
    const x = X(middle - DORK_W / 2);
    if (p.dashTime > 0) {
      g.globalAlpha = 0.35;
      image(frame, x - p.facing * 16, Y(p.y), DORK_W, DORK_H, p.facing > 0);
      g.globalAlpha = 1;
    }
    image(frame, x, Y(p.y), DORK_W, DORK_H, p.facing > 0);
  }

  for (const s of world.shots) {
    rect(s.fromBoss ? '#ff3b3b' : '#4de1ff', X(s.x), Y(s.y + s.h), s.w, s.h);
    rect('#fff', X(s.x + s.w * 0.25), Y(s.y + s.h * 0.75), s.w * 0.5, s.h * 0.5, 0.9);
  }
}

function drawHud() {
  rect('#000', 6, 6, PLAYER_HP * 9 + 4, 14, 0.45);
  for (let i = 0; i < PLAYER_HP; i++) rect(i < world.player.hp ? '#6ee7a0' : '#333a50', 9 + i * 9, 9, 7, 8);
  image(art.battery, 74, 19, 8, 12);
  text(`${world.collected}/${world.totalBatteries}`, 104, 13);
  if (world.boss) {
    text('ROBO SMIRK', vw / 2, 12, 11, '#ff7373');
    rect('#000', vw / 2 - 72, 20, 144, 8, 0.6);
    rect('#e8323c', vw / 2 - 70, 22, 140 * Math.max(0, world.boss.hp) / BOSS_HP, 4);
  }
  for (const b of Object.values(buttons)) {
    g.beginPath();
    g.arc(b.x, b.y, b.r, 0, Math.PI * 2);
    g.globalAlpha = b.down ? 0.45 : 0.18;
    g.fillStyle = '#fff';
    g.fill();
    g.globalAlpha = 1;
    text(b.label, b.x, b.y, b.r > 24 && b.label.length === 1 ? 18 : 10);
  }
}

function draw() {
  g.setTransform(scale, 0, 0, scale, 0, 0);
  rect('#12142a', 0, 0, vw, vh);
  drawWorld();
  const mid = vw / 2;
  if (screen === 'title') {
    rect('#10142a', 0, 0, vw, vh, 0.88);
    text('ROBO DORK', mid, 36, 32, '#ffd166');
    text('Defeat your evil brother, Robo Smirk!', mid, 64);
    const bob = Math.sin(clock * 3) * 2;
    image(dork[0], mid - 80, vh - 40 + bob, DORK_W * 1.3, DORK_H * 1.3, true);
    image(smirk[0], mid + 20, vh - 36, DORK_W * 2.6, DORK_H * 2.6);
    text('TAP TO START', mid, vh - 18, 13);
  } else if (screen === 'win') {
    rect('#10142a', 0, 0, vw, vh, 0.88);
    text('YOU BEAT ROBO SMIRK!', mid, 40, 22, '#6ee7a0');
    image(dork[1 + Math.floor(clock * 4) % 2], mid - 24, vh - 68, DORK_W * 1.6, DORK_H * 1.6);
    text(`Batteries ${world.collected}/${world.totalBatteries}   Time ${Math.floor(world.time)}s   Lives lost ${world.deaths}`, mid, vh - 45);
    if (clock > 1.5) text('Tap to play again', mid, vh - 20);
  } else {
    drawHud();
    if (screen === 'paused') {
      rect('#000', 0, 0, vw, vh, 0.65);
      text('PAUSED', mid, vh / 2 - 14, 24);
      text('Tap to keep going', mid, vh / 2 + 16);
    }
  }
  // a phone held upright makes everything tiny
  if (view.height > view.width) text('Turn your phone sideways', mid, vh * 0.82, 20, '#ffd166');
}

function frame(now) {
  const dt = Math.min((now - (last || now)) / 1000, 0.1);
  last = now;
  clock += dt;
  if (screen === 'play') update(dt);
  draw();
  requestAnimationFrame(frame);
}
requestAnimationFrame(frame);

// offline play once installed; not available everywhere, so failure is fine
if ('serviceWorker' in navigator && location.protocol.startsWith('http')) {
  navigator.serviceWorker.register('sw.js').catch(() => {});
}

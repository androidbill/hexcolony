import test from 'node:test';
import assert from 'node:assert/strict';
import { World, newBoss, PLAYER_HP } from '../js/world.js';
import { TILE, SPIKES } from '../js/level.js';

const DT = 1 / 60;
const run = (w, seconds, c = {}) => { for (let i = 0; i < seconds / DT; i++) w.update(DT, c); };

test('the level can be finished on foot without dying', () => {
  const w = new World();
  let hold = 0, frames = 0;
  while (!w.boss && frames++ < 60 * 90) {
    const p = w.player;
    const col = Math.floor((p.x + p.w / 2) / TILE), row = Math.floor(p.y / TILE);
    let pit = true;
    for (let r = 0; r < row; r++) if (w.level.solid(col + 1, r)) pit = false;
    const wall = w.level.solid(col + 1, row) || w.level.solid(col + 1, row + 1);
    const spikes = [1, 2].some((i) => w.level.tile(col + i, row) === SPIKES);
    const roller = w.enemies.some((e) => e.kind === 'r' && e.x - p.x >= 0 && e.x - p.x <= 30);
    // don't hop an enemy when that would land right at the edge of a pit
    const edgeNear = [2, 3, 4, 5, 6].some((i) => !w.level.solid(col + i, row - 1) && !w.level.solid(col + i, row));
    if (p.onGround && (pit || wall || spikes || (roller && !edgeNear))) hold = 30;
    w.update(DT, { right: true, jump: hold-- > 0, shoot: w.time % 0.5 < 0.25 });
  }
  assert.ok(w.boss, `stuck at column ${Math.floor(w.player.x / TILE)}`);
  assert.equal(w.deaths, 0);
});

test('Robo Smirk can be beaten', () => {
  const w = new World();
  w.player.x = (w.level.arenaLeft + 3) * TILE;
  run(w, 0.1);
  let frames = 0;
  while (!w.won && w.boss && frames++ < 60 * 180) {
    const p = w.player;
    p.hp = PLAYER_HP;
    const face = w.boss.x + w.boss.w / 2 > p.x + p.w / 2 ? 1 : -1;
    w.update(DT, {
      right: face > 0 && p.facing < 0, left: face < 0 && p.facing > 0,
      jump: (p.onGround && frames % 30 === 0) || p.vy > 0, shoot: true,
    });
  }
  assert.ok(w.won, `Smirk still has ${w.boss?.hp}`);
});

test('dashing covers more ground than running', () => {
  const a = new World(), b = new World();
  run(a, 0.5); run(b, 0.5);
  run(a, 0.15, { right: true });
  run(b, 0.15, { right: true, dash: true });
  assert.ok(b.player.x > a.player.x + 10);
});

test('falling in a pit costs a life and returns to the checkpoint', () => {
  const w = new World();
  w.player.x = 29 * TILE;
  run(w, 3);
  assert.equal(w.deaths, 1);
  assert.equal(w.player.x, w.level.startCol * TILE);
});

test('Smirk is twice the size of Dork', () => {
  const w = new World(), smirk = newBoss(0, 0);
  assert.equal(smirk.w, w.player.w * 2);
  assert.equal(smirk.h, w.player.h * 2);
});

// The rules and physics. No drawing or sound here, so it runs in tests. y points up.
import { TILE, SPIKES, junkyard } from './level.js';

export const GRAVITY = 900, RUN_SPEED = 100, JUMP_SPEED = 330, MAX_FALL = 420;
export const DASH_SPEED = 260, DASH_TIME = 0.18, COYOTE = 0.09, BUFFER = 0.12;
export const PLAYER_HP = 6, BOSS_HP = 28;

const box = (x, y, w, h) => ({ x, y, w, h, vx: 0, vy: 0, onGround: false });
const cx = (b) => b.x + b.w / 2;
const overlaps = (a, b) => a.x < b.x + b.w && a.x + a.w > b.x && a.y < b.y + b.h && a.y + a.h > b.y;
const cell = (v) => Math.floor(v / TILE);

const newPlayer = (x, y) => Object.assign(box(x, y, 12, 28), {
  facing: 1, hp: PLAYER_HP, invulnerable: 0, coyote: 0, jumpBuffer: 0,
  dashTime: 0, dashCooldown: 0, airDashUsed: false, shotCooldown: 0, walk: 0,
});

const newEnemy = (kind, x, y) => Object.assign(box(x, y, 14, kind === 'r' ? 12 : 10), {
  kind, hp: kind === 'r' ? 2 : 1, dir: -1, age: 0, flash: 0, homeY: y,
});

/** Robo Smirk: the same build as his brother, twice the size. */
export const newBoss = (x, y) => Object.assign(box(x, y, 24, 56), {
  hp: BOSS_HP, facing: -1, move: 'wait', timer: 1.2, step: 0, shotsLeft: 0, flash: 0,
});

const newShot = (x, y, speed, fromBoss, size, life = 1.4) =>
  Object.assign(box(x, y, size, size * 0.7), { speed, fromBoss, life });

export class World {
  constructor(level = junkyard()) {
    this.level = level;
    this.player = newPlayer(level.startCol * TILE, level.startRow * TILE);
    this.enemies = [];
    this.shots = [];
    this.batteries = level.spawns.filter((s) => s.kind === 'B').map((s) => box(s.col * TILE + 4, s.row * TILE + 2, 8, 12));
    this.totalBatteries = this.batteries.length;
    this.boss = null;
    this.events = [];
    this.collected = 0;
    this.deaths = 0;
    this.time = 0;
    this.won = false;
    this.deadTimer = 0;
    this.checkpoint = level.startCol;
    this.previous = {};
    this.spawnEnemies();
  }

  spawnEnemies() {
    this.enemies = this.level.spawns.filter((s) => s.kind !== 'B').map((s) => newEnemy(s.kind, s.col * TILE, s.row * TILE));
  }

  /** controls: { left, right, jump, shoot, dash } booleans for what is held now. */
  update(dt, c) {
    this.events.length = 0;
    if (this.won) return;
    this.time += dt;
    if (this.deadTimer > 0) {
      this.deadTimer -= dt;
      if (this.deadTimer <= 0) this.respawn();
    } else {
      this.updatePlayer(dt, c);
      this.updateEnemies(dt);
      this.updateBoss(dt);
      this.updateShots(dt);
      this.collect();
    }
    this.previous = { ...c };
  }

  updatePlayer(dt, c) {
    const p = this.player, was = this.previous;
    p.invulnerable -= dt;
    p.shotCooldown -= dt;
    p.dashCooldown -= dt;
    p.coyote = p.onGround ? COYOTE : p.coyote - dt;
    p.jumpBuffer = c.jump && !was.jump ? BUFFER : p.jumpBuffer - dt;
    if (p.onGround) p.airDashUsed = false;

    const dir = (c.right ? 1 : 0) - (c.left ? 1 : 0);
    if (dir !== 0 && p.dashTime <= 0) p.facing = dir;

    if (c.dash && !was.dash && p.dashCooldown <= 0 && !p.airDashUsed) {
      p.dashTime = DASH_TIME;
      p.dashCooldown = 0.45;
      if (!p.onGround) p.airDashUsed = true;
      this.events.push('dash');
    }
    if (p.dashTime > 0) {
      p.dashTime -= dt;
      p.vx = p.facing * DASH_SPEED;
      p.vy = 0;
    } else {
      p.vx = dir * RUN_SPEED;
      p.vy = Math.max(p.vy - GRAVITY * dt, -MAX_FALL);
    }
    if (p.jumpBuffer > 0 && p.coyote > 0) {
      p.vy = JUMP_SPEED;
      p.jumpBuffer = 0;
      p.coyote = 0;
      p.dashTime = 0;
      this.events.push('jump');
    }
    // letting go early makes a short hop
    if (!c.jump && was.jump && p.vy > 0) p.vy *= 0.45;

    if (c.shoot && p.shotCooldown <= 0 && this.shots.filter((s) => !s.fromBoss).length < 3) {
      this.shots.push(newShot(p.facing > 0 ? p.x + p.w : p.x - 7, p.y + 13, p.facing * 260, false, 7));
      p.shotCooldown = 0.22;
      this.events.push('shoot');
    }

    this.move(p, dt);
    p.walk = p.vx !== 0 && p.onGround ? p.walk + dt : 0;

    // the arena doors shut behind you
    if (this.boss && p.x < this.level.arenaLeft * TILE) p.x = this.level.arenaLeft * TILE;

    const col = cell(cx(p));
    for (const cp of this.level.checkpoints) if (cp > this.checkpoint && col >= cp && p.onGround) this.checkpoint = cp;

    if (p.y < -32) this.die();
    else if (this.touchesSpikes(p)) this.hurt(2, -p.facing);

    if (!this.boss && !this.won && p.x > (this.level.arenaLeft + 2) * TILE) {
      this.boss = newBoss((this.level.arenaRight - 4) * TILE, 3 * TILE);
      this.events.push('bossStart');
    }
  }

  touchesSpikes(b) {
    const row = cell(b.y + 1);
    for (let c = cell(b.x + 1); c <= cell(b.x + b.w - 1); c++) {
      if (this.level.tile(c, row) === SPIKES && b.y < row * TILE + 8) return true;
    }
    return false;
  }

  hitsSolid(b) {
    for (let c = cell(b.x); c <= cell(b.x + b.w - 0.01); c++) {
      for (let r = cell(b.y); r <= cell(b.y + b.h - 0.01); r++) if (this.level.solid(c, r)) return true;
    }
    return false;
  }

  /** Moves one axis at a time and stops at solid tiles. */
  move(b, dt) {
    b.x += b.vx * dt;
    if (b.vx !== 0 && this.hitsSolid(b)) {
      const col = cell(b.vx > 0 ? b.x + b.w - 0.01 : b.x);
      b.x = b.vx > 0 ? col * TILE - b.w : (col + 1) * TILE;
    }
    b.onGround = false;
    b.y += b.vy * dt;
    if (b.vy !== 0 && this.hitsSolid(b)) {
      if (b.vy > 0) b.y = cell(b.y + b.h - 0.01) * TILE - b.h;
      else {
        b.y = (cell(b.y) + 1) * TILE;
        b.onGround = true;
      }
      b.vy = 0;
    }
  }

  updateEnemies(dt) {
    const p = this.player;
    for (const e of this.enemies) {
      // asleep until the player is near
      if (Math.abs(cx(e) - cx(p)) > 260) continue;
      e.age += dt;
      e.flash -= dt;
      if (e.kind === 'r') {
        const col = cell(e.dir > 0 ? e.x + e.w + 2 : e.x - 2), row = cell(e.y);
        const blocked = this.level.solid(col, row) || this.level.tile(col, row) === SPIKES;
        if (e.onGround && (blocked || !this.level.solid(col, row - 1))) e.dir = -e.dir;
        e.vx = e.dir * 30;
        e.vy = Math.max(e.vy - GRAVITY * dt, -MAX_FALL);
        this.move(e, dt);
      } else {
        e.x += Math.sign(cx(p) - cx(e)) * 22 * dt;
        e.y = e.homeY + Math.sin(e.age * 2.5) * 20;
      }
      if (overlaps(p, e)) this.hurt(1, cx(p) < cx(e) ? -1 : 1);
    }
  }

  updateBoss(dt) {
    const b = this.boss;
    if (!b) return;
    const p = this.player;
    b.flash -= dt;
    b.timer -= dt;
    const toPlayer = cx(p) < cx(b) ? -1 : 1;
    const angry = b.hp <= BOSS_HP / 2;
    const pace = angry ? 1.35 : 1;
    const wasAirborne = !b.onGround;
    const rest = (t) => { b.move = 'wait'; b.timer = t / pace; };
    const next = () => {
      // a fixed rotation, so the fight can be learned
      b.move = ['aim', 'crouch', 'walk', 'windup'][b.step++ % 4];
      b.facing = toPlayer;
      b.timer = b.move === 'walk' ? 1.2 : (b.move === 'crouch' ? 0.45 : 0.7) / pace;
    };

    b.vx = 0;
    if (b.move === 'wait') {
      if (b.timer <= 0) next();
    } else if (b.move === 'walk') {
      b.facing = toPlayer;
      b.vx = b.facing * 45 * pace;
      if (b.timer <= 0) next();
    } else if (b.move === 'aim') {
      if (b.timer <= 0) { b.move = 'shoot'; b.shotsLeft = angry ? 4 : 2; b.timer = 0; }
    } else if (b.move === 'shoot') {
      if (b.timer <= 0) {
        if (b.shotsLeft > 0) {
          // alternate high and low: jump the low ones, run under the high ones
          const y = b.y + (b.shotsLeft % 2 === 0 ? 8 : 34);
          this.shots.push(newShot(b.facing > 0 ? b.x + b.w : b.x - 12, y, b.facing * 120 * pace, true, 12, 4));
          b.shotsLeft--;
          b.timer = 0.55 / pace;
          this.events.push('shoot');
        } else rest(0.8);
      }
    } else if (b.move === 'crouch') {
      if (b.timer <= 0) { b.move = 'leap'; b.vy = 380; b.onGround = false; }
    } else if (b.move === 'leap') {
      b.vx = b.facing * 100 * pace;
    } else if (b.move === 'windup') {
      if (b.timer <= 0) { b.move = 'charge'; b.timer = 1.1; }
    } else if (b.move === 'charge') {
      b.vx = b.facing * 170 * pace;
      if (b.timer <= 0) rest(0.9);
    }
    b.vy = Math.max(b.vy - GRAVITY * dt, -MAX_FALL);
    this.move(b, dt);
    b.x = Math.min(Math.max(b.x, this.level.arenaLeft * TILE), this.level.arenaRight * TILE - b.w);

    if (b.move === 'leap' && wasAirborne && b.onGround) {
      this.events.push('slam');
      this.shots.push(newShot(b.x - 10, b.y, -140, true, 10), newShot(b.x + b.w, b.y, 140, true, 10));
      rest(0.9);
    }
    if (overlaps(p, b)) this.hurt(2, cx(p) < cx(b) ? -1 : 1);
  }

  updateShots(dt) {
    const keep = [];
    for (const s of this.shots) {
      s.x += s.speed * dt;
      s.life -= dt;
      if (s.life <= 0 || this.level.solid(cell(cx(s)), cell(s.y + s.h / 2))) continue;
      if (s.fromBoss) {
        if (overlaps(s, this.player) && this.player.dashTime <= 0) { this.hurt(1, Math.sign(s.speed)); continue; }
      } else {
        const e = this.enemies.find((o) => overlaps(s, o));
        if (e) {
          e.flash = 0.12;
          if (--e.hp <= 0) this.enemies.splice(this.enemies.indexOf(e), 1);
          this.events.push('hit');
          continue;
        }
        if (this.boss && overlaps(s, this.boss)) {
          this.boss.flash = 0.12;
          this.events.push('bossHurt');
          if (--this.boss.hp <= 0) return this.win();
          continue;
        }
      }
      keep.push(s);
    }
    this.shots = keep;
  }

  collect() {
    const p = this.player;
    const left = this.batteries.filter((b) => !overlaps(p, b));
    if (left.length === this.batteries.length) return;
    this.collected += this.batteries.length - left.length;
    this.batteries = left;
    // every fifth battery repairs one bar
    if (this.collected % 5 === 0) p.hp = Math.min(PLAYER_HP, p.hp + 1);
    this.events.push('battery');
  }

  hurt(damage, knock) {
    const p = this.player;
    // dashing slips through anything that is not the floor
    if (p.invulnerable > 0 || p.dashTime > 0 || this.deadTimer > 0) return;
    p.hp -= damage;
    p.invulnerable = 1.2;
    p.vy = 150;
    p.x += knock * 6;
    if (this.hitsSolid(p)) p.x -= knock * 6;
    this.events.push('hurt');
    if (p.hp <= 0) this.die();
  }

  die() {
    if (this.deadTimer > 0) return;
    this.deaths++;
    this.deadTimer = 1.2;
    this.events.push('die');
  }

  respawn() {
    this.deadTimer = 0;
    this.player = newPlayer(this.checkpoint * TILE, 3 * TILE);
    this.player.invulnerable = 1;
    this.boss = null;
    this.shots = [];
    this.spawnEnemies();
  }

  win() {
    this.won = true;
    this.shots = [];
    this.events.push('win');
  }
}

// Bleeps and a background tune made with Web Audio, so there are no audio files.
// Phones only allow sound after a tap, so start() is called from one.
let ctx = null, timer = null, step = 0, next = 0;

const MELODY = [64, 0, 67, 69, 0, 67, 64, 62, 60, 0, 64, 67, 69, 0, 72, 0,
  71, 0, 67, 64, 0, 67, 71, 72, 74, 72, 71, 67, 69, 0, 0, 0];
const BASS = [45, 45, 41, 41, 43, 43, 40, 40];
const hz = (midi) => 440 * 2 ** ((midi - 69) / 12);

function tone(from, to, seconds, volume = 0.12, type = 'square', at = ctx.currentTime) {
  const osc = ctx.createOscillator(), gain = ctx.createGain();
  osc.type = type;
  osc.frequency.setValueAtTime(from, at);
  osc.frequency.exponentialRampToValueAtTime(to, at + seconds);
  gain.gain.setValueAtTime(volume, at);
  gain.gain.exponentialRampToValueAtTime(0.001, at + seconds);
  osc.connect(gain).connect(ctx.destination);
  osc.start(at);
  osc.stop(at + seconds);
}

const EFFECTS = {
  jump: () => tone(220, 620, 0.14),
  shoot: () => tone(900, 300, 0.08, 0.08),
  dash: () => tone(200, 70, 0.16, 0.16, 'sawtooth'),
  hit: () => tone(300, 110, 0.1, 0.14, 'sawtooth'),
  hurt: () => tone(400, 100, 0.25, 0.18),
  battery: () => tone(880, 1760, 0.1),
  bossStart: () => tone(110, 50, 0.9, 0.25, 'sawtooth'),
  bossHurt: () => tone(180, 90, 0.09, 0.16),
  slam: () => tone(90, 30, 0.35, 0.3, 'sawtooth'),
  die: () => tone(600, 40, 0.9, 0.2),
  win: () => [60, 64, 67, 72].forEach((n, i) => tone(hz(n), hz(n), 0.3, 0.15, 'square', ctx.currentTime + i * 0.16)),
};

// queue notes a little ahead of time so the beat stays steady
function schedule() {
  while (next < ctx.currentTime + 0.3) {
    const i = step % MELODY.length;
    if (MELODY[i]) tone(hz(MELODY[i]), hz(MELODY[i]), 0.14, 0.035, 'square', next);
    tone(hz(BASS[i >> 2]), hz(BASS[i >> 2]), 0.14, 0.09, 'triangle', next);
    next += 0.15;
    step++;
  }
}

export function start() {
  const Audio = window.AudioContext || window.webkitAudioContext;
  if (!Audio) return;
  ctx ||= new Audio();
  ctx.resume();
  if (!timer) {
    next = ctx.currentTime + 0.05;
    timer = setInterval(schedule, 100);
  }
}

export function stop() {
  clearInterval(timer);
  timer = null;
}

export const play = (name) => { if (ctx) EFFECTS[name]?.(); };

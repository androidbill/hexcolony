// All art is drawn in code. The brothers are traced from the pencil drawing of Robo Dork,
// so the points in robot() are in that drawing's own coordinates.
const LEFT = 90, TOP = 225, WIDE = 1180, TALL = 1680;
export const DORK_W = 30;
export const DORK_H = DORK_W * TALL / WIDE;

function canvas(w, h) {
  const c = document.createElement('canvas');
  c.width = Math.ceil(w);
  c.height = Math.ceil(h);
  return c;
}

/**
 * One of the brothers, facing left as drawn. scale is canvas pixels per world pixel of
 * Dork; step 1 or 2 lifts a foot.
 */
export function robot(scale, evil, step) {
  const k = DORK_W * scale / WIDE;
  const c = canvas(WIDE * k, TALL * k);
  const g = c.getContext('2d');
  g.scale(k, k);
  g.translate(-LEFT, -TOP);
  g.lineJoin = g.lineCap = 'round';

  const ink = evil ? '#140a1e' : '#1b2038';
  const body = evil ? '#6b4c86' : '#b9c4d6';
  const limb = evil ? '#553a6e' : '#93a0b8';

  const shape = (fill, ...pts) => {
    g.beginPath();
    for (let i = 0; i < pts.length; i += 2) g.lineTo(pts[i], pts[i + 1]);
    g.closePath();
    g.fillStyle = fill; g.fill();
    g.strokeStyle = ink; g.lineWidth = 24; g.stroke();
  };
  const line = (color, width, ...pts) => {
    g.beginPath();
    for (let i = 0; i < pts.length; i += 2) g.lineTo(pts[i], pts[i + 1]);
    g.strokeStyle = color; g.lineWidth = width; g.stroke();
  };
  const circle = (fill, x, y, r, width = 22) => {
    g.beginPath();
    g.arc(x, y, r, 0, Math.PI * 2);
    g.fillStyle = fill; g.fill();
    g.strokeStyle = ink; g.lineWidth = width; g.stroke();
  };

  // legs and boots
  const a = step === 1 ? 70 : 0, b = step === 2 ? 70 : 0;
  shape(limb, 685, 1290, 798, 1290, 782, 1700 - a, 790, 1810 - a, 690, 1860 - a, 575, 1780 - a, 600, 1730 - a, 682, 1700 - a, 668, 1620 - a);
  shape(limb, 845, 1290, 880, 1300, 1000, 1675 - b, 1085, 1655 - b, 1165, 1795 - b, 970, 1890 - b, 915, 1760 - b, 868, 1500);

  // the straight arm (his blaster), the bent arm and the block hands
  shape(limb, 205, 1088, 615, 935, 615, 1022, 225, 1135);
  shape(limb, 872, 965, 1000, 1070, 1105, 975, 1135, 1045, 1012, 1162, 872, 1072);
  shape(body, 118, 1050, 178, 1022, 245, 1220, 185, 1248);
  line(ink, 22, 130, 1098, 200, 1110);
  line(ink, 22, 150, 1178, 222, 1160);
  shape(body, 1088, 885, 1168, 840, 1240, 1045, 1148, 1072);
  line(ink, 22, 1135, 865, 1190, 960);
  line(ink, 22, 1115, 995, 1222, 962);

  // chest and its three buttons
  shape(body, 620, 880, 870, 905, 872, 1100, 905, 1290, 750, 1278, 628, 1300);
  circle(evil ? '#ff3b3b' : '#4de1ff', 718, 1012, 62);
  circle(evil ? '#ff8a3d' : '#ffd166', 702, 1186, 30);
  circle(evil ? '#ff8a3d' : '#6ee7a0', 842, 1140, 30);

  // antenna with its red ball
  line(ink, 40, 832, 580, 912, 330);
  circle('#e8323c', 945, 302, 68);

  // the square head
  shape(body, 575, 548, 1035, 640, 1045, 942, 498, 868);

  // big round eyes, one bigger than the other
  const eye = evil ? '#ff3b3b' : '#f4fbff';
  circle(eye, 673, 643, 70);
  circle(eye, 924, 694, 58);
  circle(ink, 650, 646, 16, 6);
  circle(ink, 902, 702, 16, 6);

  // the shield-shaped voice box with its lines
  shape(evil ? '#2b1b3d' : '#3a4157', 675, 748, 858, 776, 932, 896, 596, 862);
  const trim = evil ? '#ff8a3d' : '#ffd166';
  line(trim, 24, 712, 770, 708, 860);
  line(trim, 24, 788, 782, 778, 872);

  if (evil) {
    line(ink, 46, 590, 545, 760, 625);
    line(ink, 46, 1012, 628, 850, 662);
    line('#ff8a3d', 30, 625, 832, 700, 858, 800, 848, 915, 800); // the smirk
  }
  return c;
}

const COLORS = {
  k: '#1b2038', w: '#f4fbff', g: '#8a93a6', d: '#555e75', r: '#e8323c', y: '#ffd166',
  o: '#ff8a3d', c: '#4de1ff', n: '#6ee7a0', b: '#7a5236', B: '#5a3a28',
};

/** Small sprites are typed out as rows of characters. */
function sprite(rows) {
  const c = canvas(rows[0].length, rows.length);
  const g = c.getContext('2d');
  rows.forEach((row, y) => [...row].forEach((ch, x) => {
    if (COLORS[ch]) { g.fillStyle = COLORS[ch]; g.fillRect(x, y, 1, 1); }
  }));
  return c;
}

export const tiles = () => ({
  battery: sprite([
    '..kkkk..', '..kggk..', 'kkkkkkkk', 'knnnnnnk', 'knnwwnnk', 'knnwnnnk',
    'knwwwwnk', 'knnnwnnk', 'knnwwnnk', 'knnnnnnk', 'knnnnnnk', 'kkkkkkkk']),
  roller: sprite([
    '....kkkkkk....', '..kkddddddkk..', '.kddddddddddk.', '.kdrrddddrrdk.',
    'kddrrddddrrddk', 'kddddddddddddk', 'kyyyyyyyyyyyyk', 'kkkkkkkkkkkkkk',
    '.kggk.kk.kggk.', 'kgkkgk..kgkkgk', 'kgkkgk..kgkkgk', '.kggk....kggk.']),
  drone: sprite([
    'kkkkk....kkkkk', '...k......k...', '...kkkkkkkk...', '..kddddddddk..', '.kddkkkkkkddk.',
    '.kddkrrrrkddk.', '.kddkkkkkkddk.', '..kddddddddk..', '...kkkkkkkk...', '....kk..kk....']),
  ground: sprite([
    'gggggggggggggggg', 'gwgggwgggggwgggg', 'dddddddddddddddd', 'kkkkkkkkkkkkkkkk',
    'bbbbbbbbkbbbbbbb', 'bbbbbbbbkbbbbbbb', 'bbbobbbbkbbbbbbb', 'bbbbbbbbkbbbbdbb',
    'kkkkkkkkkkkkkkkk', 'bbbkbbbbbbbbkbbb', 'bbbkbbbbbbbbkbbb', 'bbbkbbdbbbbbkbbb',
    'bbbkbbbbbbbbkbbb', 'kkkkkkkkkkkkkkkk', 'BBBBBBBBkBBBBBBB', 'BBBBBBBBkBBBBBBB']),
  // what is under the top layer: plain brick, no rail
  fill: sprite([
    'bbbbbbbbkbbbbbbb', 'bbbbbbbbkbbbbbbb', 'bbbbbbbbkbbbbbbb', 'kkkkkkkkkkkkkkkk',
    'bbbkbbbbbbbbkbbb', 'bbbkbbbbbbbbkbbb', 'bbbkbbbbbbbbkbbb', 'kkkkkkkkkkkkkkkk',
    'BBBBBBBBkBBBBBBB', 'BBBBBBBBkBBBBBBB', 'BBBBBBBBkBBBBBBB', 'kkkkkkkkkkkkkkkk',
    'BBBkBBBBBBBBkBBB', 'BBBkBBBBBBBBkBBB', 'BBBkBBBBBBBBkBBB', 'kkkkkkkkkkkkkkkk']),
  platform: sprite([
    'kkkkkkkkkkkkkkkk', 'yyyykkkkyyyykkkk', 'yyykkkkyyyykkkky', 'yykkkkyyyykkkkyy',
    'kkkkkkkkkkkkkkkk', 'gggggggggggggggg', 'gkggggggggggggkg', 'gggggggggggggggg',
    'dddddddddddddddd', 'kkkkkkkkkkkkkkkk', '..k..........k..', '...k........k...',
    '....k......k....', '.....k....k.....', '......k..k......', '.......kk.......']),
  spikes: sprite([
    '...w.......w....', '...w.......w....', '..wgg.....wgg...', '..wgg.....wgg...',
    '.wgggd...wgggd..', '.wgggd...wgggd..', 'wgggggd.wgggggd.', 'dddddddddddddddd']),
});

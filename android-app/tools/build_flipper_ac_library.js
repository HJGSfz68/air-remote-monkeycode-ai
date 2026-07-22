const fs = require('fs');
const path = require('path');

const sourceRoot = process.argv[2];
const outputPath = process.argv[3];

const brandNames = {
  Chigo: '志高',
  Daikin: '大金',
  Electrolux: '伊莱克斯',
  Fujitsu: '富士通',
  GREE: '格力',
  Haier: '海尔',
  Hisense: '海信',
  Hitachi: '日立',
  Kelon: '科龙',
  LG: 'LG',
  Midea: '美的',
  Mitsubishi: '三菱',
  Panasonic: '松下',
  Samsung: '三星',
  Sharp: '夏普',
  TCL: 'TCL',
  Toshiba: '东芝',
  Tosot: '大松',
  Xiaomi: '小米',
};

const priorityBrands = Object.keys(brandNames);

if (!sourceRoot || !outputPath) {
  throw new Error('Usage: node build_flipper_ac_library.js <ACs directory> <output.tsv>');
}

function walk(directory) {
  return fs.readdirSync(directory, { withFileTypes: true }).flatMap((entry) => {
    const entryPath = path.join(directory, entry.name);
    return entry.isDirectory() ? walk(entryPath) : entryPath.endsWith('.ir') ? [entryPath] : [];
  });
}

function parseSignals(filePath) {
  const signals = [];
  let current = null;

  for (const line of fs.readFileSync(filePath, 'utf8').split(/\r?\n/)) {
    const match = line.match(/^([a-z_]+):\s*(.*)$/i);
    if (!match) continue;
    const [, key, value] = match;
    if (key === 'name') {
      if (current) signals.push(current);
      current = { name: value };
    } else if (current) {
      current[key] = value;
    }
  }
  if (current) signals.push(current);
  return signals.map(materializeSignal).filter(Boolean);
}

function hexByte(value) {
  return Number.parseInt(value, 16);
}

function necPattern(protocol, addressText, commandText) {
  const addressBytes = addressText.trim().split(/\s+/).map(hexByte);
  const command = hexByte(commandText.trim().split(/\s+/)[0]);
  if (addressBytes.some(Number.isNaN) || Number.isNaN(command)) return null;

  const bytes = protocol === 'NECext'
    ? [addressBytes[0], addressBytes[1], command, command ^ 0xff]
    : [addressBytes[0], addressBytes[0] ^ 0xff, command, command ^ 0xff];
  const durations = [9000, 4500];
  for (const byte of bytes) {
    for (let bit = 0; bit < 8; bit++) {
      durations.push(560, ((byte >> bit) & 1) === 1 ? 1690 : 560);
    }
  }
  durations.push(560);
  return durations.join(' ');
}

function materializeSignal(signal) {
  if (signal.type === 'raw' && signal.frequency && signal.data) return signal;
  if (signal.type !== 'parsed' || !['NEC', 'NECext'].includes(signal.protocol)) return null;
  const data = necPattern(signal.protocol, signal.address || '', signal.command || '');
  return data ? { ...signal, frequency: '38000', data } : null;
}

function normalized(name) {
  return name.toLowerCase().replace(/[^a-z0-9]+/g, '_').replace(/^_|_$/g, '');
}

function pick(signals, exactNames, patterns) {
  for (const exactName of exactNames) {
    const signal = signals.find((candidate) => normalized(candidate.name) === exactName);
    if (signal) return signal;
  }
  for (const pattern of patterns) {
    const signal = signals.find((candidate) => pattern.test(normalized(candidate.name)));
    if (signal) return signal;
  }
  return null;
}

function signalData(signal) {
  return signal ? signal.data.trim().replace(/\s+/g, ' ') : '';
}

const rows = [];
for (const filePath of walk(sourceRoot).sort()) {
  const signals = parseSignals(filePath);
  if (signals.length === 0) continue;

  const power = pick(signals,
    ['power', 'power_toggle', 'on_off', 'onoff', 'off', 'on'],
    [/^power/, /^off(?:_|$)/, /^on(?:_|$)/]);
  if (!power) continue;

  const cool = pick(signals,
    ['quick_cool', 'turbo_cool', 'cool_16', 'cool_18', 'cool_20'],
    [/^cool.*(?:16|18|20)(?:_|$)/, /^cool(?:_|$)/]);
  const heat = pick(signals,
    ['quick_heat', 'turbo_heat', 'heat_30', 'heat_28', 'heat_26'],
    [/^heat.*(?:30|28|26)(?:_|$)/, /^heat(?:_|$)/]);
  const mode = pick(signals, ['mode'], [/^mode(?:_|$)/]);
  const fan = pick(signals, ['fan', 'fan_speed', 'speed'], [/^fan(?:_|$)/, /^speed(?:_|$)/]);
  const tempUp = pick(signals,
    ['temp_up', 'temp_plus', 'temperature_up', 'temperature_plus'],
    [/^temp.*(?:up|plus)$/]);
  const tempDown = pick(signals,
    ['temp_down', 'temp_minus', 'temperature_down', 'temperature_minus'],
    [/^temp.*(?:down|minus)$/]);
  const vertical = pick(signals,
    ['swing', 'swing_vertical', 'vertical_swing', 'up_down'],
    [/(?:vertical|up_down).*swing/, /^swing(?:_|$)/]);
  const horizontal = pick(signals,
    ['swing_horizontal', 'horizontal_swing', 'left_right'],
    [/(?:horizontal|left_right).*swing/]);

  const relativePath = path.relative(sourceRoot, filePath).replace(/\\/g, '/');
  const [brand, ...modelParts] = relativePath.replace(/\.ir$/i, '').split('/');
  const displayBrand = brandNames[brand] ? `${brandNames[brand]}（${brand}）` : brand;
  const displayName = `${displayBrand} / ${modelParts.join(' / ')}`;
  rows.push({ brand, data: [
    displayName,
    power.frequency,
    signalData(power),
    signalData(cool),
    signalData(heat),
    signalData(mode),
    signalData(fan),
    signalData(tempUp),
    signalData(tempDown),
    signalData(vertical),
    signalData(horizontal),
  ].join('\t') });
}

rows.sort((left, right) => {
  const leftPriority = priorityBrands.indexOf(left.brand);
  const rightPriority = priorityBrands.indexOf(right.brand);
  if (leftPriority !== rightPriority) {
    if (leftPriority === -1) return 1;
    if (rightPriority === -1) return -1;
    return leftPriority - rightPriority;
  }
  return left.data.localeCompare(right.data, 'zh-CN');
});

const header = [
  '# source: Lucaslhm/Flipper-IRDB ACs raw signals',
  '# name\tfrequency\tpower\tquick_cool\tquick_heat\tmode\tfan\ttemp_up\ttemp_down\tvertical\thorizontal',
];
fs.writeFileSync(outputPath, `${header.concat(rows.map((row) => row.data)).join('\n')}\n`);
console.log(`Generated ${rows.length} code sets at ${outputPath}`);

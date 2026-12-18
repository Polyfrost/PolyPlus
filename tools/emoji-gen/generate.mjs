// Emoji asset generator for PolyPlus chat emoji.
//
// Produces (into src/main/resources/assets/polyplus):
//   font/emoji.json                - MC bitmap font provider (PUA codepoints -> atlas)
//   textures/emoji/emoji_0.png     - the packed atlas
//   emoji/shortcodes.json          - { alias -> PUA glyph string } consumed by EmojiRegistry
//   ../minecraft/font/default.json - 1.8.9 only: badge.json plus the atlas on BMP PUA codepoints
//
// Run once and commit the outputs; not part of the Gradle build.
//   node generate.mjs
//
// Skin-tone variations are ignored (base emoji only).

import sharp from 'sharp';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import fs from 'node:fs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const DS_ROOT = path.join(HERE, 'node_modules', 'emoji-datasource-twitter');
const data = JSON.parse(fs.readFileSync(path.join(DS_ROOT, 'emoji.json'), 'utf8'));
const IMG_DIR = path.join(DS_ROOT, 'img', 'twitter', '64');
const readEmojibase = (preset) => JSON.parse(fs.readFileSync(
  path.join(HERE, 'node_modules', 'emojibase-data', 'en', 'shortcodes', `${preset}.json`), 'utf8',
));
const EMOJIBASE_SHORTCODES = ['joypixels', 'github'].map(readEmojibase);
const EMOJIBASE_CLDR = readEmojibase('cldr');

const OUT_ASSETS = path.resolve(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'polyplus');
const OUT_FONT = path.join(OUT_ASSETS, 'font', 'emoji.json');
// MC prepends "textures/" to a bitmap provider's `file`, so the atlas must live
// under assets/polyplus/textures/. shortcodes.json is our own data file (loaded
// from the classpath by EmojiRegistry), so it can live anywhere.
const OUT_ATLAS = path.join(OUT_ASSETS, 'textures', 'emoji', 'emoji_0.png');
const OUT_EMOJI_DIR = path.join(OUT_ASSETS, 'emoji');
const OUT_SHORTCODES = path.join(OUT_EMOJI_DIR, 'shortcodes.json');
const OUT_SHORTCODES_EXTRA = path.join(OUT_EMOJI_DIR, 'shortcodes_extra.json');
const OUT_UNICODE = path.join(OUT_EMOJI_DIR, 'unicode.json');
const OUT_LEGACY_FONT = path.resolve(OUT_ASSETS, '..', 'minecraft', 'font', 'default.json');
const BADGE_FONT = path.join(OUT_ASSETS, 'font', 'badge.json');
const FONT_FILE_REF = 'polyplus:emoji/emoji_0.png'; // resolves to textures/emoji/emoji_0.png

// --- atlas / font tuning ---------------------------------------------------
const CELL = 40;        // source cell size in the atlas (px)
const COLS = 51;        // atlas columns  (COLS*CELL must stay <= 2048)
const FONT_HEIGHT = 9;  // in-game glyph height on ~8px chat text
const FONT_ASCENT = 8;
const PUA_START = 0xF0000; // Supplementary PUA-A; avoids badge font E000/E001
const LEGACY_PUA_START = 0xF100;
const LEGACY_PUA_END = 0xF8FF;
const MAX_ATLAS_PX = 2048;

const withImg = data.filter((e) => e.has_img_twitter && e.category !== 'Component');
const bySortOrder = (a, b) => a.sort_order - b.sort_order;

const ALIAS = /^[a-z0-9_+\-]+$/;
const bareHex = (unified) => unified.split('-').filter((h) => h !== 'FE0F' && h !== 'FE0E').join('-');
// 1-2 letter aliases (:a:, :de:, :ok:) turn plain text like a:b:c into emoji, so only the ones players
// already had are kept. Emoji left without an alias get their CLDR name (:a_button_blood_type:).
const KEPT_SHORT = new Set(['+1', '-1', 'on', 'ox', 'v', 'wc', 'fu', 'om']);
const tooShort = (alias) => alias.length <= 2 && !KEPT_SHORT.has(alias);
const extraAliases = (e) => {
  const out = [];
  for (const presets of EMOJIBASE_SHORTCODES) {
    const codes = presets[e.unified] ?? presets[bareHex(e.unified)];
    if (codes !== undefined) out.push(...[].concat(codes));
  }
  return out.filter((alias) => ALIAS.test(alias) && !e.short_names.includes(alias) && !tooShort(alias));
};

const selected = [];
const seenUnified = new Set();
for (const e of [...withImg].sort(bySortOrder)) {
  if (seenUnified.has(e.unified)) continue;
  seenUnified.add(e.unified);
  selected.push(e);
}

console.log(`selected ${selected.length} emoji`);

const rows = Math.ceil(selected.length / COLS);
const atlasW = COLS * CELL;
const atlasH = rows * CELL;
if (atlasW > MAX_ATLAS_PX || atlasH > MAX_ATLAS_PX) {
  throw new Error(`atlas ${atlasW}x${atlasH} exceeds ${MAX_ATLAS_PX}px; lower caps or CELL/COLS`);
}
console.log(`atlas ${atlasW}x${atlasH} (${COLS}x${rows} cells @ ${CELL}px)`);
if (LEGACY_PUA_START + selected.length - 1 > LEGACY_PUA_END) {
  throw new Error(`${selected.length} emoji overflow the 1.8.9 PUA range`);
}

// Build atlas + maps.
const composites = [];
const shortcodes = {};       // alias -> glyph string
const unicodeMap = {};       // actual emoji string (unicode) -> glyph string
const charsGrid = [];        // rows of concatenated codepoint strings
const legacyCharsGrid = [];
let rowBuf = '';
let legacyRowBuf = '';

for (let i = 0; i < selected.length; i++) {
  const e = selected[i];
  const cp = PUA_START + i;
  const glyph = String.fromCodePoint(cp);
  for (const alias of e.short_names) {
    if (tooShort(alias)) continue;
    if (shortcodes[alias] === undefined) shortcodes[alias] = glyph;
  }
  if (!Object.values(shortcodes).includes(glyph)) {
    const cldr = [].concat(EMOJIBASE_CLDR[e.unified] ?? EMOJIBASE_CLDR[bareHex(e.unified)] ?? [])
      .find((alias) => ALIAS.test(alias) && !tooShort(alias) && shortcodes[alias] === undefined);
    if (cldr !== undefined) shortcodes[cldr] = glyph;
  }
  // The actual emoji character(s) from the unified codepoint sequence.
  const emojiStr = e.unified.split('-').map((h) => String.fromCodePoint(parseInt(h, 16))).join('');
  unicodeMap[emojiStr] = glyph;
  const col = i % COLS;
  const row = (i - col) / COLS;
  composites.push({
    input: await sharp(path.join(IMG_DIR, e.image))
      .resize(CELL, CELL, { fit: 'contain', background: { r: 0, g: 0, b: 0, alpha: 0 } })
      .png()
      .toBuffer(),
    left: col * CELL,
    top: row * CELL,
  });
  rowBuf += glyph;
  legacyRowBuf += String.fromCharCode(LEGACY_PUA_START + i);
  if (col === COLS - 1) {
    charsGrid.push(rowBuf);
    legacyCharsGrid.push(legacyRowBuf);
    rowBuf = '';
    legacyRowBuf = '';
  }
}
const extraShortcodes = {};
selected.forEach((e, i) => {
  const glyph = String.fromCodePoint(PUA_START + i);
  for (const alias of extraAliases(e)) {
    if (shortcodes[alias] === undefined && extraShortcodes[alias] === undefined) {
      extraShortcodes[alias] = glyph;
    }
  }
});
if (selected.length % COLS !== 0) {
  // Pad the final row to a full COLS *codepoints* with U+0000, which MC's bitmap
  // provider treats as an empty (no-glyph) cell. Count codepoints, not UTF-16
  // units: our PUA glyphs are supplementary, so each is 2 code units but 1
  // codepoint, and every row must have exactly COLS codepoints.
  const pad = COLS - (selected.length % COLS);
  rowBuf += '\u0000'.repeat(pad);
  charsGrid.push(rowBuf);
  legacyRowBuf += '\u0000'.repeat(pad);
  legacyCharsGrid.push(legacyRowBuf);
}

fs.mkdirSync(path.dirname(OUT_ATLAS), { recursive: true });
fs.mkdirSync(OUT_EMOJI_DIR, { recursive: true });
fs.mkdirSync(path.dirname(OUT_FONT), { recursive: true });

await sharp({ create: { width: atlasW, height: atlasH, channels: 4, background: { r: 0, g: 0, b: 0, alpha: 0 } } })
  .composite(composites)
  .png()
  .toFile(OUT_ATLAS);
console.log(`wrote ${path.relative(process.cwd(), OUT_ATLAS)}`);

const fontJson = {
  providers: [
    {
      type: 'bitmap',
      file: FONT_FILE_REF,
      ascent: FONT_ASCENT,
      height: FONT_HEIGHT,
      chars: charsGrid,
    },
  ],
};
fs.writeFileSync(OUT_FONT, JSON.stringify(fontJson, null, 2) + '\n');
console.log(`wrote ${path.relative(process.cwd(), OUT_FONT)}`);

const legacyFontJson = {
  providers: [
    ...JSON.parse(fs.readFileSync(BADGE_FONT, 'utf8')).providers,
    { ...fontJson.providers[0], chars: legacyCharsGrid },
  ],
};
fs.mkdirSync(path.dirname(OUT_LEGACY_FONT), { recursive: true });
fs.writeFileSync(OUT_LEGACY_FONT, JSON.stringify(legacyFontJson, null, 2) + '\n');
console.log(`wrote ${path.relative(process.cwd(), OUT_LEGACY_FONT)}`);

// Sort shortcodes alphabetically for stable diffs.
const sortedShort = Object.fromEntries(Object.entries(shortcodes).sort(([a], [b]) => (a < b ? -1 : 1)));
fs.writeFileSync(OUT_SHORTCODES, JSON.stringify(sortedShort, null, 0) + '\n');
console.log(`wrote ${path.relative(process.cwd(), OUT_SHORTCODES)} (${Object.keys(sortedShort).length} aliases)`);

const sortedExtra = Object.fromEntries(Object.entries(extraShortcodes).sort(([a], [b]) => (a < b ? -1 : 1)));
fs.writeFileSync(OUT_SHORTCODES_EXTRA, JSON.stringify(sortedExtra, null, 0) + '\n');
console.log(`wrote ${path.relative(process.cwd(), OUT_SHORTCODES_EXTRA)} (${Object.keys(sortedExtra).length} aliases)`);

// Unicode map: emoji-presentation sequences, plus the text-default symbols in BARE_TEXT_DEFAULT,
// also match without U+FE0F. Every other text-default symbol (©, ™, ♠, keycaps) needs U+FE0F, so
// plain text keeps it. Longer keys win at match time.
const BARE_TEXT_DEFAULT = new Set([
  '1F336', '1F396', '1F397', '1F399', '1F39A', '1F39B', '1F39F', '1F3D4', '1F3D5', '1F3D6',
  '1F3D7', '1F3D8', '1F3D9', '1F3DA', '1F3DB', '1F3DC', '1F3DD', '1F3DE', '1F3DF', '1F43F',
  '1F441', '1F549', '1F54A', '1F573', '1F576', '1F590', '1F5E8', '1F5EF', '1F5FA', '1F6CD',
  '2194', '2195', '2196', '2197', '2198', '2199', '21A9', '21AA', '23CF', '23ED',
  '23EE', '23EF', '23F8', '23F9', '23FA', '25B6', '25C0', '260E', '261D', '2620',
  '2622', '2623', '2626', '262A', '262E', '262F', '2638', '2639', '263A', '2640',
  '2642', '269B', '26A0', '26D1', '26E9', '26F0', '270C', '270D', '271D', '2721',
  '2763', '2764', '27A1', '2934', '2935', '2B05', '2B06', '2B07',
]);
const FE0F = String.fromCodePoint(0xFE0F);
const ZWJ = '\u200D';
const toHex = (seq) => [...seq].map((c) => c.codePointAt(0).toString(16).toUpperCase()).join('-');
const matchesBare = (seq) => seq.includes(FE0F) || seq.includes(ZWJ)
  || /^\p{Emoji_Presentation}/u.test(seq) || BARE_TEXT_DEFAULT.has(toHex(seq));
for (const [emoji, glyph] of Object.entries({ ...unicodeMap })) {
  if (!matchesBare(emoji)) delete unicodeMap[emoji];
  if (emoji.includes(FE0F)) {
    const bare = emoji.split(FE0F).join('');
    if (bare.length > 0 && matchesBare(bare) && unicodeMap[bare] === undefined) unicodeMap[bare] = glyph;
  }
}
// Sort keys by length descending so callers matching this map try longer (ZWJ) sequences first.
const sortedUnicode = Object.fromEntries(
  Object.entries(unicodeMap).sort(([a], [b]) => b.length - a.length || (a < b ? -1 : 1)),
);
fs.writeFileSync(OUT_UNICODE, JSON.stringify(sortedUnicode, null, 0) + '\n');
console.log(`wrote ${path.relative(process.cwd(), OUT_UNICODE)} (${Object.keys(sortedUnicode).length} sequences)`);

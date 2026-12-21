// Exam Papers – the teacher's own class lists ("My classes"), for teachers who do not use Teaching Companion,
// and reading names from Excel (.xlsx), CSV or text files. Runs in the main process.
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

// ---------------------------------------------------------------- saved lists
function load(file) {
  try { const o = JSON.parse(fs.readFileSync(file, 'utf8')); if (Array.isArray(o.classes)) return o; } catch (e) { }
  return { classes: [] };
}
/** Saves whole, then swaps, so a crash never leaves half a file; yesterday's copy is kept next to it. */
function save(file, data) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  const day = new Date().toISOString().slice(0, 10);
  const bak = file.replace(/\.json$/, `-copy-${day}.json`);
  if (fs.existsSync(file) && !fs.existsSync(bak)) try { fs.copyFileSync(file, bak); } catch (e) { }
  for (const f of fs.readdirSync(path.dirname(file)).filter(f => /^my-classes-copy-.*\.json$/.test(f)).sort().slice(0, -7))
    try { fs.unlinkSync(path.join(path.dirname(file), f)); } catch (e) { }
  const tmp = file + '.tmp';
  fs.writeFileSync(tmp, JSON.stringify(data, null, 1), 'utf8');
  fs.renameSync(tmp, file);
}

// ---------------------------------------------------------------- reading files
/** Rows of cells (strings) from an .xlsx, .csv or .txt file: the first sheet of a workbook. */
function readRows(file) {
  const ext = path.extname(file).toLowerCase();
  if (ext === '.xlsx' || ext === '.xlsm') return xlsxRows(fs.readFileSync(file));
  if (ext === '.xls') throw new Error('This is an old Excel file (.xls). Open it in Excel or ONLYOFFICE and save it as .xlsx, then import that.');
  let text = fs.readFileSync(file);
  text = (text[0] === 0xFF && text[1] === 0xFE) ? text.toString('utf16le') : text.toString('utf8');
  text = text.replace(/^﻿/, '');
  const lines = text.split(/\r?\n/).filter(l => l.trim());
  const sep = [';', '\t', ','].find(s => lines.slice(0, 10).filter(l => l.includes(s)).length >= Math.min(3, lines.length)) || null;
  return lines.map(l => sep ? splitCsv(l, sep) : [l.trim()]);
}
function splitCsv(line, sep) {
  const out = []; let cur = '', q = false;
  for (let i = 0; i < line.length; i++) {
    const c = line[i];
    if (q) { if (c === '"' && line[i + 1] === '"') { cur += '"'; i++; } else if (c === '"') q = false; else cur += c; }
    else if (c === '"') q = true; else if (c === sep) { out.push(cur.trim()); cur = ''; } else cur += c;
  }
  out.push(cur.trim());
  return out;
}

// a small .zip reader (an .xlsx file is a zip of XML files)
function unzip(buf) {
  let e = buf.length - 22;
  while (e >= 0 && buf.readUInt32LE(e) !== 0x06054b50) e--;
  if (e < 0) throw new Error('This file is not a real Excel (.xlsx) file.');
  const n = buf.readUInt16LE(e + 10);
  let p = buf.readUInt32LE(e + 16);
  const files = {};
  for (let i = 0; i < n; i++) {
    const method = buf.readUInt16LE(p + 10), csize = buf.readUInt32LE(p + 20);
    const nlen = buf.readUInt16LE(p + 28), xlen = buf.readUInt16LE(p + 30), clen = buf.readUInt16LE(p + 32), off = buf.readUInt32LE(p + 42);
    const name = buf.slice(p + 46, p + 46 + nlen).toString('utf8');
    files[name] = () => {
      const start = off + 30 + buf.readUInt16LE(off + 26) + buf.readUInt16LE(off + 28);
      const data = buf.slice(start, start + csize);
      return (method === 8 ? zlib.inflateRawSync(data) : data).toString('utf8');
    };
    p += 46 + nlen + xlen + clen;
  }
  return files;
}
const unxml = s => s.replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&apos;/g, "'")
  .replace(/&#(\d+);/g, (m, d) => String.fromCodePoint(+d)).replace(/&#x([0-9a-f]+);/gi, (m, h) => String.fromCodePoint(parseInt(h, 16))).replace(/&amp;/g, '&');
/** Every sheet of a workbook, in Excel's order: [{ name, rows }] (the Ministry marks file has one sheet per class). */
function xlsxSheets(buf) {
  const z = unzip(buf);
  const wb = z['xl/workbook.xml'] ? z['xl/workbook.xml']() : '', rels = z['xl/_rels/workbook.xml.rels'] ? z['xl/_rels/workbook.xml.rels']() : '';
  const out = [];
  for (const m of wb.match(/<sheet\b[^>]*\/?>/g) || []) {
    const name = unxml((m.match(/\bname="([^"]*)"/) || [])[1] || ''), rid = (m.match(/r:id="([^"]+)"/) || [])[1];
    const tgt = rid && (rels.match(new RegExp(`<Relationship\\b[^>]*Id="${rid}"[^>]*Target="([^"]+)"`)) || rels.match(new RegExp(`<Relationship\\b[^>]*Target="([^"]+)"[^>]*Id="${rid}"`)) || [])[1];
    if (!tgt) continue;
    const sheet = tgt.startsWith('/') ? tgt.slice(1) : 'xl/' + tgt.replace(/^\.\//, '');
    if (!z[sheet]) continue;
    const rows = sheetRows(z, sheet);
    if (rows.length) out.push({ name, rows });
  }
  if (!out.length) out.push({ name: 'Sheet 1', rows: xlsxRows(buf) });
  return out;
}
function sheetRows(z, sheet) {
  const strings = [];
  if (z['xl/sharedStrings.xml']) {
    for (const si of z['xl/sharedStrings.xml']().match(/<si>[\s\S]*?<\/si>/g) || [])
      strings.push(unxml((si.match(/<t[^>]*>[\s\S]*?<\/t>/g) || []).map(t => t.replace(/<[^>]+>/g, '')).join('')));
  }
  const rows = [];
  for (const r of z[sheet]().match(/<row\b[\s\S]*?<\/row>/g) || []) {
    const row = [];
    for (const c of r.match(/<c\b[^>]*?(?:\/>|>[\s\S]*?<\/c>)/g) || []) {
      const ref = (c.match(/\br="([A-Z]+)\d+"/) || [])[1];
      const col = ref ? [...ref].reduce((a, ch) => a * 26 + ch.charCodeAt(0) - 64, 0) - 1 : row.length;
      const t = (c.match(/\bt="(\w+)"/) || [])[1];
      const v = (c.match(/<v>([\s\S]*?)<\/v>/) || [])[1];
      let val = '';
      if (t === 's' && v != null) val = strings[+v] || '';
      else if (t === 'inlineStr') val = unxml((c.match(/<t[^>]*>([\s\S]*?)<\/t>/g) || []).map(x => x.replace(/<[^>]+>/g, '')).join(''));
      else if (v != null) val = unxml(v);
      row[col] = val.trim();
    }
    for (let i = 0; i < row.length; i++) if (row[i] == null) row[i] = '';
    if (row.some(x => x)) rows.push(row);
  }
  return rows;
}
function xlsxRows(buf) {
  const z = unzip(buf);
  const strings = [];
  if (z['xl/sharedStrings.xml']) {
    for (const si of z['xl/sharedStrings.xml']().match(/<si>[\s\S]*?<\/si>/g) || [])
      strings.push(unxml((si.match(/<t[^>]*>[\s\S]*?<\/t>/g) || []).map(t => t.replace(/<[^>]+>/g, '')).join('')));
  }
  // the first sheet as Excel shows it (workbook order), else sheet1
  let sheet = 'xl/worksheets/sheet1.xml';
  try {
    const wb = z['xl/workbook.xml'](), rels = z['xl/_rels/workbook.xml.rels']();
    const rid = (wb.match(/<sheet\b[^>]*r:id="([^"]+)"/) || [])[1];
    const tgt = rid && (rels.match(new RegExp(`<Relationship\\b[^>]*Id="${rid}"[^>]*Target="([^"]+)"`)) || rels.match(new RegExp(`<Relationship\\b[^>]*Target="([^"]+)"[^>]*Id="${rid}"`)) || [])[1];
    if (tgt) sheet = tgt.startsWith('/') ? tgt.slice(1) : 'xl/' + tgt.replace(/^\.\//, '');
  } catch (e) { }
  if (!z[sheet]) throw new Error('The first sheet of this workbook could not be read.');
  const rows = [];
  for (const r of z[sheet]().match(/<row\b[\s\S]*?<\/row>/g) || []) {
    const row = [];
    for (const c of r.match(/<c\b[^>]*?(?:\/>|>[\s\S]*?<\/c>)/g) || []) {
      const ref = (c.match(/\br="([A-Z]+)\d+"/) || [])[1];
      const col = ref ? [...ref].reduce((a, ch) => a * 26 + ch.charCodeAt(0) - 64, 0) - 1 : row.length;
      const t = (c.match(/\bt="(\w+)"/) || [])[1];
      const v = (c.match(/<v>([\s\S]*?)<\/v>/) || [])[1];
      let val = '';
      if (t === 's' && v != null) val = strings[+v] || '';
      else if (t === 'inlineStr') val = unxml((c.match(/<t[^>]*>([\s\S]*?)<\/t>/g) || []).map(x => x.replace(/<[^>]+>/g, '')).join(''));
      else if (v != null) val = unxml(v);
      row[col] = val.trim();
    }
    for (let i = 0; i < row.length; i++) if (row[i] == null) row[i] = '';
    if (row.some(x => x)) rows.push(row);
  }
  return rows;
}

/** All sheets of a file: an Excel workbook gives one entry per sheet, CSV/text one entry. */
function readSheets(file) {
  const ext = path.extname(file).toLowerCase();
  if (ext === '.xlsx' || ext === '.xlsm') return xlsxSheets(fs.readFileSync(file));
  return [{ name: path.basename(file), rows: readRows(file) }];
}

module.exports = { load, save, readRows, readSheets };

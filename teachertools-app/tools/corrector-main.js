// Name Corrector – one small place to fix how pupils' names are written.
// Teaching Companion (PC + tablet through Sync), Name Slips and Exam Papers all read the names from Teaching Companion's
// data file, so a name fixed here is fixed everywhere. Changes are written only when Teaching Companion is closed,
// after a dated copy of the data file, and only the names you changed are touched (marks are never read or changed).
const { app, BrowserWindow, ipcMain, shell } = require('electron');
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const { getWin } = require('./shell-state');
const dataDir = () => process.env.TC_DATA || path.join(process.env.APPDATA || '', 'TeachingCompanion');
const dataFile = () => path.join(dataDir(), 'data2.json');
const backupDir = () => path.join(dataDir(), 'name-corrector-backups');
const safe = fn => async (...a) => { try { return await fn(...a); } catch (e) { return { error: e.message || String(e) }; } };


function tcRunning() {
  if (process.env.TC_DATA) return false; // test copy
  try { return /TeachingCompanion\.exe/i.test(execFileSync('tasklist', ['/FI', 'IMAGENAME eq TeachingCompanion.exe', '/NH'], { encoding: 'utf8', windowsHide: true })); }
  catch (e) { return false; }
}
const readData = () => JSON.parse(fs.readFileSync(dataFile(), 'utf8'));

ipcMain.handle('nc:load', safe(() => {
  if (!fs.existsSync(dataFile())) return { error: 'Teaching Companion has no data on this PC yet (' + dataFile() + ').' };
  const d = readData();
  const st = d.settings || {}, schools = d.schools || [];
  const cur = (st.curSchool && schools.some(x => x.id === st.curSchool)) ? st.curSchool : (schools[0] ? schools[0].id : '');
  const schoolOf = x => x.school || (schools[0] ? schools[0].id : '');
  const school = (schools.find(x => x.id === cur) || {}).name || st.school || '';
  const trash = new Set((d.trash || []).map(t => t && t.id));
  const nb = d.nb || {};
  const rows = (d.learners || []).filter(x => x && !trash.has(x.id) && schoolOf(x) === cur).map((x, i) => {
    const n = parseInt(nb[`${x.id}|0|num`], 10);
    return { id: x.id, level: x.level, group: x.group, num: isNaN(n) ? 1000 + i : n, name: String(x.name || ''), ar: String(nb[`${x.id}|0|nar`] || '') };
  });
  return { rows, running: tcRunning() };
}));

ipcMain.handle('nc:save', safe((e, changes) => {
  // changes = [{ id, name?, ar? }] – only what was changed
  if (tcRunning()) return { error: 'Teaching Companion is open. Close it (the PC app) and press Save again, so it does not overwrite the new spellings.' };
  const d = readData();
  const byId = new Map((d.learners || []).map(x => [x.id, x]));
  d.nb = d.nb || {};
  let n = 0;
  const clean = s => String(s).replace(/\s+/g, ' ').trim();
  // dated copy first
  fs.mkdirSync(backupDir(), { recursive: true });
  const stamp = new Date().toISOString().replace(/[:T]/g, '-').slice(0, 19);
  fs.copyFileSync(dataFile(), path.join(backupDir(), `data2-before-${stamp}.json`));
  for (const f of fs.readdirSync(backupDir()).filter(f => /^data2-before-.*\.json$/.test(f)).sort().slice(0, -20))
    try { fs.unlinkSync(path.join(backupDir(), f)); } catch (e2) { }
  const log = [];
  for (const c of changes || []) {
    const x = byId.get(c.id);
    if (!x) continue;
    if (typeof c.name === 'string' && clean(c.name) && clean(c.name) !== x.name) { log.push({ id: x.id, old: x.name, new: clean(c.name) }); x.name = clean(c.name); n++; }
    if (typeof c.ar === 'string') {
      const k = `${c.id}|0|nar`, v = clean(c.ar);
      if (v && v !== d.nb[k]) { d.nb[k] = v; n++; } else if (!v && d.nb[k]) { delete d.nb[k]; n++; }
    }
  }
  const tmp = dataFile() + '.tmp';
  fs.writeFileSync(tmp, JSON.stringify(d), 'utf8');
  JSON.parse(fs.readFileSync(tmp, 'utf8')); // must read back whole
  fs.renameSync(tmp, dataFile());
  addHistory(log);
  const others = applyOthers();
  return { ok: true, changed: n, others };
}));

ipcMain.handle('nc:show-folder', () => { try { fs.mkdirSync(backupDir(), { recursive: true }); shell.openPath(backupDir()); } catch (e) { } return true; });

// ---------- the other apps that keep their own copy of the names ----------
// (not used in this edition: there are no other apps to update)
const nk = s => String(s || '').replace(/\s+/g, ' ').trim().toLowerCase();
const readJson = f => { try { return JSON.parse(fs.readFileSync(f, 'utf8')); } catch (e) { return null; } };
const historyFile = () => path.join(dataDir(), 'renames.json');
function addHistory(log) {
  if (!log.length) return;
  const h = readJson(historyFile()) || [];
  fs.writeFileSync(historyFile(), JSON.stringify(h.concat(log.map(l => ({ ...l, at: Date.now() }))), null, 1));
}
/** Every pupil whose name changed: earliest known old name (renames.json, then the safety copies) -> name now. */
function renamePairs() {
  const cur = new Map((readData().learners || []).map(l => [l.id, String(l.name || '')]));
  const first = new Map();
  for (const h of readJson(historyFile()) || []) if (!first.has(h.id)) first.set(h.id, h.old);
  try {
    for (const f of fs.readdirSync(backupDir()).filter(f => /^data2-before-.*\.json$/.test(f)).sort()) {
      const b = readJson(path.join(backupDir(), f)); if (!b) continue;
      for (const l of b.learners || []) if (!first.has(l.id)) first.set(l.id, String(l.name || ''));
    }
  } catch (e) { }
  const out = [];
  for (const [id, old] of first) { const now = cur.get(id); if (now && nk(now) !== nk(old)) out.push({ old, new: now }); }
  return out;
}
/** word by word: which spellings changed (only when the old and new name have the same number of words) */
function wordMap(oldN, newN) {
  const a = oldN.split(/\s+/), b = newN.split(/\s+/), m = new Map();
  if (a.length === b.length) a.forEach((w, i) => { if (w.toLowerCase() !== b[i].toLowerCase()) m.set(w.toLowerCase(), b[i]); });
  return m;
}
const mapText = (t, m, lower) => String(t || '').split(/\s+/).map(w => { const r = m.get(w.toLowerCase()); return r ? (lower ? r.toLowerCase() : r) : w; }).join(' ');

function targets() { return []; }
/** applies pairs to one file's data; returns [newData, count] */
function patch(kind, d, pairs) {
  let n = 0;
  if (kind === 'list') {
    for (const e of d) for (const p of pairs) if (nk(e.word) === nk(p.old) && nk(p.old) !== nk(p.new)) {
      const m = wordMap(p.old, p.new);
      e.word = p.new; e.hear = [...new Set([...(e.hear || []), ...(e.hear || []).map(h => mapText(h, m, true)), nk(p.new)])]; n++;
    }
    return [d, n];
  }
  const out = {};
  const todo = new Map(pairs.map(p => [nk(p.old), p]));
  for (const [k, v] of Object.entries(d)) {
    const p = todo.get(k);
    if (p && !d[nk(p.new)]) {
      const m = wordMap(p.old, p.new), nv = { ...v, word: p.new };
      if (kind === 'class') { if (v.first) nv.first = mapText(v.first, m); nv.hear = [...new Set([...(v.hear || []), ...(v.hear || []).map(h => mapText(h, m, true))])]; }
      out[nk(p.new)] = nv; n++;
    } else out[k] = v;
  }
  return [out, n];
}
function otherStatus() {
  const pairs = renamePairs(), res = [];
  for (const t of targets()) { const d = readJson(t.file); if (d) res.push({ name: t.name, file: t.file, pending: patch(t.kind, JSON.parse(JSON.stringify(d)), pairs)[1] }); }
  return res;
}
function applyOthers() {
  const pairs = renamePairs(), res = {};
  for (const t of targets()) {
    const d = readJson(t.file); if (!d) continue;
    const [nd, n] = patch(t.kind, d, pairs);
    if (!n) continue;
    fs.mkdirSync(backupDir(), { recursive: true });
    fs.copyFileSync(t.file, path.join(backupDir(), `other-${path.basename(path.dirname(t.file))}-${path.basename(t.file, '.json')}-${new Date().toISOString().replace(/[:T]/g, '-').slice(0, 19)}.json`));
    const tmp = t.file + '.tmp';
    fs.writeFileSync(tmp, JSON.stringify(nd, null, t.kind === 'studio' ? 2 : 1), 'utf8');
    JSON.parse(fs.readFileSync(tmp, 'utf8'));
    fs.renameSync(tmp, t.file);
    res[t.name] = (res[t.name] || 0) + n;
  }
  return res;
}
ipcMain.handle('nc:others-status', safe(() => otherStatus()));
ipcMain.handle('nc:others-apply', safe(() => applyOthers()));

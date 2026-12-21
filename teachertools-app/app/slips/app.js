// Name Slips – the page: names in (Teaching Companion, a file, or typed), check the English spelling, slips out.
'use strict';
const $ = id => document.getElementById(id);
const S = { rows: [], mode: 'en', font: null, dict: null, mine: {}, tc: [], file: null, label: '' };
// rows: { src: what the list says, fam, giv (Arabic parts when two columns), auto: our spelling, own: the teacher's change or null, on }

const msg = (t, kind) => { $('msg').textContent = t || ''; $('msg').className = 'msg ' + (kind || ''); };
const trOf = () => Translit.make(S.dict, S.mine);

// ---------------------------------------------------------------- start
(async () => {
  try { S.dict = await (await fetch('names-dict.json')).json(); } catch (e) { S.dict = {}; }
  S.mine = (await ns.mineGet()) || {}; if (S.mine.error) S.mine = {};
  S.font = await ns.font();
  const a = await ns.about(); $('about').textContent = 'version ' + a.version;
  const tc = await ns.tcClasses();
  S.tc = (tc && tc.classes) || [];
  for (const c of S.tc) $('tcClass').add(new Option(`${c.label}  (${c.names.length} pupils)`, c.label));
  if (!S.tc.length) $('tcClass').classList.add('hidden');
  loadPrinters();
  render();
})();

// ---------------------------------------------------------------- names in
$('tcClass').onchange = () => {
  const c = S.tc.find(x => x.label === $('tcClass').value); if (!c) return;
  hideBoxes();
  setNames(c.names.map(n => ({ src: n })), c.label);
};
$('pasteBtn').onclick = () => { hideBoxes(); $('pasteBox').classList.remove('hidden'); $('paste').focus(); };
$('pasteUse').onclick = () => {
  const lines = $('paste').value.split(/\r?\n/).map(l => l.replace(/^\s*\d+\s*[.)\-–]?\s*/, '').replace(/\s+/g, ' ').trim()).filter(Boolean);
  if (!lines.length) return msg('Type or paste some names first, one per line.', 'err');
  setNames(lines.map(n => ({ src: n })), $('label').value || '');
};
$('openList').onclick = () => openList();
async function openList(file) {
  const r = await ns.openList(file);
  if (!r || r.canceled) return;
  if (r.error) return msg(r.error, 'err');
  hideBoxes();
  S.file = r; $('fileBox').classList.remove('hidden'); $('fileName').textContent = r.file;
  ministryLabels(r.sheets);
  const sel = $('sheet'); sel.innerHTML = '';
  r.sheets.forEach((s, i) => sel.add(new Option(`${s.label || s.name} (${s.rows.length} rows)`, i)));
  $('sheet').parentElement.classList.toggle('hidden', r.sheets.length < 2);
  pickSheet(0);
}
/** The Ministry marks file: a code like 1500002 (level 5, group 2) near the top of each sheet -> "5PS B" (the smallest group of a level = A). */
function ministryLabels(sheets) {
  const found = sheets.map(s => {
    for (const r of s.rows.slice(0, 10)) for (const c of r) { const m = /^1([1-5])0*(\d{1,2})$/.exec(String(c).trim()); if (m && c.length === 7) return { level: +m[1], group: +m[2] }; }
    return null;
  });
  sheets.forEach((s, i) => {
    const f = found[i]; if (!f) return;
    const same = [...new Set(found.filter(x => x && x.level === f.level).map(x => x.group))].sort((a, b) => a - b);
    const lv = f.level >= 3 ? `${f.level}PS` : `${f.level}AP`;
    s.label = `${lv} ${String.fromCharCode(65 + same.indexOf(f.group))}`;
  });
}
function hideBoxes() { $('pasteBox').classList.add('hidden'); $('fileBox').classList.add('hidden'); $('tcClass').value = ''; }

// drop a file anywhere on the window
document.addEventListener('dragover', e => { e.preventDefault(); $('drop').classList.add('over'); });
document.addEventListener('dragleave', e => { if (!e.relatedTarget) $('drop').classList.remove('over'); });
document.addEventListener('drop', e => {
  e.preventDefault(); $('drop').classList.remove('over');
  const f = e.dataTransfer.files[0]; if (f) openList(ns.pathOf(f));
});

const NAMEISH = v => v && v.length >= 2 && v.length <= 60 && !/\d/.test(v) && /[A-Za-zÀ-ɏ؀-ۿ]/.test(v);
const isFamHead = v => /^(nom|اللقب|لقب|family|surname|last ?name|nom de famille)$/i.test(String(v).trim());
const isGivHead = v => /^(pr[ée]nom|الاسم|اسم|first ?name|given ?name|name|names|nom et pr[ée]nom|الاسم و اللقب|اللقب و الاسم)$/i.test(String(v).trim());

/** Guess which columns hold the names and where they start (heading rows are skipped). */
function guess(rows) {
  let head = -1, fam = -1, giv = -1;
  for (let r = 0; r < Math.min(15, rows.length); r++) {
    const f = rows[r].findIndex(isFamHead), g = rows[r].findIndex(isGivHead);
    if (f >= 0 || g >= 0) { head = r; fam = f; giv = g; if (f >= 0 && g >= 0) break; }
  }
  if (fam < 0 && giv >= 0) { fam = giv; giv = -1; }
  if (fam < 0) {     // no heading: the column with the most name-like cells
    const width = Math.max(...rows.map(r => r.length));
    let best = 0;
    for (let c = 0; c < width; c++) {
      const n = rows.filter(r => NAMEISH(r[c])).length;
      if (n > best) { best = n; fam = c; }
    }
  }
  return { head, fam, giv };
}
function pickSheet(i) {
  const sh = S.file.sheets[i]; if (!sh) return;
  const g = guess(sh.rows);
  const width = Math.max(1, ...sh.rows.map(r => r.length));
  const colName = c => { const h = g.head >= 0 ? sh.rows[g.head][c] : ''; return `Column ${String.fromCharCode(65 + c % 26)}${h ? ' – ' + h : ''}`; };
  for (const [id, v, none] of [['colFam', g.fam, false], ['colGiv', g.giv, true]]) {
    const s = $(id); s.innerHTML = '';
    if (none) s.add(new Option('(none – one column has the whole name)', -1));
    for (let c = 0; c < width; c++) s.add(new Option(colName(c), c));
    s.value = v;
  }
  S.file.head = g.head; S.file.sheet = i;
  fromFile();
}
$('sheet').onchange = () => pickSheet(+$('sheet').value);
$('colFam').onchange = $('colGiv').onchange = () => fromFile();
function fromFile() {
  const sh = S.file.sheets[S.file.sheet], f = +$('colFam').value, g = +$('colGiv').value;
  const out = [];
  sh.rows.forEach((r, i) => {
    if (i <= S.file.head) return;
    const a = (r[f] || '').trim(), b = g >= 0 ? (r[g] || '').trim() : '';
    if (!NAMEISH(a) || isFamHead(a) || isGivHead(a) || /^[a-z_]+$/.test(a) && /^(nom|prenom|matricule|obs)$/.test(a)) return;
    if (g >= 0 && b && !NAMEISH(b)) return;
    out.push(g >= 0 ? { src: (a + ' ' + b).trim(), fam: a, giv: b } : { src: a });
  });
  if (!out.length) msg('No names found with these columns – choose the family name and first name columns above.', 'err'); else msg('');
  setNames(out, sh.label || (S.file.sheets.length > 1 ? sh.name : ''));
}

function setNames(list, label) {
  S.rows = list.map(x => ({ ...x, own: null, on: true }));
  const anyAr = S.rows.some(r => Translit.isArabic(r.src));
  setMode(anyAr ? 'ar' : 'en');
  if (label != null) $('label').value = label;
  render();
}

// ---------------------------------------------------------------- spelling
function setMode(m) { S.mode = m; document.querySelector(`input[name=mode][value=${m}]`).checked = true; }
document.querySelectorAll('input[name=mode]').forEach(r => r.onchange = () => { S.mode = r.value; render(); });
$('caps').onchange = () => render();
function spell(r) {
  if (r.own != null) return r.own;
  if (S.mode === 'ar' && Translit.isArabic(r.src)) return trOf().name(r.fam != null ? r.fam : r.src, r.fam != null ? r.giv : null);
  return $('caps').checked ? Translit.tidy(r.src) : r.src.replace(/\s+/g, ' ').trim();
}
const finalName = r => spell(r).trim();

// ---------------------------------------------------------------- the table
function render() {
  const tb = $('tbl').tBodies[0]; tb.innerHTML = '';
  $('empty').classList.toggle('hidden', S.rows.length > 0);
  $('modeHint').textContent = S.mode === 'ar'
    ? 'Arabic names are written in Latin letters, Algerian style (ch, dj, ou). Names from your own class lists are spelt as you corrected them. Change any name below: the app remembers your spelling next time.'
    : 'The names are kept as they are' + ($('caps').checked ? ', with tidy capitals (BEN ALI ahmed → Ben Ali Ahmed).' : '.');
  S.rows.forEach((r, i) => {
    const tr = document.createElement('tr'); if (!r.on) tr.className = 'off';
    const cb = document.createElement('input'); cb.type = 'checkbox'; cb.checked = r.on;
    cb.onchange = () => { r.on = cb.checked; tr.className = r.on ? '' : 'off'; refresh(); };
    const inp = document.createElement('input'); inp.className = 'en' + (r.own != null ? ' mine' : ''); inp.value = finalName(r);
    inp.oninput = () => { r.own = inp.value; inp.classList.add('mine'); refresh(); };
    inp.onchange = () => remember(r);
    const td = (x, cls) => { const c = document.createElement('td'); if (cls) c.className = cls; if (x instanceof Node) c.append(x); else c.textContent = x; return c; };
    tr.append(td(cb), td(String(i + 1)), td(r.src, Translit.isArabic(r.src) ? 'ar' : ''), td(inp));
    tb.append(tr);
  });
  refresh();
}
/** A corrected Arabic name is remembered (whole name, and word by word when they line up). */
async function remember(r) {
  if (!(S.mode === 'ar' && Translit.isArabic(r.src)) || r.own == null) return;
  const v = r.own.replace(/\s+/g, ' ').trim(); if (!v) return;
  if (r.fam != null) Translit.learn(S.mine, r.fam, r.giv, v); else Translit.learn(S.mine, r.src, '', v);
  const res = await ns.mineSave(S.mine);
  if (res && res.error) msg('Your spelling could not be saved: ' + res.error, 'err'); else msg('Spelling remembered for next time.', 'ok');
}
$('tickAll').onclick = () => { S.rows.forEach(r => r.on = true); render(); };
$('untickAll').onclick = () => { S.rows.forEach(r => r.on = false); render(); };
$('label').oninput = () => refresh();
$('trace').onchange = () => refresh();

// ---------------------------------------------------------------- slips
const chosen = () => S.rows.filter(r => r.on && finalName(r)).map(r => ({ name: finalName(r), label: $('label').value.trim() }));
const pageHtml = () => Slips.doc(chosen(), { trace: $('trace').checked, font: S.font });
let timer = null;
function refresh() {
  const n = chosen().length, pages = n ? Slips.layout(n) : [];
  $('info').textContent = n ? `${n} name${n > 1 ? 's' : ''} → ${pages.length} page${pages.length > 1 ? 's' : ''} (${pages.join(' + ')})` : 'No names ticked';
  $('printBtn').disabled = $('pdfBtn').disabled = !n;
  clearTimeout(timer); timer = setTimeout(preview, 250);
}
function preview() {
  const fr = $('preview');
  if (!chosen().length || !S.font) { fr.srcdoc = '<html><body style="background:#d9d4ca"></body></html>'; return; }
  fr.onload = () => {
    const d = fr.contentDocument; if (!d) return;
    const st = d.createElement('style');
    st.textContent = `html,body{background:#d9d4ca!important}.pg{margin:10px auto;box-shadow:0 1px 6px rgba(0,0,0,.3)}`;
    d.head.append(st);
    d.body.style.zoom = Math.min(1.5, (fr.clientWidth - 44) / 794);
    // the page's own script cannot run here, so shrink the long names from outside
    d.fonts.ready.then(() => d.querySelectorAll('.r').forEach(r => {
      const s = r.querySelector('.nm'), w = r.clientWidth, sw = s.scrollWidth;
      if (sw > w) s.style.fontSize = (parseFloat(d.defaultView.getComputedStyle(s).fontSize) * w / sw * 0.98) + 'px';
    }));
  };
  fr.srcdoc = pageHtml();
}
window.addEventListener('resize', () => { clearTimeout(timer); timer = setTimeout(preview, 250); });

async function loadPrinters() {
  const r = await ns.printers(); const sel = $('printer'); sel.innerHTML = '';
  if (!r || r.error || !r.printers.length) { sel.add(new Option('No printer found', '')); return; }
  for (const p of r.printers) sel.add(new Option(p.display + (p.isDefault ? ' (default)' : ''), p.name));
  const want = r.printers.find(p => p.name === r.last) || r.printers.find(p => p.isDefault);
  if (want) sel.value = want.name;
}
$('printBtn').onclick = async () => {
  const name = $('printer').value; if (!name) return msg('Choose a printer first.', 'err');
  const n = chosen().length, pages = Slips.layout(n).length;
  if (!confirm(`Print ${n} name slips on ${pages} sheet${pages > 1 ? 's' : ''} of A4 on "${name}"?`)) return;
  $('printBtn').disabled = true; msg('Sending to the printer…');
  const r = await ns.print(pageHtml(), name);
  $('printBtn').disabled = false;
  if (r && r.error) msg(r.error, 'err'); else msg(`Sent to the printer: ${pages} sheet${pages > 1 ? 's' : ''}.`, 'ok');
};
$('pdfBtn').onclick = async () => {
  msg('Making the PDF…');
  const r = await ns.savePdf(pageHtml(), $('label').value.trim() || 'Name slips');
  if (!r || r.canceled) return msg('');
  if (r.error) return msg(r.error, 'err');
  msg('Saved: ' + r.file, 'ok');
  ns.showFile(r.file);
};

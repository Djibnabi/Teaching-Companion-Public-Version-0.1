// Name Corrector page: a table of every pupil's name to edit, a "change this word everywhere" box, and Save.
let rows = [];          // as loaded
const edit = new Map(); // id -> { name, ar } typed values (only differing ones kept)
const $ = id => document.getElementById(id);
const key = s => s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();

function cur(r) { const e = edit.get(r.id); return { name: e && e.name !== undefined ? e.name : r.name, ar: e && e.ar !== undefined ? e.ar : r.ar }; }
function setEdit(r, field, val) {
  const e = edit.get(r.id) || {};
  if (val === r[field]) delete e[field]; else e[field] = val;
  if (Object.keys(e).length) edit.set(r.id, e); else edit.delete(r.id);
}
const clsOf = r => `${r.level} ${r.group}`;

function show(text, bad) { const m = $('msg'); m.textContent = text; m.className = 'msg' + (bad ? ' bad' : ''); m.hidden = !text; }

function render() {
  const q = key($('q').value.trim()), c = $('cls').value, only = $('onlyChanged').checked;
  const body = $('body'); body.textContent = '';
  const list = rows.filter(r => (!c || clsOf(r) === c) && (!only || edit.has(r.id)) && (!q || key(cur(r).name).includes(q) || cur(r).ar.includes(q)));
  for (const r of list) {
    const tr = document.createElement('tr'); if (edit.has(r.id)) tr.className = 'changed';
    const td = (cls, ch) => { const t = document.createElement('td'); if (cls) t.className = cls; if (ch) t.append(ch); tr.append(t); return t; };
    td('n', document.createTextNode(r.num >= 1000 ? '' : r.num));
    td('c', document.createTextNode(clsOf(r)));
    const mk = (field, cls) => {
      const i = document.createElement('input'); i.value = cur(r)[field]; if (field === 'ar') i.dir = 'rtl';
      if (edit.has(r.id) && edit.get(r.id)[field] !== undefined) i.classList.add('edited');
      i.addEventListener('input', () => { setEdit(r, field, i.value); tr.className = edit.has(r.id) ? 'changed' : ''; i.classList.toggle('edited', !!(edit.get(r.id) && edit.get(r.id)[field] !== undefined)); count(); });
      td(cls, i);
    };
    mk('name'); mk('ar', 'ar');
    const u = document.createElement('button'); u.className = 'ghost'; u.textContent = '↶'; u.title = 'Put back'; u.style.color = '#555';
    u.onclick = () => { edit.delete(r.id); render(); };
    td('u', edit.has(r.id) ? u : null);
    body.append(tr);
  }
  count();
}
function count() { const n = edit.size; $('count').textContent = n ? `${n} name${n > 1 ? 's' : ''} changed – not saved yet` : `${rows.length} pupils`; $('save').disabled = !n; $('undoAll').disabled = !n; }

$('apply').onclick = () => {
  const from = $('from').value.trim(), to = $('to').value.trim();
  if (!from || !to) { $('fixmsg').textContent = 'Type the wrong and the right spelling.'; return; }
  const fk = key(from); let n = 0;
  for (const r of rows) {
    const words = cur(r).name.split(/\s+/);
    if (!words.some(w => key(w) === fk)) continue;
    setEdit(r, 'name', words.map(w => key(w) === fk ? to : w).join(' ')); n++;
  }
  $('fixmsg').textContent = n ? `${n} name${n > 1 ? 's' : ''} changed below (not saved yet).` : 'No name has that word.';
  if (n) { $('from').value = ''; $('to').value = ''; $('onlyChanged').checked = true; }
  render();
};
['q', 'cls', 'onlyChanged'].forEach(id => $(id).addEventListener('input', render));
$('undoAll').onclick = () => { edit.clear(); show(''); render(); };
$('folder').onclick = () => nc.showFolder();
$('save').onclick = async () => {
  $('save').disabled = true;
  const res = await nc.save([...edit.entries()].map(([id, e]) => ({ id, ...e })));
  if (res.error) { show(res.error, true); $('save').disabled = false; return; }
  show(`Saved ${res.changed} change${res.changed === 1 ? '' : 's'}. Open Teaching Companion and press Sync so the tablet gets them too. Name Slips and Exam Papers show the new spelling at once.`);
  edit.clear(); await reload();
};


async function reload() {
  const d = await nc.load();
  if (d.error) { show(d.error, true); return; }
  rows = d.rows.sort((a, b) => clsOf(a).localeCompare(clsOf(b)) || a.num - b.num);
  const sel = $('cls'), keep = sel.value; sel.textContent = '';
  sel.append(new Option('All classes', ''));
  [...new Set(rows.map(clsOf))].forEach(c => sel.append(new Option(c, c)));
  sel.value = keep;
  const w = $('warn'); w.hidden = !d.running;
  w.textContent = d.running ? 'Teaching Companion is open. You can look and type here, but close it before you press Save.' : '';
  render();
}
reload();
window.addEventListener('focus', async () => { const d = await nc.load(); if (!d.error) { $('warn').hidden = !d.running; $('warn').textContent = d.running ? 'Teaching Companion is open. You can look and type here, but close it before you press Save.' : ''; } });

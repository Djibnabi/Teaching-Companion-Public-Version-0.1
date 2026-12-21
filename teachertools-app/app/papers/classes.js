// Exam Papers – "My classes": the teacher's own class lists (for teachers without Teaching Companion).
// A pupil's number is set once (the next free number of the class) and never moves when others are added or deleted.
const MY = { data: { classes: [] }, cur: null, imp: null };
const $$ = id => document.getElementById(id);
const escH = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
const uid = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 8);
const cleanName = s => s.replace(/^\s*\d+\s*[.)\-–]?\s+/, '').replace(/\s+/g, ' ').trim();   // "12. Name" or "12 Name" -> "Name"
const normName = s => s.normalize('NFD').replace(/\p{M}+/gu, '').toLowerCase().replace(/\s+/g, ' ').trim();

async function myLoad() {
  const r = await window.papers.myGet();
  MY.data = r && Array.isArray(r.classes) ? r : { classes: [] };
  MY.loaded = true;
}
async function mySave() {
  const r = await window.papers.mySave(MY.data);
  if (r && r.error) alert('Your classes could not be saved: ' + r.error);
  if (window.reloadClasses) window.reloadClasses();
}
const myClass = () => MY.data.classes.find(c => c.id === MY.cur);
const sortClasses = () => MY.data.classes.sort((a, b) => (a.level + ' ' + a.cls).localeCompare(b.level + ' ' + b.cls, undefined, { numeric: true }));

function addPupils(c, names) {
  let next = Math.max(0, ...c.pupils.map(p => p.num)) + 1, added = 0, skipped = 0;
  const have = new Set(c.pupils.map(p => normName(p.name)));
  for (const raw of names) {
    const n = cleanName(raw);
    if (!n || !/\p{L}/u.test(n)) continue;
    if (have.has(normName(n))) { skipped++; continue; }
    have.add(normName(n));
    c.pupils.push({ id: uid(), name: n, num: next++ }); added++;
  }
  return { added, skipped };
}

// ---------------------------------------------------------------- drawing
function drawMyList() {
  const box = $$('myList');
  box.innerHTML = MY.data.classes.length ? '' : '<div class="muted small-text">No class yet.</div>';
  for (const c of MY.data.classes) {
    const b = document.createElement('button');
    b.className = c.id === MY.cur ? 'on' : '';
    b.innerHTML = `<span><b>${escH(c.level)}</b> Class ${escH(c.cls)}</span><span>${c.pupils.length} pupils</span>`;
    b.onclick = () => { MY.cur = c.id; drawMy(); };
    box.appendChild(b);
  }
}
function drawMy() {
  drawMyList();
  const c = myClass();
  $$('noClass').hidden = !!c; $$('classBox').hidden = !c;
  if (!c) return;
  $$('edLevel').value = c.level; $$('edCls').value = c.cls;
  $$('edCount').textContent = `${c.pupils.length} pupils`;
  const count = {}; c.pupils.forEach(p => { count[p.num] = (count[p.num] || 0) + 1; });
  const tb = document.querySelector('#pupilTable tbody');
  tb.innerHTML = '';
  c.pupils.forEach((p, i) => {
    const tr = document.createElement('tr');
    tr.innerHTML = `<td class="no"><input type="number" min="1" max="99" value="${p.num}" class="${count[p.num] > 1 ? 'dup' : ''}" title="${count[p.num] > 1 ? 'Two pupils have this number' : 'Number'}"></td>
      <td><input value="${escH(p.name)}"></td>
      <td class="tools"><button title="Move up" ${i ? '' : 'disabled'}>↑</button><button title="Move down" ${i < c.pupils.length - 1 ? '' : 'disabled'}>↓</button><button title="Delete" class="danger">🗑</button></td>`;
    const [num, name] = tr.querySelectorAll('input');
    num.onchange = () => { const v = parseInt(num.value, 10); if (v > 0 && v < 100) { p.num = v; mySave(); } drawMy(); };
    name.onchange = () => { const v = cleanName(name.value); if (v) { p.name = v; mySave(); } drawMy(); };
    const [up, down, del] = tr.querySelectorAll('button');
    up.onclick = () => { c.pupils.splice(i - 1, 0, c.pupils.splice(i, 1)[0]); mySave(); drawMy(); };
    down.onclick = () => { c.pupils.splice(i + 1, 0, c.pupils.splice(i, 1)[0]); mySave(); drawMy(); };
    del.onclick = () => { if (confirm(`Delete ${p.name} from this class? The other numbers stay the same.`)) { c.pupils.splice(i, 1); mySave(); drawMy(); } };
    tb.appendChild(tr);
  });
}

// ---------------------------------------------------------------- buttons
$$('newClass').onclick = () => {
  const level = $$('newLevel').value.trim(), cls = $$('newCls').value.trim();
  if (!level || !cls) { alert('Write the level and the class number.'); return; }
  const same = MY.data.classes.find(c => c.level.toLowerCase() === level.toLowerCase() && c.cls.toLowerCase() === cls.toLowerCase());
  if (same) { MY.cur = same.id; drawMy(); return; }
  const c = { id: uid(), level, cls, pupils: [] };
  MY.data.classes.push(c); sortClasses();
  MY.cur = c.id; mySave(); drawMy();
  $$('paste').focus();
};
$$('edLevel').onchange = $$('edCls').onchange = () => {
  const c = myClass(); if (!c) return;
  const l = $$('edLevel').value.trim(), k = $$('edCls').value.trim();
  if (l) c.level = l; if (k) c.cls = k;
  sortClasses(); mySave(); drawMy();
};
$$('delClass').onclick = () => {
  const c = myClass(); if (!c) return;
  if (!confirm(`Delete the whole class ${c.level} Class ${c.cls} (${c.pupils.length} pupils)? This cannot be undone.`)) return;
  MY.data.classes = MY.data.classes.filter(x => x !== c); MY.cur = MY.data.classes[0] ? MY.data.classes[0].id : null;
  mySave(); drawMy();
};
$$('addNames').onclick = () => {
  const c = myClass(); if (!c) return;
  const r = addPupils(c, $$('paste').value.split(/\r?\n/));
  if (!r.added && !r.skipped) { alert('Type or paste the names first, one per line.'); return; }
  $$('paste').value = '';
  mySave(); drawMy();
  if (r.skipped) alert(`${r.added} added. ${r.skipped} were already in the class and were not added again.`);
};
$$('sortAZ').onclick = () => {
  const c = myClass(); if (!c) return;
  c.pupils.sort((a, b) => normName(a.name).localeCompare(normName(b.name)));
  mySave(); drawMy();
};
$$('renumber').onclick = () => {
  const c = myClass(); if (!c) return;
  if (!confirm('Give the pupils new numbers 1, 2, 3… in the order of this list?\n\nDo this only at the start of the year: papers already printed keep the old numbers.')) return;
  c.pupils.forEach((p, i) => { p.num = i + 1; });
  mySave(); drawMy();
};

// ---------------------------------------------------------------- import from Excel / CSV
const looksLikeHead = row => row.some(x => /^(n°|no\.?|num(ber|éro)?|name|nom|pr[ée]nom|first ?name|last ?name|surname|full ?name|pupil|learner|élève|الاسم|اللقب)$/i.test(String(x).trim()));
const letters = s => (String(s).match(/\p{L}/gu) || []).length;
$$('importNames').onclick = async () => {
  const c = myClass(); if (!c) return;
  const r = await window.papers.importRows();
  if (r.canceled) return;
  if (r.error) { alert(r.error); return; }
  const rows = r.rows, cols = Math.max(...rows.map(x => x.length));
  // names start under the last heading row near the top (official lists have titles first), else at row 1
  let hr = -1;
  rows.slice(0, 15).forEach((x, i) => { if (looksLikeHead(x)) hr = i; });
  const body = rows.slice(hr + 1);
  // guess: the column(s) with the most letters; surname + first name side by side are both taken
  const score = [...Array(cols).keys()].map(i => body.filter(x => letters(x[i] || '') >= 2 && !/^[\d\s./-]+$/.test(x[i])).length);
  const best = score.indexOf(Math.max(...score));
  const pick = new Set([best]);
  const colHead = j => hr >= 0 ? rows.slice(0, hr + 1).map(x => String(x[j] || '').toLowerCase()).join(' ') : '';
  for (const j of [best - 1, best + 1]) if (j >= 0 && j < cols && score[j] >= score[best] * 0.8 && !/date|birth|naiss|ميلاد|obs|remark|ملاحظ/.test(colHead(j))) pick.add(j);
  MY.imp = { rows, cols, pick, file: r.name };
  $$('impStart').value = hr + 2;
  $$('impStart').max = rows.length;
  $$('impFile').textContent = r.name;
  drawImport();
  $$('importDlg').hidden = false;
};
const startRow = () => Math.max(1, parseInt($$('impStart').value, 10) || 1);
function importNames() {
  const { rows, pick } = MY.imp, order = [...pick].sort((a, b) => a - b);
  return rows.slice(startRow() - 1).map(r => order.map(i => r[i] || '').join(' ').replace(/\s+/g, ' ').trim()).filter(n => letters(n) >= 2);
}
function drawImport() {
  const { rows, cols, pick } = MY.imp, start = startRow();
  const t = $$('impTable');
  let h = '<tr><th></th>' + [...Array(cols).keys()].map(i => `<th class="${pick.has(i) ? 'on' : ''}"><label><input type="checkbox" data-c="${i}" ${pick.has(i) ? 'checked' : ''}> Column ${String.fromCharCode(65 + i)}</label></th>`).join('') + '</tr>';
  rows.slice(0, Math.max(12, start + 8)).forEach((r, ri) => { h += `<tr class="${ri < start - 1 ? 'head' : ''}"><td class="rn">${ri + 1}</td>` + [...Array(cols).keys()].map(i => `<td class="${pick.has(i) ? 'on' : ''}">${escH(r[i] || '')}</td>`).join('') + '</tr>'; });
  t.innerHTML = h;
  t.querySelectorAll('input[data-c]').forEach(cb => cb.onchange = () => { const i = +cb.dataset.c; if (cb.checked) pick.add(i); else pick.delete(i); drawImport(); });
  const names = importNames();
  $$('impPreview').textContent = names.length ? `${names.length} names, for example: ${names.slice(0, 3).join(' · ')}` : 'Tick the column with the names.';
  if (names.some(n => /[\u0600-\u06FF]/.test(n))) $$('impPreview').textContent += '  ·  Names in Arabic letters are printed in a normal Arabic font (the joined-up school font has French letters only).';
  $$('impOk').disabled = !names.length;
  $$('impOk').textContent = `Add ${names.length} names`;
}
$$('impStart').oninput = drawImport;
$$('impCancel').onclick = () => { $$('importDlg').hidden = true; };
$$('impOk').onclick = () => {
  const c = myClass(); if (!c) return;
  const r = addPupils(c, importNames());
  $$('importDlg').hidden = true;
  mySave(); drawMy();
  if (r.skipped) alert(`${r.added} added. ${r.skipped} were already in the class and were not added again.`);
};

// ---------------------------------------------------------------- tabs
function showTab(which) {
  $$('tabPapers').hidden = which !== 'papers'; $$('tabClasses').hidden = which !== 'classes'; $$('tabCodes').hidden = which !== 'codes';
  $$('tabBtnPapers').classList.toggle('on', which === 'papers'); $$('tabBtnClasses').classList.toggle('on', which === 'classes'); $$('tabBtnCodes').classList.toggle('on', which === 'codes');
  if (which === 'codes') { drawRuns(); setTimeout(() => $$('codeIn').focus(), 0); }
  if (which === 'classes') { if (!MY.cur && MY.data.classes[0]) MY.cur = MY.data.classes[0].id; drawMy(); }
}
$$('tabBtnPapers').onclick = () => showTab('papers');
$$('tabBtnClasses').onclick = () => showTab('classes');
$$('tabBtnCodes').onclick = () => showTab('codes');

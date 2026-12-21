// Exam Papers – the window.
const $ = id => document.getElementById(id);
const P = window.papers;
const st = { data: null, all: [], cls: null, paper: null, off: new Set(), made: null, timer: 0, run: 0, view: null };
// PDF.js arrives as a module, a moment after this script: wait for it when needed
async function pdfLib() { while (!window.pdfjsLib) await new Promise(r => setTimeout(r, 20)); return window.pdfjsLib; }
/** Opens PDF bytes with PDF.js; close() lets it go again (memory). */
async function openPdf(bytes) {
  const task = (await pdfLib()).getDocument({ data: bytes.slice(), ...window.pdfOpts });
  const doc = await task.promise;
  return { doc, close: () => { try { task.destroy(); } catch (e) { } } };
}
const spares = () => Math.min(20, Math.max(0, parseInt($('spare').value, 10) || 0));

function busy(text) {
  let b = document.querySelector('.busy');
  if (!text) { if (b) b.remove(); return; }
  if (!b) { b = document.createElement('div'); b.className = 'busy'; b.innerHTML = '<div></div>'; document.body.appendChild(b); }
  b.firstChild.textContent = text;
}
function message(html, err) { const m = $('msg'); m.hidden = !html; m.innerHTML = html || ''; m.className = 'msg' + (err ? ' err' : ''); }
const esc = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
const kind = () => document.querySelector('input[name=kind]:checked').value;
const classLabel = c => `${c.level} – Class ${c.cls}` + (c.group ? ` (Group ${c.group})` : '');

// ---------------------------------------------------------------- class lists
// Classes come from Teaching Companion (read only) and from "My classes" (made in this app).
const keyOf = c => c.src === 'my' ? 'my|' + c.id : 'tc|' + c.level + '|' + c.group;
async function loadClasses() {
  const d = await P.classes();
  if (!MY.loaded) await myLoad();               // read once: after that the lists in memory are the ones saved
  st.data = d;
  const tc = d.error ? [] : d.classes.map(c => ({ ...c, src: 'tc' }));
  const my = MY.data.classes.map(c => ({ src: 'my', id: c.id, level: c.level, group: '', cls: c.cls,
    pupils: c.pupils.map(p => ({ id: p.id, name: p.name, num: p.num, gender: '' })) }));
  st.all = [...tc, ...my];
  const box = $('classes');
  box.innerHTML = '';
  $('school').textContent = d.error ? '' : [d.school, d.year].filter(Boolean).join(' · ');
  // the school written on the papers: what he typed last time, else Teaching Companion's school + "primary school"
  const sn = $('schoolName');
  if (!sn.value) sn.value = localStorage.getItem('school') ?? (!d.error && d.school ? (/school/i.test(d.school) ? d.school : `${d.school} primary school`) : '');
  const chip = (c, i, small) => {
    const l = document.createElement('label');
    l.className = 'chip';
    l.innerHTML = `<input type="radio" name="cls" value="${i}"><span><span class="k">${esc(c.level)}</span> Class ${esc(c.cls)}<small>${small} · ${c.pupils.length} pupils</small></span>`;
    l.querySelector('input').onchange = () => pickClass(i);
    return l;
  };
  const head = text => { const h = document.createElement('div'); h.className = 'chiphead'; h.textContent = text; return h; };
  if (tc.length && my.length) box.appendChild(head('From Teaching Companion'));
  tc.forEach((c, i) => box.appendChild(chip(c, i, 'Group ' + c.group)));
  if (my.length) {
    if (tc.length) box.appendChild(head('My classes'));
    my.forEach((c, k) => box.appendChild(chip(c, tc.length + k, 'my list')));
  }
  if (!st.all.length) box.innerHTML = '<div class="note">No class yet. Open the <b>👥 My classes</b> tab (top) to add your classes and the pupils\' names.</div>';
  const nn = $('numnote');
  nn.hidden = !tc.length || d.numbersFixed;
  nn.textContent = 'The pupil numbers follow the class list for now. Open the new Teaching Companion once on this PC so every pupil keeps the same number all year.';
  // keep the class that was chosen (names may have changed meanwhile)
  if (st.cls) {
    const i = st.all.findIndex(c => keyOf(c) === keyOf(st.cls));
    if (i < 0) { st.cls = null; drawPupils(); refresh(); return; }
    box.querySelector(`input[name=cls][value="${i}"]`).checked = true;
    const changed = JSON.stringify(st.all[i].pupils) !== JSON.stringify(st.cls.pupils) || st.all[i].level !== st.cls.level || st.all[i].cls !== st.cls.cls;
    st.cls = st.all[i];
    if (changed) { drawPupils(); refresh(); }
  }
}
window.reloadClasses = loadClasses;

function pickClass(i) {
  st.cls = st.all[i];
  st.off.clear();
  drawPupils();
  refresh();
}

function drawPupils() {
  const ol = $('pupils');
  ol.innerHTML = '';
  if (!st.cls) return;
  st.cls.pupils.forEach(p => {
    const li = document.createElement('li');
    li.className = st.off.has(p.id) ? 'off' : '';
    li.innerHTML = `<input type="checkbox" ${st.off.has(p.id) ? '' : 'checked'}><span class="no">${String(p.num).padStart(2, '0')}</span><span class="nm ${p.gender === 'F' ? 'f' : p.gender === 'M' ? 'm' : ''}">${esc(p.name)}</span>`;
    li.onclick = () => { if (st.off.has(p.id)) st.off.delete(p.id); else st.off.add(p.id); drawPupils(); refresh(); };
    ol.appendChild(li);
  });
  countLine();
}
function chosen() { return st.cls ? st.cls.pupils.filter(p => !st.off.has(p.id)) : []; }
function countLine() {
  const n = chosen().length, s = spares();
  $('count').textContent = st.cls ? `${n} of ${st.cls.pupils.length} ticked` + (s ? ` + ${s} spare` : '') : '';
}

// ---------------------------------------------------------------- the paper
async function openPaper(file) {
  busy('Opening the paper…');
  try {
    const r = await P.open(file);
    if (r.canceled) return;
    if (r.error) { message(esc(r.error), true); return; }
    st.paper = r;
    const odd = r.sizes.some(s => Math.abs(s[0] - 210) > 3 || Math.abs(s[1] - 297) > 3);
    $('file').className = 'file';
    $('file').innerHTML = `<b>${esc(r.name)}</b><br>${r.pages} page${r.pages > 1 ? 's' : ''}` + (r.picture ? ' · picture' + (r.pages > 1 ? 's' : '') + ', fitted to the paper' : odd ? ` · page size ${r.sizes[0][0]} × ${r.sizes[0][1]} mm (not A4: it is fitted to the paper)` : ' · A4');
    await drawPageChoice(r.pages);
    message('');
    refresh();
  } finally { busy(); }
}

// A file of several pages: he chooses which pages each pupil gets. A page that starts like page 1
// (a second copy or another version of the same exam) is left unticked, and he is told so.
async function drawPageChoice(n) {
  const row = $('pageRow'), box = $('pageChecks');
  box.innerHTML = '';
  row.hidden = n < 2;
  $('everyRow').hidden = n < 2;
  if (n < 2) return;
  let starts = [];
  try {
    const { doc, close } = await openPdf(await P.sourceBytes());
    try {
      for (let i = 1; i <= n; i++) {
        const tc = await (await doc.getPage(i)).getTextContent();
        starts.push(tc.items.map(x => x.str).join(' ').replace(/\s+/g, ' ').trim().slice(0, 120).toLowerCase());
      }
    } finally { close(); }
  } catch (e) { starts = []; }
  const same = i => i > 0 && starts[i] && starts[i].length > 40 && starts.slice(0, i).includes(starts[i]);   // starts like an earlier page
  const copies = [];
  for (let i = 0; i < n; i++) {
    const l = document.createElement('label');
    l.className = 'chip';
    l.innerHTML = `<input type="checkbox" value="${i}" ${same(i) ? '' : 'checked'}> Page ${i + 1}`;
    if (same(i)) copies.push(i + 1);
    l.querySelector('input').onchange = () => { l.classList.toggle('ticked', l.querySelector('input').checked); refresh(); };
    l.classList.toggle('ticked', !same(i));
    box.appendChild(l);
  }
  $('pageNote').innerHTML = `This file has <b>${n} pages</b>. Each pupil gets every <b>ticked</b> page (the name goes on the first one).` +
    (copies.length ? `<br>Page ${copies.join(', ')} starts like an earlier page (another copy or version of the exam), so ${copies.length > 1 ? 'they are' : 'it is'} <b>not ticked</b>.` : '');
}

// ---------------------------------------------------------------- making + preview
function refresh() {
  countLine();
  clearTimeout(st.timer);
  st.timer = setTimeout(make, 250);
}

async function make() {
  const run = ++st.run;
  st.made = null;
  $('print').disabled = $('save').disabled = true;
  if (!st.paper || !st.cls) { $('summary').textContent = !st.paper ? 'Open a paper first.' : 'Choose a class.'; return; }
  const c = st.cls, k = kind();
  const items = chosen().map(p => ({ name: p.name, level: c.level, cls: c.cls, num: p.num }));
  for (let i = 0; i < spares(); i++) items.push({ name: '', level: c.level, cls: c.cls, num: '' });
  if (!items.length) { $('summary').textContent = 'Tick at least one pupil.'; $('pages').innerHTML = ''; return; }
  $('summary').textContent = 'Making the papers…';
  const label = `${c.level} Class ${c.cls}` + (k === 'exam' ? '' : ' (A5)');
  const pages = [...document.querySelectorAll('#pageChecks input:checked')].map(x => +x.value);
  if (st.paper.pages > 1 && !pages.length) { $('summary').textContent = 'Tick at least one page of the paper.'; $('pages').innerHTML = ''; return; }
  const r = await P.make({ items, kind: k, everyPage: $('every').checked, label, pages, run, school: $('schoolName').value.trim() });
  if (run !== st.run || r.stale) return;             // something changed meanwhile: a newer one is on its way
  if (r.error) { message(esc(r.error), true); $('summary').textContent = ''; return; }
  st.made = r;
  const copies = items.length, per = st.paper.pages > 1 ? pages.length : 1;
  const papers = r.sheets;
  $('summary').innerHTML = `<b>${papers}</b> paper${papers > 1 ? 's' : ''} to print · ${copies} cop${copies > 1 ? 'ies' : 'y'} · ` +
    (k === 'exam' ? `A4${per > 1 ? `, ${per} pages each` : ''}` : `two A5 copies per landscape A4${per > 1 ? `, ${per} pages each` : ''}`) + ` · ${esc(classLabel(c))}`;
  $('print').disabled = $('save').disabled = false;
  await preview(r.bytes, run, k);
}

async function preview(bytes, run, k) {
  const box = $('pages');
  box.innerHTML = '';
  if (st.view) { st.view.io.disconnect(); st.view.close(); st.view = null; }   // the previous preview is let go (memory)
  const { doc, close } = await openPdf(bytes);
  if (run !== st.run) { close(); return; }
  const w = k === 'exam' ? 330 : 470;
  const sheets = [];
  for (let i = 1; i <= doc.numPages; i++) {
    const d = document.createElement('div');
    d.className = 'sheet';
    const ratio = k === 'exam' ? 297 / 210 : 210 / 297;
    d.style.width = w + 'px'; d.style.height = Math.round(w * ratio) + 'px';
    d.innerHTML = `<span class="tag">Paper ${i}</span>`;
    box.appendChild(d);
    sheets.push(d);
  }
  // draw the papers as they scroll into view (a class of 30 stays quick)
  const io = new IntersectionObserver(async entries => {
    for (const e of entries) {
      if (!e.isIntersecting || e.target.dataset.done) continue;
      e.target.dataset.done = '1';
      io.unobserve(e.target);
      if (run !== st.run) return;
      const n = sheets.indexOf(e.target) + 1;
      try {
        const page = await doc.getPage(n);
        const scale = (w * 2) / page.getViewport({ scale: 1 }).width;
        const vp = page.getViewport({ scale });
        const cv = document.createElement('canvas');
        cv.width = vp.width; cv.height = vp.height;
        await page.render({ canvasContext: cv.getContext('2d'), viewport: vp }).promise;
        e.target.appendChild(cv);
      } catch (err) { /* the preview was replaced meanwhile */ }
    }
  }, { root: box, rootMargin: '600px' });
  sheets.forEach(s => io.observe(s));
  st.view = { io, close };
}

// ---------------------------------------------------------------- printer, print, save
async function loadPrinters() {
  const r = await P.printers();
  const sel = $('printer');
  sel.innerHTML = '';
  (r.printers || []).filter(p => !/fax|onenote/i.test(p.name)).forEach(p => {
    const o = document.createElement('option');
    o.value = p.name; o.textContent = p.display + (p.isDefault ? '  (default)' : '');
    sel.appendChild(o);
  });
  const def = (r.printers || []).find(p => p.isDefault);
  const pick = (r.printers || []).find(p => p.name === r.last) || def;
  if (pick) sel.value = pick.name;
}

$('print').onclick = async () => {
  if (!st.made) return;
  const name = $('printer').value;
  if (/\bpdf\b/i.test(name)) { $('save').click(); return; }   // a "print to PDF" printer: saving the PDF itself is sharper
  const n = st.made.sheets;
  try {
    const s = await P.printStart();
    if (s.error) { message(esc(s.error), true); return; }
    // every paper drawn sharp (300 dpi) for the printer
    const bytes = st.made.bytes;
    const { doc, close } = await openPdf(bytes);
    for (let i = 1; i <= doc.numPages; i++) {
      busy(`Preparing paper ${i} of ${n} for the printer…`);
      const page = await doc.getPage(i);
      const vp = page.getViewport({ scale: 300 / 72 });
      const c = document.createElement('canvas');
      c.width = Math.round(vp.width); c.height = Math.round(vp.height);
      const ctx = c.getContext('2d'); ctx.fillStyle = '#fff'; ctx.fillRect(0, 0, c.width, c.height);
      await page.render({ canvasContext: ctx, viewport: vp }).promise;
      const blob = await new Promise(r => c.toBlob(r, 'image/jpeg', 0.92));
      const w = await P.printPage(i, await blob.arrayBuffer());
      c.width = c.height = 0;
      if (w.error) { message(esc(w.error), true); close(); return; }
    }
    close();
    busy(`Sending ${n} paper${n > 1 ? 's' : ''} to ${name}…`);
    const r = await P.print(name);
    if (r.error) message(esc(r.error), true);
    else message(`✓ ${r.sheets} paper${r.sheets > 1 ? 's' : ''} sent to the printer, in class order.`);
  } catch (e) { message(esc('Printing stopped: ' + (e.message || e)), true); } finally { busy(); }
};
$('save').onclick = async () => {
  const r = await P.save();
  if (r.canceled) return;
  if (r.error) { message(esc(r.error), true); return; }
  message(`✓ Saved: ${esc(r.file)} &nbsp; <a id="showf">Show the file</a>`);
  $('showf').onclick = () => P.showFile(r.file);
};

// ---------------------------------------------------------------- wiring
$('open').onclick = () => openPaper();
document.querySelectorAll('input[name=kind]').forEach(r => r.onchange = refresh);
$('every').onchange = refresh;
$('schoolName').oninput = () => { localStorage.setItem('school', $('schoolName').value.trim()); refresh(); };
$('spare').oninput = refresh;
$('all').onclick = () => { st.off.clear(); drawPupils(); refresh(); };
$('none').onclick = () => { if (st.cls) st.cls.pupils.forEach(p => st.off.add(p.id)); drawPupils(); refresh(); };
window.addEventListener('focus', () => loadClasses());      // names changed in Teaching Companion meanwhile? read them again
document.addEventListener('dragover', e => { e.preventDefault(); document.body.classList.add('drop'); });
document.addEventListener('dragleave', e => { if (!e.relatedTarget) document.body.classList.remove('drop'); });
document.addEventListener('drop', e => {
  e.preventDefault(); document.body.classList.remove('drop');
  const fs = [...e.dataTransfer.files].map(f => P.pathOf(f)).filter(Boolean);
  if (fs.length) { showTab('papers'); openPaper(fs.length > 1 ? fs : fs[0]); }
});

$('aboutBtn').onclick = async () => {
  const a = await P.about();
  $('aboutVer').textContent = `Version ${a.version}`;
  $('aboutDlg').hidden = false;
};
$('aboutClose').onclick = () => { $('aboutDlg').hidden = true; };
$('aboutOfl').onclick = e => { e.preventDefault(); P.openLicence(); };

loadClasses();
loadPrinters();

// Exam Papers – the work behind the window: class lists, Word -> PDF, name bands, the finished papers.
// Runs in Electron's main process.
const fs = require('fs');
const os = require('os');
const path = require('path');
const { execFile } = require('child_process');
const { pathToFileURL } = require('url');
const { BrowserWindow } = require('electron');
const { PDFDocument, rgb, degrees } = require('pdf-lib');

const MM = 72 / 25.4;                 // points per millimetre
const BAND_W = 192, BAND_H = 22;      // the name band, in mm, as drawn for an A4 page
const BAND_A5 = 165, A5_SCALE = 0.85;  // on A5 copies: a narrower band (long names shrink), drawn at 85 %
const ROW = { h: 9.2, t: 0.25, x: 2.75, b: 5.85, d: 8.95 };   // one writing row: top line, dashed line, base line, line under (mm)
const A4 = [210, 297];
const CLASS_NO = { A: '2', B: '3', C: '4', D: '5', E: '6', F: '7' };  // Teaching Companion's groups as the class numbers on the sheets: Class 2 = Group A, Class 3 = Group B, ...

// ---------------------------------------------------------------- class lists (read only)
function dataFile() {
  return path.join(process.env.APPDATA || path.join(os.homedir(), 'AppData', 'Roaming'), 'TeachingCompanion', 'data2.json');
}

/** Reads Teaching Companion's data (never writes it): the classes of the current school, pupils in the app's class order. */
function readClasses(file = dataFile()) {
  if (!fs.existsSync(file)) return { error: 'Teaching Companion\'s data was not found on this PC (' + file + '). Open Teaching Companion once, then try again.' };
  let o;
  try { o = JSON.parse(fs.readFileSync(file, 'utf8')); } catch (e) { return { error: 'Teaching Companion\'s data could not be read just now. Close and reopen this window in a moment.' }; }
  const schools = o.schools || [];
  const st = o.settings || {};
  const cur = (st.curSchool && schools.some(s => s.id === st.curSchool)) ? st.curSchool : (schools[0] ? schools[0].id : '');
  const schoolOf = l => l.school || (schools[0] ? schools[0].id : '');
  const nb = o.nb || {};
  const classes = [];
  let fixed = 0, total = 0;
  for (const level of ['3PS', '4PS', '5PS']) for (const group of ['A', 'B', 'C', 'D', 'E', 'F']) {
    const ls = (o.learners || []).filter(l => l.level === level && l.group === group && schoolOf(l) === cur);
    if (!ls.length) continue;
    const pupils = ls.map((l, i) => {
      const n = parseInt(nb[l.id + '|0|num'], 10);
      total++; if (n > 0) fixed++;
      return { id: l.id, name: l.name, gender: l.gender || '', num: n > 0 ? n : i + 1 };
    });
    classes.push({ level, group, cls: CLASS_NO[group], pupils });
  }
  const school = (schools.find(s => s.id === cur) || {}).name || st.school || '';
  return { school, year: st.year || '', classes, numbersFixed: total > 0 && fixed === total, dataFile: file };
}

// ---------------------------------------------------------------- Word / ONLYOFFICE / LibreOffice -> PDF
const esc = s => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
const WORD_FILES = ['.docx', '.doc', '.odt', '.rtf'];
const PICTURES = ['.jpg', '.jpeg', '.png'];
const programDirs = () => [process.env.ProgramFiles, process.env['ProgramFiles(x86)'], process.env.ProgramW6432, process.env.LOCALAPPDATA && path.join(process.env.LOCALAPPDATA, 'Programs')]
  .filter(Boolean).filter((d, i, a) => a.indexOf(d) === i);
const findProgram = rel => programDirs().map(d => path.join(d, rel)).find(f => fs.existsSync(f)) || null;
const run = (exe, args, opts = {}) => new Promise(res => execFile(exe, args, { timeout: 180000, windowsHide: true, ...opts }, (err, so, se) => res({ err, out: String(se || so || (err && err.message) || '') })));
const made = f => fs.existsSync(f) && fs.statSync(f).size > 0;

// three ways to turn a Word file into PDF, tried in this order; each returns true when the PDF is there
async function viaOnlyOffice(from, to, work) {
  const x2t = findProgram('ONLYOFFICE\\DesktopEditors\\converter\\x2t.exe');
  if (!x2t) return false;
  fs.mkdirSync(path.join(work, 'tmp'), { recursive: true });
  const allFonts = path.join(process.env.LOCALAPPDATA || '', 'ONLYOFFICE', 'DesktopEditors', 'data', 'fonts', 'AllFonts.js');   // without it x2t fails ("DoctRenderer")
  const xml = '<?xml version="1.0" encoding="utf-8"?>\n<TaskQueueDataConvert xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xmlns:xsd="http://www.w3.org/2001/XMLSchema">\n' +
    `<m_sFileFrom>${esc(from)}</m_sFileFrom>\n<m_sFileTo>${esc(to)}</m_sFileTo>\n<m_nFormatTo>513</m_nFormatTo>\n` +
    (fs.existsSync(allFonts) ? `<m_sAllFontsPath>${esc(allFonts)}</m_sAllFontsPath>\n` : '') +
    `<m_sFontDir>${esc(path.join(process.env.WINDIR || 'C:\\Windows', 'Fonts'))}</m_sFontDir>\n<m_sTempDir>${esc(path.join(work, 'tmp'))}</m_sTempDir>\n</TaskQueueDataConvert>\n`;
  const params = path.join(work, 'params.xml');
  fs.writeFileSync(params, xml, 'utf8');
  await run(x2t, [params]);
  return made(to);
}
async function viaWord(from, to) {
  // Microsoft Word, if installed, driven in the background (the file is opened read-only)
  const ps = "$ErrorActionPreference='Stop'; $w = New-Object -ComObject Word.Application; try { $w.Visible = $false; $w.DisplayAlerts = 0; " +
    "$d = $w.Documents.Open($env:EP_FROM, $false, $true, $false); $d.ExportAsFixedFormat($env:EP_TO, 17); $d.Close(0) } finally { $w.Quit() }";
  await run('powershell.exe', ['-NoProfile', '-NonInteractive', '-ExecutionPolicy', 'Bypass', '-Command', ps], { env: { ...process.env, EP_FROM: from, EP_TO: to } });
  return made(to);
}
async function viaLibreOffice(from, to, work) {
  const soffice = findProgram('LibreOffice\\program\\soffice.exe');
  if (!soffice) return false;
  await run(soffice, ['--headless', '--norestore', '--convert-to', 'pdf', '--outdir', work, from]);
  return made(to);
}

// ---------------------------------------------------------------- pictures -> PDF (a photo or a scan of the exam)
/** How a phone photo must be turned to be seen the right way up (the EXIF "orientation" in the JPEG): 0, 90, 180 or 270 degrees clockwise. */
function photoTurn(buf) {
  try {
    if (buf[0] !== 0xFF || buf[1] !== 0xD8) return 0;
    let i = 2;
    while (i + 4 < buf.length && buf[i] === 0xFF) {
      const m = buf[i + 1], len = buf.readUInt16BE(i + 2);
      if (m === 0xDA) return 0;                                       // the picture itself starts: no orientation found
      if (m === 0xE1 && buf.toString('ascii', i + 4, i + 8) === 'Exif') {
        const t = i + 10, le = buf.toString('ascii', t, t + 2) === 'II';
        const r16 = o => le ? buf.readUInt16LE(o) : buf.readUInt16BE(o), r32 = o => le ? buf.readUInt32LE(o) : buf.readUInt32BE(o);
        const ifd = t + r32(t + 4), n = r16(ifd);
        for (let k = 0; k < n; k++) {
          const e = ifd + 2 + k * 12;
          if (r16(e) === 0x0112) return { 3: 180, 4: 180, 5: 90, 6: 90, 7: 270, 8: 270 }[r16(e + 8)] || 0;
        }
        return 0;
      }
      i += 2 + len;
    }
  } catch (e) { }
  return 0;
}

/** One page per picture, on A4 (upright or across, as the picture is), the picture as big as the page allows. */
async function picturesToPdf(files) {
  const doc = await PDFDocument.create();
  for (const f of files) {
    const buf = fs.readFileSync(f);
    const isPng = buf[0] === 0x89 && buf[1] === 0x50, isJpg = buf[0] === 0xFF && buf[1] === 0xD8;
    if (!isPng && !isJpg) throw new Error(`${path.basename(f)} is not a JPG or PNG picture. Save it as JPG and open it again.`);
    const img = isPng ? await doc.embedPng(buf) : await doc.embedJpg(buf);
    const turn = isJpg ? photoTurn(buf) : 0;
    const side = turn === 90 || turn === 270;
    const sw = side ? img.height : img.width, sh = side ? img.width : img.height;      // as it is seen
    const [pw, ph] = sh >= sw ? [A4[0] * MM, A4[1] * MM] : [A4[1] * MM, A4[0] * MM];
    const s = Math.min(pw / sw, ph / sh), bx = (pw - sw * s) / 2, by = (ph - sh * s) / 2;
    const at = { 0: [bx, by], 90: [bx, by + sh * s], 180: [bx + sw * s, by + sh * s], 270: [bx + sw * s, by] }[turn];
    doc.addPage([pw, ph]).drawImage(img, { x: at[0], y: at[1], width: img.width * s, height: img.height * s, rotate: degrees(-turn) });
  }
  return Buffer.from(await doc.save());
}

/** Gives the paper as PDF bytes. A Word file is copied to a temporary folder and converted there: the teacher's file is only read. */
async function toPdf(file) {
  const ext = path.extname(file).toLowerCase();
  if (ext === '.pdf') return fs.readFileSync(file);
  if (PICTURES.includes(ext)) return picturesToPdf([file]);
  if (!WORD_FILES.includes(ext)) throw new Error('Open a Word file (.docx, .doc, .odt, .rtf), a PDF, or a picture (.jpg, .png).');
  const work = fs.mkdtempSync(path.join(os.tmpdir(), 'exampapers-'));
  try {
    const from = path.join(work, 'paper' + ext);
    fs.copyFileSync(file, from);
    const to = path.join(work, 'paper.pdf');
    if (await viaOnlyOffice(from, to, work) || await viaWord(from, to) || await viaLibreOffice(from, to, work)) return fs.readFileSync(to);
    throw new Error('This Word file could not be turned into PDF on this PC. Open it in Word, ONLYOFFICE or LibreOffice, save it as PDF, and open the PDF here.');
  } finally {
    try { fs.rmSync(work, { recursive: true, force: true }); } catch (e) { }
  }
}

// ---------------------------------------------------------------- the name bands (drawn by Chromium: real joined-up cursive)
function bandHtml(items, W = BAND_W) {
  const font = pathToFileURL(path.join(__dirname, '..', 'app', 'papers', 'fonts', 'PlaywriteFRTrad.ttf')).href;
  const one = it => `
<section class="band">
  <div class="left">
    <div class="row model"><span class="lbl">Name</span><div class="lines"><i class="t"></i><i class="x"></i><i class="b"></i><i class="d"></i><svg class="tx"><text x="1.5mm" y="${ROW.b}mm">${esc(it.name)}</text></svg></div></div>
    <div class="row copy"><span class="lbl">✎</span><div class="lines"><i class="t"></i><i class="x"></i><i class="b"></i><i class="d"></i></div></div>
  </div>
  <div class="right">
    <div class="boxes">
      <div class="bx"><small>Level</small><b>${esc(it.level)}</b></div>
      <div class="bx"><small>Class</small><b>${esc(it.cls)}</b></div>
      <div class="bx"><small>N°</small><b>${esc(it.num)}</b></div>
    </div>
    <div class="school"><span>${esc(it.school || '')}</span>${it.code ? `<b class="code" title="copy code">${esc(it.code)}</b>` : ''}</div>
  </div>
</section>`;
  return `<!DOCTYPE html><html><head><meta charset="utf-8"><style>
@font-face { font-family: 'SchoolCursive'; src: url('${font}'); }
@page { size: ${W}mm ${BAND_H}mm; margin: 0; }
* { box-sizing: border-box; margin: 0; padding: 0; }
html, body { width: ${W}mm; }
body { font-family: 'Segoe UI', Arial, sans-serif; color: #111; -webkit-print-color-adjust: exact; }
.band { width: ${W}mm; height: ${BAND_H}mm; page-break-after: always; overflow: hidden; display: flex; gap: 2.5mm;
        border: 0.35mm solid #444; border-radius: 2.2mm; padding: 1.2mm 2mm; }
.band:last-child { page-break-after: auto; }
.left { flex: 1; display: flex; flex-direction: column; justify-content: space-between; min-width: 0; }
.row { display: flex; align-items: flex-end; gap: 1.5mm; height: ${ROW.h}mm; }
.lbl { font-size: 7pt; color: #555; width: 8mm; flex: none; padding-bottom: 2.3mm; }
.copy .lbl { font-size: 10pt; text-align: center; color: #777; }
.lines { position: relative; flex: 1; height: ${ROW.h}mm; }
.lines i { position: absolute; left: 0; right: 0; height: 0; border-top: 0.2mm solid #b9b9b9; }
.lines .t { top: var(--t, ${ROW.t}mm); }                     /* top of capitals and tall letters */
.lines .x { top: var(--x, ${ROW.x}mm); border-top: 0.2mm dashed #c4c4c4; }   /* top of small letters */
.lines .b { top: var(--b, ${ROW.b}mm); border-top: 0.3mm solid #555; }        /* the line the letters sit on */
.lines .d { top: var(--d, ${ROW.d}mm); }                     /* bottom of g, j, y */
.tx { position: absolute; left: 0; top: 0; width: 100%; height: 100%; overflow: visible; }
.tx text { font-family: 'SchoolCursive'; fill: #000; }
.right { width: 54mm; flex: none; display: flex; flex-direction: column; justify-content: space-between; }
.boxes { display: flex; gap: 1.6mm; }
.bx { border: 0.3mm solid #333; border-radius: 1mm; height: 9.6mm; display: flex; flex-direction: column; align-items: center; justify-content: flex-start; }
.bx:nth-child(1) { width: 20mm; } .bx:nth-child(2) { width: 13mm; } .bx:nth-child(3) { width: 16mm; }
.bx small { font-size: 6pt; color: #555; line-height: 1; padding-top: 0.6mm; }
.bx b { font-size: 13pt; line-height: 1; padding-top: 0.5mm; font-weight: 700; letter-spacing: 0.3mm; }
.school { height: 8.2mm; display: flex; align-items: center; gap: 1.5mm; overflow: hidden; }
.school span { flex: 1; min-width: 0; font-size: 8pt; font-weight: 600; color: #222; white-space: nowrap; overflow: hidden; text-align: center; }
.school .code { flex: none; font-family: Consolas, 'Courier New', monospace; font-size: 8.5pt; font-weight: 700; letter-spacing: 0.4mm; color: #333;
                border: 0.25mm solid #777; border-radius: 0.8mm; padding: 0.3mm 0.8mm 0.2mm 1.2mm; }
</style></head><body>${items.map(one).join('')}
<script>
// The guide lines follow the font: capitals reach the top line, small letters the dashed line, g/j/y the line under.
// A very long name gets a smaller size so it stays on its line.
document.fonts.ready.then(() => {
  const c = document.createElement('canvas').getContext('2d'); c.font = "100px 'SchoolCursive'";
  const m = s => c.measureText(s);
  const cap = m('BHKLhlkd').actualBoundingBoxAscent / 100, xh = m('xnmeuvw').actualBoundingBoxAscent / 100, desc = m('gjypq').actualBoundingBoxDescent / 100;
  const room = ${ROW.h} - 0.6, mmPerEm = room / (cap + desc), top = 0.3, base = top + cap * mmPerEm;
  const r = document.documentElement.style;
  r.setProperty('--t', top + 'mm'); r.setProperty('--x', (base - xh * mmPerEm) + 'mm'); r.setProperty('--b', base + 'mm'); r.setProperty('--d', (base + desc * mmPerEm) + 'mm');
  const px = 96 / 25.4, size = mmPerEm * px;
  document.querySelectorAll('.tx text').forEach(n => {
    n.setAttribute('y', base + 'mm');
    let s = size; n.style.fontSize = s + 'px';
    const w = n.ownerSVGElement.clientWidth - 3 * px;
    while (n.getComputedTextLength() > w && s > size * 0.55) { s *= 0.97; n.style.fontSize = s + 'px'; }
  });
  // a long school name gets a smaller size so it stays on one line
  document.querySelectorAll('.school span').forEach(n => { let s = 8; while (n.scrollWidth > n.clientWidth && s > 5) { s -= 0.25; n.style.fontSize = s + 'pt'; } });
  document.title = 'ready';
});
</script></body></html>`;
}

async function renderBands(items, W = BAND_W) {
  const work = fs.mkdtempSync(path.join(os.tmpdir(), 'exampapers-band-'));
  const html = path.join(work, 'bands.html');
  fs.writeFileSync(html, bandHtml(items, W), 'utf8');
  const win = new BrowserWindow({ show: false, width: 900, height: 300, webPreferences: { sandbox: true, backgroundThrottling: false } });
  try {
    await win.loadFile(html);
    for (let i = 0; i < 100 && win.webContents.getTitle() !== 'ready'; i++) await new Promise(r => setTimeout(r, 50));
    return await win.webContents.printToPDF({ pageSize: { width: W / 25.4, height: BAND_H / 25.4 }, margins: { top: 0, bottom: 0, left: 0, right: 0 }, printBackground: true, preferCSSPageSize: true });
  } finally {
    win.destroy();
    try { fs.rmSync(work, { recursive: true, force: true }); } catch (e) { }
  }
}

// ---------------------------------------------------------------- the finished papers
/**
 * One copy = his pages, each shrunk a little under a name band.
 *   exam       : every copy on A4 (one paper per pupil for a one-page exam)
 *   assessment : two A5 copies side by side on landscape A4; papers = ceil(copies / 2)
 * items: [{ name, level, cls, num, school, code }] in class order (spare copies have an empty name and number).
 */
async function compose(srcBytes, items, kind, everyPage, only) {
  const src = await PDFDocument.load(srcBytes, { ignoreEncryption: true });
  const out = await PDFDocument.create();
  out.setTitle('Exam papers'); out.setCreator('Exam Papers'); out.setProducer('Exam Papers');
  let want = (only && only.length) ? only.filter(i => Number.isInteger(i) && i >= 0 && i < src.getPageCount()) : [];   // the pages he ticked
  if (!want.length) want = src.getPageIndices();
  // each page as it is seen: only its visible part (crop box), turned the way it is shown (page rotation)
  const srcPages = want.map(i => src.getPage(i));
  const boxes = srcPages.map(p => { const c = p.getCropBox(), m = p.getMediaBox();
    const left = Math.max(c.x, m.x), bottom = Math.max(c.y, m.y), right = Math.min(c.x + c.width, m.x + m.width), top = Math.min(c.y + c.height, m.y + m.height);
    return right > left && top > bottom ? { left, bottom, right, top } : { left: m.x, bottom: m.y, right: m.x + m.width, top: m.y + m.height }; });
  const embedded = await out.embedPages(srcPages, boxes);
  const pages = embedded.map((e, k) => ({ e, turn: ((srcPages[k].getRotation().angle % 360) + 360) % 360 }));
  const bw = kind === 'exam' ? BAND_W : BAND_A5;
  const bandDoc = await PDFDocument.load(await renderBands(items, bw));
  const bands = await out.embedPdf(bandDoc, bandDoc.getPageIndices());

  // one copy of page p (with or without its band) inside a cell of w x h mm whose bottom-left corner is (x0, y0) mm
  function drawCopy(page, p, band, x0, y0, w, h) {
    const top = 4, side = 4;
    const bs = Math.min(kind === 'exam' ? 1 : A5_SCALE, (w - 2 * side) / bw);
    const bandH = band ? BAND_H * bs : 0;
    const gap = band ? 1.2 : 0;
    const uw = p.e.width / MM, uh = p.e.height / MM;                 // the page before its rotation
    const side90 = p.turn === 90 || p.turn === 270;
    const sw = side90 ? uh : uw, sh = side90 ? uw : uh;                // as it is shown
    const s = band ? Math.min((w - 2 * side) / sw, (h - top - bandH - gap) / sh) : Math.min(w / sw, h / sh);
    if (band) page.drawPage(band, { x: (x0 + (w - bw * bs) / 2) * MM, y: (y0 + h - top - bandH) * MM, xScale: bs, yScale: bs });
    const ph = sh * s, px = x0 + (w - sw * s) / 2;
    const py = band ? y0 + h - top - bandH - gap - ph : y0 + (h - ph) / 2;
    // a rotated page turns around its bottom-left corner, so its corner moves to keep it inside the same place
    const at = { 0: [px, py], 90: [px, py + sh * s], 180: [px + sw * s, py + sh * s], 270: [px + sw * s, py] }[p.turn] || [px, py];
    page.drawPage(p.e, { x: at[0] * MM, y: at[1] * MM, xScale: s, yScale: s, rotate: degrees(-p.turn) });
  }

  if (kind === 'exam') {
    items.forEach((it, i) => pages.forEach((p, pi) => {
      const page = out.addPage([A4[0] * MM, A4[1] * MM]);
      drawCopy(page, p, (pi === 0 || everyPage) ? bands[i] : null, 0, 0, A4[0], A4[1]);
    }));
  } else {
    const W = A4[1], H = A4[0], half = W / 2;
    for (let i = 0; i < items.length; i += 2) {
      pages.forEach((p, pi) => {
        const page = out.addPage([W * MM, H * MM]);
        for (let k = 0; k < 2 && i + k < items.length; k++)
          drawCopy(page, p, (pi === 0 || everyPage) ? bands[i + k] : null, k * half, 0, half, H);
        page.drawLine({ start: { x: half * MM, y: 4 * MM }, end: { x: half * MM, y: (H - 4) * MM }, thickness: 0.4, color: rgb(0.65, 0.65, 0.65), dashArray: [3, 3] });   // cutting line
      });
    }
  }
  return { bytes: await out.save(), sheets: out.getPageCount(), srcPages: pages.length };
}

module.exports = { readClasses, toPdf, picturesToPdf, compose, WORD_FILES, PICTURES };

// Exam Papers – window, menus and the jobs the page asks for.
const { app, BrowserWindow, ipcMain, dialog, shell } = require('electron');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { pathToFileURL } = require('url');
const { PDFDocument } = require('pdf-lib');
const papers = require('./papers');
const lists = require('./papers-lists');
const codes = require('./codes');
const codesFile = () => path.join(app.getPath('userData'), 'codes.json');

const { getWin } = require('./shell-state');
let source = null;      // { file, bytes }  the opened paper, as PDF
let made = null;        // { bytes, kind, sheets, label }  the newest papers made
let lastRun = 0;        // number of the newest "make" asked for (an older one finishing late is not kept)
const settingsFile = () => path.join(app.getPath('userData'), 'settings-papers.json');
const settings = (() => { try { return JSON.parse(fs.readFileSync(settingsFile(), 'utf8')); } catch (e) { return {}; } })();
const saveSettings = () => { try { fs.writeFileSync(settingsFile(), JSON.stringify(settings, null, 1)); } catch (e) { } };


app.on('will-quit', () => { if (printDir) try { fs.rmSync(printDir, { recursive: true, force: true }); } catch (e) { } });

// a file name Windows accepts (class names are typed by the teacher: "4PS/3" or "A:B" are not allowed in names)
const fileSafe = s => String(s).replace(/[<>:"/\\|?*\x00-\x1f]/g, '-').replace(/[. ]+$/, '').trim() || 'papers';

const safe = fn => async (...a) => { try { return await fn(...a); } catch (e) { return { error: e.message || String(e) }; } };

ipcMain.handle('pa:classes', safe(() => papers.readClasses()));

// "My classes": the teacher's own lists (kept in this app's folder, my-classes.json)
const myFile = () => path.join(app.getPath('userData'), 'my-classes.json');
ipcMain.handle('pa:my-get', safe(() => lists.load(myFile())));
ipcMain.handle('pa:my-save', safe((e, data) => { lists.save(myFile(), data); return { ok: true }; }));
ipcMain.handle('pa:import-rows', safe(async () => {
  const r = await dialog.showOpenDialog(getWin(), {
    title: 'Import the names of a class', defaultPath: settings.importDir || app.getPath('documents'),
    filters: [{ name: 'Excel, CSV or text', extensions: ['xlsx', 'xlsm', 'xls', 'csv', 'txt'] }], properties: ['openFile']
  });
  if (r.canceled || !r.filePaths.length) return { canceled: true };
  settings.importDir = path.dirname(r.filePaths[0]); saveSettings();
  const rows = lists.readRows(r.filePaths[0]).slice(0, 400).map(row => row.slice(0, 30));
  if (!rows.length) throw new Error('No names were found in this file.');
  return { rows, name: path.basename(r.filePaths[0]) };
}));

// the paper: a Word file, a PDF, or one or more pictures (each picture = one page, in name order)
ipcMain.handle('pa:open', safe(async (e, given) => {
  let files = (Array.isArray(given) ? given : given ? [given] : []).filter(f => typeof f === 'string');
  if (!files.length) {
    const r = await dialog.showOpenDialog(getWin(), {
      title: 'Open the exam or assessment (for pictures: choose all the pages at once)', defaultPath: settings.lastDir || app.getPath('documents'),
      filters: [{ name: 'Word, PDF or pictures', extensions: [...papers.WORD_FILES, '.pdf', ...papers.PICTURES].map(x => x.slice(1)) }],
      properties: ['openFile', 'multiSelections']
    });
    if (r.canceled || !r.filePaths.length) return { canceled: true };
    files = r.filePaths;
  }
  const isPic = f => papers.PICTURES.includes(path.extname(f).toLowerCase());
  if (files.length > 1 && !files.every(isPic)) throw new Error('Several files at once work only for pictures (one picture per page). Open a Word file or a PDF on its own.');
  files.sort((a, b) => path.basename(a).localeCompare(path.basename(b), undefined, { numeric: true }));
  const file = files[0];
  settings.lastDir = path.dirname(file); saveSettings();
  const bytes = files.length > 1 ? await papers.picturesToPdf(files) : await papers.toPdf(file);
  source = { file, bytes };
  const d = await PDFDocument.load(bytes, { ignoreEncryption: true });
  if (!d.getPageCount()) throw new Error('This file has no pages.');
  const sizes = d.getPages().map(p => [Math.round(p.getWidth() / 72 * 25.4), Math.round(p.getHeight() / 72 * 25.4)]);
  const name = path.basename(file) + (files.length > 1 ? ` + ${files.length - 1} more picture${files.length > 2 ? 's' : ''}` : '');
  return { name, file, pages: d.getPageCount(), sizes, picture: isPic(file) };
}));

ipcMain.handle('pa:make', safe(async (e, job) => {
  if (!source) throw new Error('Open a paper first.');
  lastRun = Math.max(lastRun, job.run || 0);
  const items = job.items.map(it => ({ name: it.name || '', school: String(job.school || '').slice(0, 80), level: it.level, cls: it.cls, num: it.num === '' || it.num == null ? '' : String(it.num).padStart(2, '0') }));
  if (!items.length) throw new Error('Tick at least one pupil.');
  const fresh = codes.fresh(items.length, codes.load(codesFile()));     // new codes each time: they are kept only once printed or saved
  items.forEach((it, i) => { it.code = fresh[i]; });
  const r = await papers.compose(source.bytes, items, job.kind, !!job.everyPage, job.pages);
  if ((job.run || 0) < lastRun) return { stale: true };      // a newer one was asked for meanwhile: keep that one
  made = { bytes: r.bytes, kind: job.kind, sheets: r.sheets, label: job.label, items, run: null };
  return { bytes: r.bytes, sheets: r.sheets, codes: items.map(it => it.code) };
}));

ipcMain.handle('pa:save', safe(async () => {
  if (!made) throw new Error('Nothing made yet.');
  const base = fileSafe(source ? path.basename(source.file).replace(/\.[^.]+$/, '') : 'papers');
  const dir = settings.saveDir || path.join(app.getPath('documents'), 'Exam Papers');
  try { fs.mkdirSync(dir, { recursive: true }); } catch (e) { }
  const r = await dialog.showSaveDialog(getWin(), { title: 'Save the papers as PDF', defaultPath: path.join(dir, `${base} - ${fileSafe(made.label)}.pdf`), filters: [{ name: 'PDF', extensions: ['pdf'] }] });
  if (r.canceled || !r.filePath) return { canceled: true };
  if (source && path.resolve(r.filePath).toLowerCase() === path.resolve(source.file).toLowerCase()) throw new Error('That is your original file. Choose another name.');
  fs.writeFileSync(r.filePath, made.bytes);
  settings.saveDir = path.dirname(r.filePath); saveSettings();
  keepCodes('saved');
  return { file: r.filePath };
}));
// the codes of the papers just printed or saved go into the list (once per set of papers, however often it is printed)
function keepCodes(how) {
  const data = codes.load(codesFile());
  let r = made.run && data.runs.find(x => x.id === made.run);
  if (!r) {
    r = { id: Date.now().toString(36) + Math.random().toString(36).slice(2, 6), at: new Date().toISOString(), how: [],
      paper: source ? path.basename(source.file) : '', kind: made.kind, label: made.label, school: made.items[0] ? made.items[0].school : '',
      copies: made.items.map(it => ({ code: it.code, name: it.name, level: it.level, cls: it.cls, num: it.num })) };
    data.runs.push(r);
    made.run = r.id;
  }
  if (!r.how.includes(how)) r.how.push(how);
  codes.save(codesFile(), data);
}
ipcMain.handle('pa:codes-list', safe(() => codes.load(codesFile())));
ipcMain.handle('pa:codes-find', safe((e, typed) => codes.find(codes.load(codesFile()), typed)));
ipcMain.handle('pa:codes-remove', safe((e, id) => { const d = codes.load(codesFile()); d.runs = d.runs.filter(r => r.id !== id); codes.save(codesFile(), d); return { ok: true }; }));
ipcMain.handle('pa:source-bytes', () => source ? source.bytes : null);
ipcMain.handle('pa:show-file', (e, f) => { if (typeof f === 'string' && fs.existsSync(f)) shell.showItemInFolder(f); });
ipcMain.handle('pa:about', () => ({ version: app.getVersion(), electron: process.versions.electron }));
ipcMain.handle('pa:open-licence', () => shell.openPath(path.join(__dirname, '..', 'app', 'papers', 'fonts', 'OFL.txt')));

// the Windows default printer (newer Electron no longer says which one it is)
const defaultPrinter = () => new Promise(res => require('child_process').execFile('reg', ['query', 'HKCU\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Windows', '/v', 'Device'],
  { windowsHide: true, timeout: 5000 }, (err, out) => res(err ? '' : ((String(out).match(/Device\s+REG_SZ\s+([^,\r\n]+)/) || [])[1] || '').trim())));
ipcMain.handle('pa:printers', safe(async () => {
  const [list, def] = await Promise.all([getWin().webContents.getPrintersAsync(), defaultPrinter()]);
  return { printers: list.map(p => ({ name: p.name, display: p.displayName || p.name, isDefault: p.isDefault === true || p.name === def })), last: settings.printer || '' };
}));

// Printing: the page draws every finished page at 300 dpi (in the visible window: Windows slows hidden ones down),
// the pictures go to a temporary folder, a hidden window lays them out one per sheet and sends them to the printer.
let printDir = null;
ipcMain.handle('pa:print-start', safe(() => {
  if (printDir) try { fs.rmSync(printDir, { recursive: true, force: true }); } catch (e) { }
  printDir = fs.mkdtempSync(path.join(os.tmpdir(), 'exampapers-print-'));
  return { ok: true };
}));
ipcMain.handle('pa:print-page', safe((e, i, buf) => { if (!printDir || !Number.isInteger(i)) throw new Error('Printing was not started.'); fs.writeFileSync(path.join(printDir, `p${String(i).padStart(4, '0')}.jpg`), Buffer.from(buf)); return { ok: true }; }));
ipcMain.handle('pa:print', safe(async (e, deviceName) => {
  if (!made || !printDir) throw new Error('Nothing made yet.');
  settings.printer = deviceName; saveSettings();
  const landscape = made.kind !== 'exam';
  const imgs = fs.readdirSync(printDir).filter(f => f.endsWith('.jpg')).sort();
  if (imgs.length !== made.sheets) throw new Error('The pages could not be prepared for printing.');
  const html = `<!DOCTYPE html><html><head><meta charset="utf-8"><style>
@page { size: A4 ${landscape ? 'landscape' : 'portrait'}; margin: 0 } * { margin: 0; padding: 0 }
img { display: block; width: ${landscape ? '297mm' : '210mm'}; height: ${landscape ? '210mm' : '297mm'}; page-break-after: always; }
img:last-child { page-break-after: auto; }</style></head><body>${imgs.map(f => `<img src="${pathToFileURL(path.join(printDir, f)).href}">`).join('')}</body></html>`;
  const file = path.join(printDir, 'print.html');
  fs.writeFileSync(file, html, 'utf8');
  const pw = new BrowserWindow({ show: false, width: 800, height: 1100, webPreferences: { sandbox: true, backgroundThrottling: false } });
  try {
    await pw.loadFile(file);
    await new Promise((res, rej) => pw.webContents.print({
      silent: true, deviceName, printBackground: true, landscape, pageSize: 'A4', copies: 1,
      margins: { marginType: 'none' }
    }, (ok, why) => ok ? res() : rej(new Error('The printer did not take the papers (' + (why || 'unknown reason') + ').'))));
    keepCodes('printed');
    return { ok: true, sheets: made.sheets };
  } finally {
    pw.destroy();
    try { fs.rmSync(printDir, { recursive: true, force: true }); } catch (e) { }
    printDir = null;
  }
}));

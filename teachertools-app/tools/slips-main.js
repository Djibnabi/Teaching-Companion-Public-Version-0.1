// Name Slips – window and the jobs the page asks for (reading lists, the teacher's own spellings, printing, PDF).
const { app, BrowserWindow, ipcMain, dialog, shell } = require('electron');
const fs = require('fs');
const os = require('os');
const path = require('path');
const lists = require('./slips-lists');

const { getWin } = require('./shell-state');
const userFile = n => path.join(app.getPath('userData'), n);
const settings = (() => { try { return JSON.parse(fs.readFileSync(userFile('settings-slips.json'), 'utf8')); } catch (e) { return {}; } })();
const saveSettings = () => { try { fs.writeFileSync(userFile('settings-slips.json'), JSON.stringify(settings, null, 1)); } catch (e) { } };
const safe = fn => async (...a) => { try { return await fn(...a); } catch (e) { return { error: e.message || String(e) }; } };
const fileSafe = s => String(s).replace(/[<>:"/\\|?*\x00-\x1f]/g, '-').replace(/[. ]+$/, '').trim() || 'name slips';


// ---------- names from Teaching Companion (read only: this app never writes its data) ----------
ipcMain.handle('sl:tc-classes', safe(() => {
  const f = path.join(process.env.APPDATA || '', 'TeachingCompanion', 'data2.json');
  if (!fs.existsSync(f)) return { classes: [] };
  const d = JSON.parse(fs.readFileSync(f, 'utf8'));
  const st = d.settings || {}, schools = d.schools || [];
  // the current school: learners are tied to the school's id (as Exam Papers does it)
  const cur = (st.curSchool && schools.some(x => x.id === st.curSchool)) ? st.curSchool : (schools[0] ? schools[0].id : '');
  const schoolOf = x => x.school || (schools[0] ? schools[0].id : '');
  const school = (schools.find(x => x.id === cur) || {}).name || st.school || '';
  const trash = new Set((d.trash || []).map(t => t && t.id));
  const nb = d.nb || {};
  const byClass = new Map();
  for (const x of d.learners || []) {
    if (trash.has(x.id) || schoolOf(x) !== cur) continue;
    const k = `${x.level} ${x.group}`;
    if (!byClass.has(k)) byClass.set(k, []);
    byClass.get(k).push(x);
  }
  const order = ['3PS', '4PS', '5PS'];
  const classes = [...byClass.entries()].sort((a, b) => (order.indexOf(a[0].split(' ')[0]) - order.indexOf(b[0].split(' ')[0])) || a[0].localeCompare(b[0])).map(([label, ls]) => {
    const num = (x, i) => { const v = parseInt(nb[`${x.id}|0|num`], 10); return isNaN(v) ? 1000 + i : v; };
    const names = ls.map((x, i) => ({ x, n: num(x, i) })).sort((a, b) => a.n - b.n).map(o => o.x.name.trim());
    return { label, names };
  });
  return { classes, school };
}));

// ---------- a list file: Excel (every sheet), CSV or text ----------
ipcMain.handle('sl:open-list', safe(async (e, given) => {
  let file = typeof given === 'string' ? given : null;
  if (!file) {
    const r = await dialog.showOpenDialog(getWin(), {
      title: 'Open a list of names', defaultPath: settings.listDir || app.getPath('downloads'),
      filters: [{ name: 'Excel, CSV or text', extensions: ['xlsx', 'xlsm', 'xls', 'csv', 'txt'] }], properties: ['openFile']
    });
    if (r.canceled || !r.filePaths.length) return { canceled: true };
    file = r.filePaths[0];
  }
  settings.listDir = path.dirname(file); saveSettings();
  const sheets = lists.readSheets(file).map(s => ({ name: s.name, rows: s.rows.slice(0, 600).map(r => r.slice(0, 40)) }));
  if (!sheets.length) throw new Error('No names were found in this file.');
  return { file: path.basename(file), sheets };
}));

// ---------- the teacher's own spellings (Arabic -> English), remembered for next time ----------
ipcMain.handle('sl:mine-get', safe(() => { try { return JSON.parse(fs.readFileSync(userFile('my-spellings.json'), 'utf8')); } catch (e) { return {}; } }));
ipcMain.handle('sl:mine-save', safe((e, data) => {
  const f = userFile('my-spellings.json'), tmp = f + '.tmp';
  fs.mkdirSync(path.dirname(f), { recursive: true });
  fs.writeFileSync(tmp, JSON.stringify(data, null, 1), 'utf8'); fs.renameSync(tmp, f);
  return { ok: true };
}));
ipcMain.handle('sl:font', () => fs.readFileSync(path.join(__dirname, '..', 'app', 'slips', 'fonts', 'PlaywriteFRTrad.ttf')).toString('base64'));

// ---------- the finished slips: a hidden window lays out the page (vector text, the cursive font joins) ----------
async function withPage(html, job) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'nameslips-'));
  const file = path.join(dir, 'slips.html');
  fs.writeFileSync(file, html, 'utf8');
  const pw = new BrowserWindow({ show: false, width: 900, height: 1200, webPreferences: { sandbox: true, backgroundThrottling: false } });
  try {
    await pw.loadFile(file);
    await pw.webContents.executeJavaScript('window.__ready || new Promise(r => { const t = setInterval(() => { if (window.__ready) { clearInterval(t); r(true); } }, 50); setTimeout(() => r(true), 8000); })');
    return await job(pw);
  } finally { pw.destroy(); try { fs.rmSync(dir, { recursive: true, force: true }); } catch (e) { } }
}
ipcMain.handle('sl:save-pdf', safe(async (e, html, label) => {
  const dir = settings.saveDir || path.join(app.getPath('documents'), 'Name Slips');
  try { fs.mkdirSync(dir, { recursive: true }); } catch (e) { }
  const r = await dialog.showSaveDialog(getWin(), { title: 'Save the name slips as PDF', defaultPath: path.join(dir, `${fileSafe(label || 'Name slips')} - name slips.pdf`), filters: [{ name: 'PDF', extensions: ['pdf'] }] });
  if (r.canceled || !r.filePath) return { canceled: true };
  const bytes = await withPage(html, pw => pw.webContents.printToPDF({ pageSize: 'A4', printBackground: true, margins: { marginType: 'none' }, preferCSSPageSize: true }));
  fs.writeFileSync(r.filePath, bytes);
  settings.saveDir = path.dirname(r.filePath); saveSettings();
  return { file: r.filePath };
}));
const defaultPrinter = () => new Promise(res => require('child_process').execFile('reg', ['query', 'HKCU\\Software\\Microsoft\\Windows NT\\CurrentVersion\\Windows', '/v', 'Device'],
  { windowsHide: true, timeout: 5000 }, (err, out) => res(err ? '' : ((String(out).match(/Device\s+REG_SZ\s+([^,\r\n]+)/) || [])[1] || '').trim())));
ipcMain.handle('sl:printers', safe(async () => {
  const [list, def] = await Promise.all([getWin().webContents.getPrintersAsync(), defaultPrinter()]);
  return { printers: list.map(p => ({ name: p.name, display: p.displayName || p.name, isDefault: p.isDefault === true || p.name === def })), last: settings.printer || '' };
}));
ipcMain.handle('sl:print', safe(async (e, html, deviceName) => {
  settings.printer = deviceName; saveSettings();
  await withPage(html, pw => new Promise((res, rej) => pw.webContents.print({
    silent: true, deviceName, printBackground: true, pageSize: 'A4', landscape: false, copies: 1, margins: { marginType: 'none' }
  }, (ok, why) => ok ? res() : rej(new Error('The printer did not take the slips (' + (why || 'unknown reason') + ').')))));
  return { ok: true };
}));
ipcMain.handle('sl:show-file', (e, f) => { if (typeof f === 'string' && fs.existsSync(f)) shell.showItemInFolder(f); });
ipcMain.handle('sl:about', () => ({ version: app.getVersion() }));

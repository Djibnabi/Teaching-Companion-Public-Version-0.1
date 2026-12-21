// Teacher Tools – one app, three tools: Exam Papers, Name Slips, Name Corrector.
// This file only opens the window (one copy of the app at a time) and starts the three tools; each tool keeps its own jobs in tools/.
const { app, BrowserWindow, ipcMain, shell } = require('electron');
const fs = require('fs');
const path = require('path');
const state = require('./tools/shell-state');

// The old separate apps kept their files in their own folders: copy them over once, never overwrite what is already here.
function migrate() {
  const base = app.getPath('appData'), here = app.getPath('userData');
  const take = (oldApp, from, to) => {
    try {
      const src = path.join(base, oldApp, from), dst = path.join(here, to);
      if (fs.existsSync(src) && !fs.existsSync(dst)) { fs.mkdirSync(here, { recursive: true }); fs.copyFileSync(src, dst); }
    } catch (e) { }
  };
  take('Exam Papers', 'my-classes.json', 'my-classes.json');
  take('Exam Papers', 'codes.json', 'codes.json');
  take('Exam Papers', 'settings.json', 'settings-papers.json');
  take('Name Slips', 'my-spellings.json', 'my-spellings.json');
  take('Name Slips', 'settings.json', 'settings-slips.json');
}

// The project page (new versions, reinstalling). The address is fixed here on purpose.
const PAGE = 'https://github.com/Djibnabi/Teaching-Companion-Public-Version-0.1';
ipcMain.handle('app:open-page', () => shell.openExternal(PAGE + '/releases'));

function createWindow() {
  const win = new BrowserWindow({
    width: 1340, height: 880, minWidth: 1050, minHeight: 640, title: 'Teacher Tools', backgroundColor: '#f4f1ea',
    icon: path.join(__dirname, 'app', 'icon.png'),
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, nodeIntegration: false, nodeIntegrationInSubFrames: true }
  });
  state.setWin(win);
  win.setMenuBarVisibility(false);
  win.loadFile(path.join(__dirname, 'app', 'index.html'));
  win.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
}

if (!app.requestSingleInstanceLock()) app.quit();
else {
  app.on('second-instance', () => { const w = state.getWin(); if (w) { if (w.isMinimized()) w.restore(); w.focus(); } });
  app.whenReady().then(() => {
    migrate();
    require('./tools/papers-main');
    require('./tools/slips-main');
    require('./tools/corrector-main');
    createWindow();
  });
}
app.on('window-all-closed', () => app.quit());

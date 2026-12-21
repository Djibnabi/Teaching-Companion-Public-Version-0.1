// What the three tools may ask the app to do. Every request name starts with the tool's own letters, so the tools cannot get in each other's way.
const { contextBridge, ipcRenderer, webUtils } = require('electron');
const call = pfx => name => (...a) => ipcRenderer.invoke(pfx + ':' + name, ...a);
const pa = call('pa'), sl = call('sl'), nc = call('nc');
contextBridge.exposeInMainWorld('papers', {
  classes: pa('classes'), myGet: pa('my-get'), mySave: pa('my-save'), importRows: pa('import-rows'), open: pa('open'), make: pa('make'),
  save: pa('save'), sourceBytes: pa('source-bytes'), showFile: pa('show-file'), printers: pa('printers'), print: pa('print'),
  printStart: pa('print-start'), printPage: pa('print-page'), about: pa('about'), codesList: pa('codes-list'), codesFind: pa('codes-find'),
  codesRemove: pa('codes-remove'), openLicence: pa('open-licence'), pathOf: file => webUtils.getPathForFile(file)
});
contextBridge.exposeInMainWorld('ns', {
  tcClasses: sl('tc-classes'), openList: sl('open-list'), mineGet: sl('mine-get'), mineSave: sl('mine-save'), font: sl('font'),
  savePdf: sl('save-pdf'), printers: sl('printers'), print: sl('print'), showFile: sl('show-file'), about: sl('about'),
  pathOf: file => webUtils.getPathForFile(file)
});
contextBridge.exposeInMainWorld('nc', {
  load: nc('load'), save: nc('save'), othersStatus: nc('others-status'), othersApply: nc('others-apply'), showFolder: nc('show-folder')
});
contextBridge.exposeInMainWorld('shellApp', { openPage: () => ipcRenderer.invoke('app:open-page') });

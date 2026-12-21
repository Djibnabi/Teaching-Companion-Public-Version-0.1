// The one window of the app, shared by the three tools (they only need it as the parent of their dialogs and for the printer list).
let win = null;
module.exports = { getWin: () => win, setWin: w => { win = w; } };

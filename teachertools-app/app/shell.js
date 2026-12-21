// Tabs: each tool lives in its own frame, opened the first time it is chosen and kept (with what you typed) while you move between tabs.
document.querySelectorAll('nav button[data-t]').forEach(b => b.addEventListener('click', () => {
  document.querySelectorAll('nav button[data-t]').forEach(x => x.classList.toggle('on', x === b));
  document.querySelectorAll('iframe').forEach(f => {
    const on = f.id === b.dataset.t;
    f.classList.toggle('on', on);
    if (on && !f.getAttribute('src')) f.setAttribute('src', f.id + '/index.html');
  });
}));
document.getElementById('getnew').addEventListener('click', () => window.shellApp.openPage());

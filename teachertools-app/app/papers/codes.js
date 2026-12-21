// Exam Papers – "Check a code": find whose copy a code belongs to, and the list of papers printed or saved.
const CK = { data: { runs: [] }, open: new Set() };
const byId = id => document.getElementById(id);
const escC = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
const when = iso => { const d = new Date(iso); return d.toLocaleDateString('en-GB', { weekday: 'short', day: 'numeric', month: 'short', year: 'numeric' }) + ', ' + d.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' }); };
const who = x => x.name ? `<b>${escC(x.name)}</b> · ${escC(x.level)} Class ${escC(x.cls)} · N° ${escC(x.num)}` : `<b>a spare copy</b> (no name) · ${escC(x.level)} Class ${escC(x.cls)}`;
const howText = h => (h || []).map(x => x === 'printed' ? 'printed' : 'saved as PDF').join(' and ');

async function checkCode() {
  const box = byId('codeOut'), typed = byId('codeIn').value;
  if (typed.replace(/\s/g, '').length < 4) { box.innerHTML = ''; return; }
  const r = await window.papers.codesFind(typed);
  if (r.error) { box.innerHTML = `<div class="coderes bad">${escC(r.error)}</div>`; return; }
  if (!r.hits.length) {
    box.innerHTML = `<div class="coderes bad"><b>${escC(r.code)}</b> was never printed by Exam Papers on this PC.<br>This paper is not one you gave out (or it was printed on another computer).</div>`;
    return;
  }
  box.innerHTML = r.hits.map(x => `<div class="coderes ok"><b class="big">${escC(r.code)}</b><br>${who(x)}<br>
    <span class="muted">${escC(x.paper || 'paper')} · ${x.kind === 'exam' ? 'Exam (A4)' : 'Assessment (A5)'}<br>${escC(howText(x.how))} on ${escC(when(x.at))}</span>
    <div class="small-text">${x.name ? 'Check that the name on the paper is this pupil\'s. Another name = not the copy you gave this pupil.' : 'A spare copy has no printed name: the pupil wrote their name by hand.'}</div></div>`).join('');
}

async function drawRuns() {
  const r = await window.papers.codesList();
  CK.data = r && Array.isArray(r.runs) ? r : { runs: [] };
  const box = byId('runs');
  if (!CK.data.runs.length) { box.innerHTML = '<div class="empty">Nothing printed yet. When you print or save papers, their codes appear here.</div>'; return; }
  box.innerHTML = '';
  [...CK.data.runs].reverse().forEach(run => {
    const d = document.createElement('div');
    d.className = 'run' + (CK.open.has(run.id) ? ' open' : '');
    const named = run.copies.filter(x => x.name).length, spare = run.copies.length - named;
    d.innerHTML = `<div class="runbar"><span class="arrow">▸</span><span><b>${escC(run.label || '')}</b> · ${escC(run.paper || '')}</span>
      <span class="muted">${named} pupils${spare ? ` + ${spare} spare` : ''} · ${escC(howText(run.how))} · ${escC(when(run.at))}</span>
      <button class="small danger" title="Remove from the list">🗑</button></div>
      <table class="codetable"><thead><tr><th>N°</th><th>Name</th><th>Code</th></tr></thead><tbody>${run.copies.map(x =>
        `<tr><td>${escC(x.num || '')}</td><td>${x.name ? escC(x.name) : '<i class="muted">spare copy</i>'}</td><td class="cd">${escC(x.code)}</td></tr>`).join('')}</tbody></table>`;
    d.querySelector('.runbar').onclick = e => {
      if (e.target.closest('button')) return;
      if (CK.open.has(run.id)) CK.open.delete(run.id); else CK.open.add(run.id);
      d.classList.toggle('open');
    };
    d.querySelector('button').onclick = async () => {
      if (!confirm(`Remove "${run.label}" (${run.copies.length} codes) from the list?\n\nIts codes can no longer be checked afterwards.`)) return;
      await window.papers.codesRemove(run.id); drawRuns(); checkCode();
    };
    box.appendChild(d);
  });
}

byId('codeIn').oninput = () => { byId('codeIn').value = byId('codeIn').value.toUpperCase(); checkCode(); };

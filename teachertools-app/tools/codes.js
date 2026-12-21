// Exam Papers – the copy codes. Every copy gets a random code of 4 signs (a new one at each printing),
// and every printed or saved set of papers is written in a list, so a code on a paper can be checked later:
// whose copy it was, which paper, which day. Kept in this app's folder (codes.json) on this PC only.
const fs = require('fs');
const crypto = require('crypto');

// 28 signs that cannot be mixed up on paper: no 0/O, 1/I/L, 2 (Z), 5 (S), 8 (B)
const SIGNS = 'ABCDEFGHJKMNPQRSTUVWXYZ34679';
const LEN = 4;

function load(file) {
  try { const o = JSON.parse(fs.readFileSync(file, 'utf8')); if (o && Array.isArray(o.runs)) return o; } catch (e) { }
  return { runs: [] };
}
function save(file, data) {
  const tmp = file + '.tmp';
  fs.writeFileSync(tmp, JSON.stringify(data), 'utf8');
  fs.renameSync(tmp, file);
}

/** n new codes, different from each other and from every code already in the list. */
function fresh(n, data) {
  const used = new Set();
  for (const r of data.runs) for (const c of r.copies) used.add(c.code);
  const out = [];
  while (out.length < n) {
    let c = '';
    for (let i = 0; i < LEN; i++) c += SIGNS[crypto.randomInt(SIGNS.length)];
    if (!used.has(c)) { used.add(c); out.push(c); }
  }
  return out;
}

/** What he typed, made comparable: capitals, no spaces; signs that look alike are read as the sign used. */
function clean(s) {
  return String(s || '').toUpperCase().replace(/[^A-Z0-9]/g, '')
    .replace(/0/g, 'O').replace(/[1IL]/g, 'I').replace(/2/g, 'Z').replace(/5/g, 'S').replace(/8/g, 'B')
    .replace(/O/g, '0').replace(/I/g, '1');      // O/0 and I/1/L are never used: they stay "not found"
}

function find(data, typed) {
  const c = clean(typed);
  const hits = [];
  for (const r of data.runs) for (const x of r.copies) if (x.code === c) hits.push({ ...x, at: r.at, paper: r.paper, kind: r.kind, how: r.how, school: r.school });
  return { code: c, hits };
}

module.exports = { SIGNS, LEN, load, save, fresh, find, clean };

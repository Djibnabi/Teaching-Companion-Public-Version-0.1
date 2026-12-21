// Name Slips – the printed page: 16 slips per A4 (2 columns x 8). When only 1-3 names would be left for a last page,
// they are shared out over the other pages (slips a little smaller) so no sheet is wasted.
(function (root) {
  'use strict';
  const PER = 16;

  /** How many slips go on each page. */
  function layout(n, per = PER) {
    const full = Math.floor(n / per), rem = n % per;
    if (full && rem > 0 && rem <= 3) {
      const base = Math.floor(n / full), extra = n % full;
      return Array.from({ length: full }, (_, i) => base + (i < extra ? 1 : 0));
    }
    const out = Array(full).fill(per); if (rem) out.push(rem);
    return out.length ? out : [0];
  }

  const esc = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

  /** slips = [{ name, label }]; opts = { trace: grey copy to trace, font: base64 of the cursive font } -> a whole HTML document */
  function doc(slips, opts) {
    const counts = layout(slips.length);
    let k = 0, pages = '';
    for (const c of counts) {
      const rows = Math.max(Math.ceil(c / 2), PER / 2);
      const h = 281 / rows, fs = h * 0.17, rh = h * (opts.trace ? 0.40 : 0.55);
      const cells = slips.slice(k, k + c).map(s =>
        `<div class="s" style="height:${h.toFixed(2)}mm"><i class="sc">✂</i><i class="lb">${esc(s.label || '')}</i>` +
        `<div class="r r1" style="font-size:${(opts.trace ? fs : fs * 1.25).toFixed(2)}mm;height:${rh.toFixed(2)}mm;line-height:${(rh * 1.05).toFixed(2)}mm"><span class="nm">${esc(s.name)}</span></div>` +
        (opts.trace ? `<div class="r r2" style="font-size:${fs.toFixed(2)}mm;height:${rh.toFixed(2)}mm;line-height:${(rh * 1.05).toFixed(2)}mm"><span class="nm">${esc(s.name)}</span></div>` : '') +
        `</div>`).join('');
      pages += `<section class="pg"><div class="grid" style="grid-template-rows:repeat(${rows},${h.toFixed(2)}mm)">${cells}</div></section>`;
      k += c;
    }
    return `<!doctype html><html><head><meta charset="utf-8"><style>
@font-face{font-family:PW;src:url(data:font/ttf;base64,${opts.font})}
@page{size:A4 portrait;margin:0}*{box-sizing:border-box}html,body{margin:0;background:#fff}
.pg{width:210mm;height:296.6mm;padding:8mm;page-break-after:always;overflow:hidden;background:#fff}.pg:last-child{page-break-after:auto}
.grid{display:grid;grid-template-columns:1fr 1fr}
.s{position:relative;border:.25mm dashed #aaa;margin:-.125mm;padding:0 3mm;display:flex;flex-direction:column;justify-content:center;overflow:hidden}
.sc{position:absolute;left:.8mm;top:.3mm;font:7pt 'Segoe UI Symbol';font-style:normal;color:#888}
.lb{position:absolute;right:1.5mm;top:.8mm;font:7pt Calibri,Arial;font-style:normal;color:#999}
.r{font-family:PW;white-space:nowrap;position:relative}
.r1{border-bottom:.3mm solid #333}.r1 .nm{color:#000}
.r2{border-bottom:.3mm solid #333;margin-top:1mm}.r2:before{content:"";position:absolute;left:0;right:0;top:55%;border-top:.25mm dashed #bbb}
.r2 .nm{color:#c4c4c4;position:relative}
.nm{display:inline-block}
</style></head><body>${pages}
<script>document.fonts.ready.then(()=>{document.querySelectorAll('.r').forEach(r=>{const s=r.querySelector('.nm'),w=r.clientWidth,sw=s.scrollWidth;if(sw>w)s.style.fontSize=(parseFloat(getComputedStyle(s).fontSize)*w/sw*0.98)+'px'});window.__ready=true})</script></body></html>`;
  }

  const api = { layout, doc, PER };
  if (typeof module !== 'undefined' && module.exports) module.exports = api; else root.Slips = api;
})(this);

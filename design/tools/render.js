// Renders a .dc.html board to PNG using the board's own template and logic (no canvas runtime).
// Usage: node render.js <board.dc.html> '<jobs json>' <outDir>
//   jobs json: {"w":390,"h":844,"scale":2,"transparent":true,"list":[{"name":"01-pointing","props":{"scenario":"Pointing"}}]}
// Job keys: props, frames (60 fps steps), open, sheet, needle, query, pole (steps after targeting the North Pole), t, set ({"fill.x":0.5}).
const fs = require('fs'), path = require('path');
const { chromium } = require('playwright');
const file = process.argv[2], jobs = JSON.parse(process.argv[3]), outDir = process.argv[4];
const src = fs.readFileSync(file, 'utf8');
let tpl = src.slice(src.indexOf('<x-dc>') + 6, src.indexOf('</x-dc>'));
tpl = tpl.replace(/<helmet>[\s\S]*?<\/helmet>/, '');
const code = src.slice(src.indexOf('class Component'), src.lastIndexOf('</script>'));
const fonts = `@font-face{font-family:'Heming';src:url('${'file://' + path.join(__dirname, '..', 'fonts', 'Heming-Variable.ttf')}') format('truetype');font-weight:300 700;unicode-range:U+0000-00A8,U+00AA-00AF,U+00B1-00B6,U+00B8-2021,U+2023-FFFF}`;
const page = `<!doctype html><html><head><meta charset="utf-8"><style>${fonts} body{margin:0;background:transparent}</style></head><body><div id="root"></div>
<script>
let seed = 7; Math.random = () => { seed = (seed * 16807) % 2147483647; return (seed - 1) / 2147483646; };
class DCLogic { constructor(){ this.state = {}; } forceUpdate(){} setState(){} }
window.performance = window.performance;
const TPL = ${JSON.stringify(tpl)};
const Component = (${code});
function fill(t, v) {
  t = t.replace(/<sc-for list="\\{\\{(\\w+)\\}\\}" as="(\\w+)"[^>]*>([\\s\\S]*?)<\\/sc-for>/g, (m, list, as, inner) =>
    (v[list] || []).map(item => inner.replace(new RegExp('\\\\{\\\\{' + as + '\\\\.(\\\\w+)\\\\}\\\\}', 'g'), (mm, k) => typeof item[k] === 'function' ? '' : item[k])).join(''));
  t = t.replace(/<sc-if value="\\{\\{(\\w+)\\}\\}"[^>]*>([\\s\\S]*?)<\\/sc-if>/g, (m, k, inner) => v[k] ? inner : '');
  t = t.replace(/ on[A-Z]\\w*="\\{\\{[^}]*\\}\\}"/g, '');
  return t.replace(/\\{\\{\\s*(\\w+)\\s*\\}\\}/g, (m, k) => (typeof v[k] === 'function' || v[k] === undefined) ? '' : v[k]);
}
window.renderJob = (job) => {
  seed = 7;
  const c = new Component(); c.props = job.props || {}; c.state = {};
  if (c.ensure) c.ensure();
  if (c.sim) {
    if (job.H !== undefined) { c.sim.H = job.H; }
    if (job.open) c.ui.open = true;
    for (let i = 0; i < (job.frames || 0); i++) c.step(1 / 60);
    if (job.sheet !== undefined) { c.sim.sheet.x = job.sheet; c.sim.sheet.v = 0; }
    if (job.needle !== undefined) { c.sim.needle.x = job.needle; }
    if (job.query !== undefined) c.ui.query = job.query;
    if (job.pole) { c.begin(c.pole()); for (let i = 0; i < job.pole; i++) c.step(1 / 60); }
    if (job.set) for (const k in job.set) { const [o, f] = k.split('.'); c.sim[o][f] = job.set[k]; if (f === 'x') c.sim[o].v = 0; }
    if (job.t !== undefined) c.sim.t = job.t;
  }
  document.getElementById('root').innerHTML = fill(TPL, c.renderVals());
};
</script></body></html>`;
const pagePath = path.join(require('os').tmpdir(), 'yonder-render-page.html');
fs.writeFileSync(pagePath, page);
(async () => {
  const b = await chromium.launch();
  const pg = await b.newPage({ viewport: { width: jobs.w, height: jobs.h }, deviceScaleFactor: jobs.scale || 2 });
  pg.on('pageerror', e => console.error('PAGEERR', e.message));
  await pg.goto('file://' + pagePath);
  await pg.evaluate(() => document.fonts.ready);
  for (const j of jobs.list) {
    await pg.evaluate(j => window.renderJob(j), j);
    await pg.evaluate(() => document.fonts.ready);
    await pg.waitForTimeout(150);
    await pg.screenshot({ path: path.join(outDir, j.name + '.png'), omitBackground: !!jobs.transparent, clip: { x: 0, y: 0, width: jobs.w, height: jobs.h } });
    console.log('wrote', j.name);
  }
  await b.close();
})();

const { chromium } = require('playwright'); const fs = require('fs'); const path = require('path');
const [src, out, ...names] = process.argv.slice(2);
(async () => {
  const b = await chromium.launch(); const p = await b.newPage({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 1 });
  const shim = fs.readFileSync(path.join(__dirname, 'shim.js'), 'utf8') + (process.env.NODEV ? "\ndocument.addEventListener('DOMContentLoaded',()=>{const s=document.createElement('style');s.textContent='.devbar{display:none!important}';document.head.appendChild(s)});" : '');
  const files = names.length ? names : fs.readdirSync(src).filter(f => f.endsWith('.dc.html') && !/Artboard|IconLab|CharLab|Icons/.test(f));
  fs.mkdirSync(out, { recursive: true });
  for (const f of files) {
    let h = fs.readFileSync(path.join(src, f), 'utf8').replace('<script src="./support.js"></script>', '<script>' + shim + '</script>');
    const errs = []; p.removeAllListeners('pageerror'); p.on('pageerror', e => errs.push(e.message));
    await p.setContent(h, { waitUntil: 'load' }); await p.waitForTimeout(250);
    await p.screenshot({ path: path.join(out, f.replace('.dc.html', '.png')) });
    if (errs.length) console.log(f, 'ERR', errs.join(' | '));
  }
  await b.close(); console.log('done', files.length);
})();

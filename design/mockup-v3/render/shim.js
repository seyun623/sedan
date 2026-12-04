// minimal stand-in for the canvas runtime: holes, sc-for, sc-if, onClick/onChange
window.DCLogic = class { constructor(){ this.state = {}; } setState(p){ Object.assign(this.state, p); window.__render(); } };
(function(){
  const get = (scope, path) => path.split('.').reduce((o,k)=> o==null?undefined:o[k], scope);
  let tpl, inst, fns;
  function expand(html, scope){
    // sc-for (non-nested enough for mockups)
    html = html.replace(/<sc-for list="\{\{\s*([\w.]+)\s*\}\}" as="(\w+)"[^>]*>([\s\S]*?)<\/sc-for>/g, (m, list, as, inner) => {
      const arr = get(scope, list) || [];
      return arr.map(it => expand(inner, Object.assign({}, scope, {[as]: it}))).join('');
    });
    html = html.replace(/<sc-if value="\{\{\s*([\w.]+)\s*\}\}"[^>]*>([\s\S]*?)<\/sc-if>/g, (m, p, inner) => get(scope,p) ? expand(inner, scope) : '');
    html = html.replace(/(on(?:Click|Change))="\{\{\s*([\w.]+)\s*\}\}"/gi, (m, ev, p) => { const f = get(scope,p); fns.push(f); return `data-${ev.toLowerCase()}="${fns.length-1}"`; });
    html = html.replace(/\{\{\s*([\w.]+)\s*\}\}/g, (m, p) => { const v = get(scope,p); return v==null ? '' : String(v); });
    return html;
  }
  window.__render = function(){
    fns = [];
    const root = document.getElementById('__root');
    root.innerHTML = expand(tpl, inst.renderVals());
    root.querySelectorAll('[data-onclick]').forEach(el => { const f = fns[+el.dataset.onclick]; if (typeof f === 'function') el.addEventListener('click', e => { const a = el.closest('a[href]'); if (!a || a.getAttribute('href') === '#' || !/\.html/.test(a.getAttribute('href'))) e.preventDefault(); f(e); }); });
    root.querySelectorAll('[data-onchange]').forEach(el => { const f = fns[+el.dataset.onchange]; if (typeof f === 'function') el.addEventListener('input', f); });
  };
  document.addEventListener('DOMContentLoaded', () => {
    const x = document.querySelector('x-dc');
    const helmet = x.querySelector('helmet'); if (helmet) { document.head.insertAdjacentHTML('beforeend', helmet.innerHTML); helmet.remove(); }
    tpl = x.innerHTML; x.outerHTML = '<div id="__root"></div>';
    const code = document.querySelector('script[data-dc-script]').textContent;
    const Comp = new Function('DCLogic', code + '\n;return Component;')(window.DCLogic);
    inst = new Comp(); if (!inst.state) inst.state = {};
    window.__inst = inst; window.__render();
  });
})();

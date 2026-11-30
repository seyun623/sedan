import json, os
OUT = '/tmp/claude-0/-home-user-sedan/693bc327-4deb-5ef3-93e4-b89ea3a608d5/scratchpad/mockup/project/'

FONTS = ''.join("@font-face{font-family:Pretendard;font-weight:%d;src:url(/_blob/%s) format('woff2');font-display:swap}" % (w, b)
                for w, b in [(400, '610ca6bc97b9df857c60f6a0f9802d27'), (500, '132b4f04178628abb3d3e0baf716a43b'), (600, 'cdec9e42034817031014dacdd7d81563'), (700, 'ed9bab4b15cdb08281636e467b3a0674')])
CSS = FONTS + """
:root{--brand:#0064FF;--brandT:#0050CC;--tint:#E8F3FF;--t1:#191F28;--t2:#4E5968;--t3:#5B6572;--dis:#B0B8C1;
--bg:#FFFFFF;--sunk:#F2F4F6;--surf:#FFFFFF;--line:#E5E8EB;--line2:#F2F4F6;--ok:#0A7A4B;--okT:#E6F7EF;--neg:#D6334F;--onBrand:#FFFFFF;--chev:#B0B8C1}
.dark{--brand:#6FA8FF;--brandT:#8DBBFF;--tint:#16294A;--t1:#F2F4F6;--t2:#C4CBD4;--t3:#A3ACB8;--dis:#4E5968;
--bg:#101318;--sunk:#101318;--surf:#1C2028;--line:#2A2F38;--line2:#2A2F38;--ok:#4FD18F;--okT:#12352A;--neg:#FF7A8C;--onBrand:#0B1B33;--chev:#4E5968}
body{margin:0}
*{box-sizing:border-box}
.scr{width:390px;height:844px;background:var(--sunk);font-family:Pretendard,'Noto Sans KR',sans-serif;color:var(--t1);position:relative;overflow:hidden;font-size:15px;line-height:22px;letter-spacing:-.2px}
.scr.white{background:var(--bg)}
a{text-decoration:none;color:inherit}
button{font-family:inherit;letter-spacing:inherit}
.num{font-variant-numeric:tabular-nums}
.body{position:absolute;top:0;left:0;right:0;bottom:72px;overflow:auto;padding:0 16px 24px;display:flex;flex-direction:column;gap:12px}
.body.full{bottom:0}
.h1{margin:0;font-size:22px;line-height:30px;font-weight:700}
.h2{margin:0;font-size:17px;line-height:24px;font-weight:600}
.cap{font-size:13px;line-height:18px;color:var(--t3)}
.card{background:var(--surf);border-radius:20px;padding:20px}
.top{display:flex;align-items:center;justify-content:space-between;min-height:56px;padding:4px 4px 0}
.ib{width:48px;height:48px;border:0;background:transparent;display:flex;align-items:center;justify-content:center;cursor:pointer;border-radius:12px;position:relative;color:var(--t1)}
.press{transition:transform .15s cubic-bezier(.2,.8,.2,1)}
.press:active{transform:scale(.97)}
.row{display:flex;align-items:center;gap:12px;min-height:56px}
.row .tx{flex:1;min-width:0}
.t{display:block;font-size:15px;font-weight:500}
.s{display:block;font-size:13px;line-height:18px;color:var(--t3)}
.av{width:40px;height:40px;border-radius:20px;display:flex;align-items:center;justify-content:center;flex:none}
.btn{display:flex;align-items:center;justify-content:center;width:100%;height:56px;border:0;border-radius:16px;background:var(--brand);color:var(--onBrand);font-size:17px;font-weight:600;cursor:pointer}
.btn2{display:inline-flex;align-items:center;justify-content:center;height:48px;padding:0 20px;border:0;border-radius:12px;background:var(--tint);color:var(--brandT);font-size:15px;font-weight:600;cursor:pointer}
.chip{display:inline-flex;align-items:center;min-height:40px;padding:0 16px;border-radius:999px;border:1px solid var(--line);background:var(--surf);font-size:14px;font-weight:500;color:var(--t1);cursor:pointer;position:relative}
.chip:after{content:"";position:absolute;inset:-4px 0}
.chip.on{background:var(--t1);border-color:var(--t1);color:var(--bg)}
.segw{display:flex;background:var(--sunk);border-radius:12px;padding:4px;height:44px}
.white .segw,.card .segw{background:var(--sunk)}
.seg{flex:1;border:0;border-radius:8px;background:transparent;font-size:14px;font-weight:600;color:var(--t3);cursor:pointer;transition:background .25s,color .25s}
.seg.on{background:var(--surf);color:var(--t1);box-shadow:0 1px 2px rgba(0,0,0,.08)}
.bar{height:6px;border-radius:3px;background:var(--line)}
.bar>i{display:block;height:6px;border-radius:3px;background:var(--brand)}
.tabbar{position:absolute;left:0;right:0;bottom:0;height:72px;background:var(--surf);border-top:1px solid var(--line);display:grid;grid-template-columns:repeat(5,minmax(0,1fr));padding-bottom:8px}
.tab{display:flex;flex-direction:column;align-items:center;justify-content:center;gap:4px;font-size:11px;line-height:14px;font-weight:500;color:#6B7684}
.dark .tab{color:var(--t3)}
.tab.on{color:var(--t1);font-weight:600}
.fab{position:absolute;right:16px;bottom:88px;width:56px;height:56px;border-radius:28px;background:var(--brand);display:flex;align-items:center;justify-content:center;box-shadow:0 6px 16px rgba(0,100,255,.24)}
.sheetbg{position:absolute;inset:0;background:rgba(0,0,0,.32)}
.sheet{position:absolute;left:0;right:0;bottom:0;background:var(--surf);border-radius:24px 24px 0 0;padding:12px 20px 24px;box-shadow:0 8px 24px rgba(0,0,0,.12);animation:rise .3s cubic-bezier(.05,.7,.1,1) both}
.grab{width:36px;height:4px;border-radius:2px;background:var(--line);margin:0 auto 16px}
@keyframes rise{from{transform:translateY(100%)}}
@keyframes up{from{transform:translateY(12px);opacity:0}}
.up{animation:up .4s cubic-bezier(.05,.7,.1,1) both}
.devbar{position:absolute;top:-1px;left:0;right:0;z-index:5;display:flex;gap:4px;padding:6px 8px;background:repeating-linear-gradient(45deg,#FFF8D6,#FFF8D6 6px,#FFF1B0 6px,#FFF1B0 12px);font-size:11px;align-items:center;color:#5C4A00}
.devbar button{border:1px solid #C9A800;background:#FFF;border-radius:6px;font-size:11px;padding:3px 6px;cursor:pointer;color:#5C4A00}
.devbar button.on{background:#5C4A00;color:#FFF}
"""

def svg(d, size=24, sw=1.8, color='currentColor', fill='none', extra=''):
    return ('<svg width="%d" height="%d" viewBox="0 0 24 24" fill="%s" stroke="%s" stroke-width="%s" '
            'stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"%s>%s</svg>') % (size, size, fill, color, sw, extra, d)

P = {
 'home': '<path d="M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z"/>',
 'ledger': '<rect x="4" y="3" width="16" height="18" rx="3"/><path d="M8 8h8M8 12h8M8 16h5"/>',
 'chart': '<path d="M4 20V11M10 20V5M16 20v-6M2 20h20"/>',
 'family': '<circle cx="9" cy="8" r="3"/><circle cx="17" cy="9" r="2.5"/><path d="M3 20c0-3 3-5 6-5s6 2 6 5M15 15c3 0 6 1.5 6 4"/>',
 'grid': '<rect x="4" y="4" width="6" height="6" rx="2"/><rect x="14" y="4" width="6" height="6" rx="2"/><rect x="4" y="14" width="6" height="6" rx="2"/><rect x="14" y="14" width="6" height="6" rx="2"/>',
 'plus': '<path d="M12 5v14M5 12h14"/>', 'chev': '<path d="M9 5l7 7-7 7"/>', 'back': '<path d="M15 5l-7 7 7 7"/>',
 'close': '<path d="M6 6l12 12M18 6L6 18"/>', 'bell': '<path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9"/><path d="M10 21a2 2 0 0 0 4 0"/>',
 'search': '<circle cx="11" cy="11" r="7"/><path d="M20 20l-4-4"/>', 'cart': '<path d="M3 4h2l2.5 11h11L21 8H7"/><circle cx="9.5" cy="19.5" r="1"/><circle cx="17" cy="19.5" r="1"/>',
 'fork': '<path d="M7 3v8M5 3v4a2 2 0 0 0 4 0V3M7 11v10M16 3c-2 0-3 3-3 6s1 4 3 4v8"/>', 'cup': '<path d="M4 9h13v5a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5zM17 10h2a2 2 0 0 1 0 4h-2M8 3v3M12 3v3"/>',
 'bus': '<rect x="5" y="3" width="14" height="14" rx="3"/><path d="M7 21l2-4M17 21l-2-4M5 11h14"/>', 'med': '<rect x="4" y="4" width="16" height="16" rx="4"/><path d="M12 8v8M8 12h8"/>',
 'heart': '<path d="M12 20s-7-4.4-9-8.8A4.8 4.8 0 0 1 12 7.6a4.8 4.8 0 0 1 9 3.6c-2 4.4-9 8.8-9 8.8z"/>', 'house': '<path d="M4 11l8-6 8 6v9H4z"/><path d="M10 20v-5h4v5"/>',
 'check': '<path d="M5 12l5 5 9-9"/>', 'lock': '<rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/>',
 'card': '<rect x="3" y="5" width="18" height="14" rx="3"/><path d="M3 10h18M7 15h4"/>', 'up': '<path d="M12 19V5M6 11l6-6 6 6"/>',
 'tag': '<path d="M20 12l-8 8-9-9V3h8z"/><circle cx="7.5" cy="7.5" r="1.2"/>', 'bag': '<path d="M5 8h14l-1 12H6zM9 8V6a3 3 0 0 1 6 0v2"/>',
 'wallet': '<path d="M4 7h14a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a1 1 0 0 1-1-1z"/><path d="M4 7l11-3v3M16 13.5h.01"/>', 'won': '<path d="M4 7l3 10 5-10 5 10 3-10M3 11h18"/>',
 'repeat': '<path d="M17 2l3 3-3 3M4 11V9a4 4 0 0 1 4-4h12M7 22l-3-3 3-3M20 13v2a4 4 0 0 1-4 4H4"/>', 'receipt': '<path d="M6 3h12v18l-3-2-3 2-3-2-3 2zM9 8h6M9 12h6"/>',
 'gear': '<circle cx="12" cy="12" r="3"/><path d="M12 2v3M12 19v3M4.2 4.2l2.1 2.1M17.7 17.7l2.1 2.1M2 12h3M19 12h3M4.2 19.8l2.1-2.1M17.7 6.3l2.1-2.1"/>',
 'shield': '<path d="M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z"/>', 'cloud': '<path d="M7 18a4 4 0 0 1-.5-8A6 6 0 0 1 18 9a4.5 4.5 0 0 1 0 9z"/>',
 'wifioff': '<path d="M2 8.8a15 15 0 0 1 4.2-2.5M10 5.1A15 15 0 0 1 22 8.8M5 12.5a10 10 0 0 1 5-2.4M15.5 10.7A10 10 0 0 1 19 12.5M8.5 16a5 5 0 0 1 7 0M12 20h.01M3 3l18 18"/>',
 'bellx': '<path d="M6 8a6 6 0 0 1 9.5-4.9M18 8c0 7 3 9 3 9H9M10 21a2 2 0 0 0 4 0M3 3l18 18"/>', 'sparkle': '<path d="M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8z"/>',
 'info': '<circle cx="12" cy="12" r="9"/><path d="M12 11v6M12 7.5h.01"/>', 'trash': '<path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"/>', 'swap': '<path d="M7 4L3 8l4 4M3 8h14M17 20l4-4-4-4M21 16H7"/>',
}
CAT = {  # name: (bg, fg, icon)
 '장보기': ('#FFF0E6', '#B8500A', 'cart'), '외식': ('#FFE9EE', '#C42D48', 'fork'), '카페·간식': ('#F0EAFF', '#5B34C9', 'cup'),
 '교통': ('#EAF0FF', '#2450C9', 'bus'), '생활': ('#E6F7EF', '#0A7A4B', 'house'), '의료': ('#E6F6FD', '#0B6C96', 'med'),
 '경조사': ('#FFF7DB', '#8A5300', 'heart'), '쇼핑': ('#FCEBFA', '#9C2A8E', 'bag'), '급여': ('#E8F3FF', '#0050CC', 'won'), '기타': ('#F2F4F6', '#4E5968', 'tag'),
}

def av(cat, size=40, isz=20):
    bg, fg, ic = CAT[cat]
    return '<span class="av" style="background:%s;color:%s;width:%dpx;height:%dpx;border-radius:%dpx">%s</span>' % (bg, fg, size, size, size // 2, svg(P[ic], isz, 1.6))

def tabbar(active):
    items = [('홈', 'home', 'Main.dc.html'), ('가계부', 'ledger', 'Ledger.dc.html'), ('분석', 'chart', 'Analysis.dc.html'),
             ('가족', 'family', 'Family.dc.html'), ('전체', 'grid', 'More.dc.html')]
    out = '<nav class="tabbar" aria-label="하단 탭">'
    for name, ic, href in items:
        on = name == active
        out += '<a class="tab%s" href="%s"%s>%s%s</a>' % (' on' if on else '', href, ' aria-current="page"' if on else '',
               svg(P[ic], 24, 1.8, fill='currentColor' if on and ic in ('home',) else 'none'), name)
    return out + '</nav>'

def amt(text, size=32, unit=None):
    unit = unit or round(size * .72)
    return '<span class="num" style="font-size:%dpx;line-height:1.25;font-weight:700;letter-spacing:-.5px">%s<span style="font-size:%dpx;font-weight:600;color:var(--t2);margin-left:2px">원</span></span>' % (size, text, unit)

def page(name, title, body, script='renderVals() { return {}; }', cls=''):
    html = ('<!doctype html>\n<html lang="ko">\n<head>\n<meta charset="utf-8">\n<title>%s</title>\n<script src="./support.js"></script>\n</head>\n<body>\n<x-dc>\n<helmet>\n<style>%s</style>\n</helmet>\n'
            '<div class="scr %s">%s</div>\n</x-dc>\n<script type="text/x-dc" data-dc-script data-props=\'{"$preview":{"width":390,"height":844}}\'>\nclass Component extends DCLogic {\n  %s\n}\n</script>\n</body>\n</html>\n') % (title, CSS, cls, body, script)
    html = html.replace('onclick="', 'onClick="')
    open(OUT + name, 'w').write(html)

exec(open(os.path.join(os.path.dirname(__file__), 'screens.py')).read())

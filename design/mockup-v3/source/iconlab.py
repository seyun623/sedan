# -*- coding: utf-8 -*-
exec(open('/tmp/claude-0/-home-user-sedan/693bc327-4deb-5ef3-93e4-b89ea3a608d5/scratchpad/v3/build.py').read().split("exec(open(")[0])

BLUE = '<linearGradient id="gb%s" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#3D8BFF"/><stop offset="1" stop-color="#0057E6"/></linearGradient>'
def ic(k, size, mono=False, uid=''):
    u = '%s%s%d' % (k, uid, size)
    W = '#FFFFFF'
    def pick(normal, m=W): return m if mono else normal
    bgBlue = 'none' if mono else 'url(#gb%s)' % u
    bgWhite = 'none' if mono else '#FFFFFF'
    blue = pick('url(#gb%s)' % u); mint = pick('#16C6A6'); mint2 = pick('#7FE3D4')
    body = {
     'A': (bgBlue, '<path d="M28 46c8-9 16-9 24 0s16 9 24 0" fill="none" stroke="#FFF" stroke-width="9" stroke-linecap="round"/><path d="M28 62c8 9 16 9 24 0s16-9 24 0" fill="none" stroke="%s" stroke-width="9" stroke-linecap="round"/><circle cx="80" cy="54" r="5" fill="#FFF"/>' % mint2),
     'B': (bgWhite, '<path d="M40 70V46a6 6 0 0 1 6-6h24a6 6 0 0 1 6 6v24a6 6 0 0 1-6 6H56" fill="none" stroke="%s" stroke-width="8" stroke-linecap="round"/><path d="M30 84l18-18M48 66H36M48 66v12" fill="none" stroke="%s" stroke-width="7" stroke-linecap="round" stroke-linejoin="round"/>' % (blue, mint)),
     'C': (bgWhite, '<path d="M30 38l10 34 14-26 14 26 10-34" fill="none" stroke="%s" stroke-width="9" stroke-linecap="round" stroke-linejoin="round"/><path d="M24 54c7-5 13-5 20 0s13 5 20 0 13-5 20 0" fill="none" stroke="%s" stroke-width="6" stroke-linecap="round"/>' % (blue, mint)),
     'D': (bgBlue, '<path d="M30 54l24-20 24 20v22H30z" fill="none" stroke="#FFF" stroke-width="8" stroke-linejoin="round" stroke-linecap="round"/><path d="M40 66c5-5 9-5 14 0s9 5 14 0" fill="none" stroke="%s" stroke-width="6" stroke-linecap="round"/>' % mint2),
     'E': ('none' if mono else '#0B1B3A', '<rect x="28" y="64" width="52" height="12" rx="6" fill="%s"/><rect x="34" y="48" width="40" height="12" rx="6" fill="%s"/><path d="M40 38c5-6 10-6 14 0s9 6 14 0" fill="none" stroke="%s" stroke-width="7" stroke-linecap="round"/>' % (pick('#3D8BFF'), pick('#6FA8FF'), pick('#7FE3D4'))),
     'F': (bgBlue, '<path d="M28 74V44c0-7 9-9 12-2l14 26 14-26c3-7 12-5 12 2v30" fill="none" stroke="#FFF" stroke-width="9" stroke-linecap="round" stroke-linejoin="round"/>'),
     'G': (bgWhite, '<path d="M28 32h52a9 9 0 0 1 9 9v26a9 9 0 0 1-9 9H52L38 88V76h-10a9 9 0 0 1-9-9V41a9 9 0 0 1 9-9z" fill="%s"/><path d="M38 44l6 18 10-13 10 13 6-18M33 52h42" fill="none" stroke="%s" stroke-width="5" stroke-linecap="round" stroke-linejoin="round"/>' % (blue, '#0B1B3A' if mono else '#FFF')),
     'H': (bgBlue, '<circle cx="36" cy="44" r="6.5" fill="#FFF"/><circle cx="54" cy="38" r="6.5" fill="#FFF"/><circle cx="72" cy="44" r="6.5" fill="%s"/><path d="M30 62c12 15 36 15 48 0" fill="none" stroke="#FFF" stroke-width="8" stroke-linecap="round"/>' % mint2),
    }[k]
    bg, inner = body
    if mono:
        inner = inner.replace('#0B1B3A', '#FFF')
    return '<svg width="%d" height="%d" viewBox="0 0 108 108" aria-hidden="true"><defs>%s</defs><rect width="108" height="108" fill="%s"/>%s</svg>' % (size, size, BLUE % u, bg, inner)

C = [('A', '물결 두 줄', '흐름 + 모이는 점. 이름을 그대로 보여 줘요', '파랑 바탕은 SOL·토스 계열과 겹쳐요'),
     ('B', 'ㅁ + 들어오는 화살표', '흰 바탕 반전. 자동 기록을 뜻해요', '작으면 그냥 네모로 보일 수 있어요'),
     ('C', '흐르는 원화', '₩의 가로줄이 물결이 돼요. 돈 + 흐름', '흰 바탕 + 파랑은 토스와 같은 결'),
     ('D', '우리집 물결', '집 안에 흐르는 돈. 가족 가계부 정체성', '집 모양은 부동산 앱과 겹칠 수 있어요'),
     ('E', '네이비 쌓임', '어두운 바탕에 쌓이는 막대와 물결. 금융 앱 사이에서 가장 튀어요', '브랜드 파랑이 덜 보여요'),
     ('F', '이어진 M', '한 줄로 이은 M. 단순하고 작아도 또렷해요', '이니셜 M은 흔해요(머니북 등)'),
     ('G', '알림 말풍선 ₩', '결제 알림을 읽어 기록하는 핵심 기능', '카카오 말풍선 연상'),
     ('H', '웃는 가족', '점 3개 + 미소. 친근하고 가족 느낌', '금융 앱보다 생활 앱처럼 보일 수 있어요')]
REAL = [('토스', 'e242f608fa152c4deaebda2051b98565'), ('뱅크샐러드', 'aa75bc7e0f38318444955c519627988c'), ('슈퍼SOL', 'de7deb34d87eef358e07a56cbde7b8d3'), ('네이버페이', '1c507a56c22c0def107836bb925214d5'),
        ('카카오페이', 'fabf3411aba447f66f0ef67ec320a975'), ('카카오뱅크', '7957450eda82a4583d11f1b6baaa7a29'), ('KB국민', '35387e3e617da002c19b487d6076214f'), ('하나페이', 'd76f7bee6b3d3f8ae178ad798151478f'),
        ('머니북', '8112d397a85a04458e9f1ade69b897d2'), ('카카오톡', '78e2718c2e16aa94f498b035d8c73d52'), ('네이버', '545d7dc035fc0010d5c2f660a7d2d76d')]

def tile(svgs, r='22%', size=56):
    return '<span style="display:inline-block;width:%dpx;height:%dpx;border-radius:%s;overflow:hidden;box-shadow:0 1px 3px rgba(0,0,0,.18);vertical-align:middle">%s</span>' % (size, size, r, svgs)

grid = ''.join('<button class="press" onclick="{{ p%d }}" aria-pressed="{{ ap%d }}" style="border:2px solid {{ bd%d }};background:var(--surf);border-radius:16px;padding:10px 4px 8px;cursor:pointer;display:flex;flex-direction:column;align-items:center;gap:6px">%s<span style="font-size:12px;line-height:16px;font-weight:600;color:var(--t1)">%s %s</span></button>' % (
    i, i, i, tile(ic(k, 64, uid='g'), '22%', 64), k, n) for i, (k, n, _, _) in enumerate(C))

def per(fn):
    return ''.join('<span style="display:{{ c%d }}">%s</span>' % (i, fn(i, k)) for i, (k, _, _, _) in enumerate(C))

detail = per(lambda i, k: '<div style="display:flex;gap:16px;align-items:center">' + tile(ic(k, 96, uid='d'), '22%', 96) +
   '<div style="flex:1"><b style="font-size:17px;font-weight:700">%s %s</b><p class="s" style="margin:4px 0 0;color:var(--t2)">%s</p><p class="s" style="margin:4px 0 0">주의: %s</p></div></div>' % (k, C[i][1], C[i][2], C[i][3])
   + '<div style="display:flex;gap:12px;margin-top:16px;align-items:center">' + tile(ic(k, 48, uid='s1'), '22%', 48) + tile(ic(k, 48, uid='s2'), '50%', 48) + tile(ic(k, 48, uid='s3'), '30%', 48)
   + '<span style="display:inline-flex;width:48px;height:48px;border-radius:24px;background:#D8E2F1;align-items:center;justify-content:center;overflow:hidden">' + ic(k, 48, True, 'm').replace('#FFF', '#2B3F5C').replace('#FFFFFF', '#2B3F5C') + '</span>'
   + '<span style="display:inline-flex;width:28px;height:28px;border-radius:14px;background:#191F28;align-items:center;justify-content:center">' + ic(k, 20, True, 'n') + '</span>'
   + '<span class="cap">모양 3종 · 테마 · 알림</span></div>')

home = ('<div style="border-radius:16px;padding:16px 8px;background:linear-gradient(160deg,#4A6A92,#22344F);display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:14px 0;text-align:center;color:#FFF;font-size:11px;line-height:14px">'
  + ''.join('<div><img src="/_blob/%s" alt="" width="48" height="48" style="display:block;margin:0 auto 4px;border-radius:14px"/>%s</div>' % (b, n) for n, b in REAL[:5])
  + '<div><span style="display:block;width:48px;height:48px;margin:0 auto 4px;border-radius:14px;overflow:hidden">' + per(lambda i, k: ic(k, 48, uid='h')) + '</span><b>머니플로우</b></div>'
  + ''.join('<div><img src="/_blob/%s" alt="" width="48" height="48" style="display:block;margin:0 auto 4px;border-radius:14px"/>%s</div>' % (b, n) for n, b in REAL[5:]) + '</div>')

BODY = ('<div class="body full" style="padding:16px;gap:12px">'
  '<h1 class="h1" style="padding:0 4px">앱 아이콘 후보 8개</h1><p class="cap" style="margin:-8px 4px 0">눌러서 고르면 아래에 실제 앱들 사이 모습이 보여요</p>'
  '<div style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:8px">' + grid + '</div>'
  '<section class="card" style="padding:16px">' + detail + '</section>'
  '<section class="card" style="padding:16px"><h2 class="h2" style="margin-bottom:12px">실제 금융 앱들 사이에서 (Play 스토어 아이콘)</h2>' + home + '</section>'
  '</div>')
JS = '''state = { k: 0 };
  renderVals() { const k = this.state.k, v = {};
    for (let i = 0; i < 8; i++) { v['p' + i] = () => this.setState({ k: i }); v['ap' + i] = String(k === i); v['bd' + i] = k === i ? 'var(--brand)' : 'transparent'; v['c' + i] = k === i ? 'block' : 'none'; }
    return v; }'''
page('IconLab.dc.html', '앱 아이콘 후보 8개', BODY, JS)
import json
c = json.load(open(OUT + 'canvas.json'))
c['boards']['IconLab.dc.html'] = {'x': 7 * 470, 'y': 1004, 'w': 390, 'h': 844, 'title': '앱 아이콘 후보 8개 (실제 앱 비교)', 'is_interactive': True}
if 'IconLab.dc.html' not in c['order']: c['order'].append('IconLab.dc.html')
json.dump(c, open(OUT + 'canvas.json', 'w'), ensure_ascii=False)
print('ok')

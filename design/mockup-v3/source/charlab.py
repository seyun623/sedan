# -*- coding: utf-8 -*-
exec(open('/tmp/claude-0/-home-user-sedan/693bc327-4deb-5ef3-93e4-b89ea3a608d5/scratchpad/v3/build.py').read().split("exec(open(")[0])
NAVY, BLUE, MINT, GOLD, SKIN, INK = '#0B1B3A', '#0064FF', '#16C6A6', '#F2B705', '#FFE6CF', '#0B1B3A'

def eyes(mood, y=84, l=66, r=94):
    if mood == 'wink':
        return '<circle cx="%d" cy="%d" r="5" fill="%s"/><path d="M%d %d q6 -6 12 0" fill="none" stroke="%s" stroke-width="4" stroke-linecap="round"/>' % (l, y, INK, r - 6, y + 1, INK)
    if mood == 'wow':
        return '<circle cx="%d" cy="%d" r="6" fill="%s"/><circle cx="%d" cy="%d" r="6" fill="%s"/><circle cx="%d" cy="%d" r="2" fill="#FFF"/><circle cx="%d" cy="%d" r="2" fill="#FFF"/>' % (l, y, INK, r, y, INK, l + 2, y - 2, r + 2, y - 2)
    if mood == 'sad':
        return '<path d="M%d %d q6 4 12 0M%d %d q6 4 12 0" fill="none" stroke="%s" stroke-width="4" stroke-linecap="round"/>' % (l - 6, y, r - 6, y, INK)
    return '<path d="M%d %d q6 -7 12 0M%d %d q6 -7 12 0" fill="none" stroke="%s" stroke-width="4" stroke-linecap="round"/>' % (l - 6, y + 2, r - 6, y + 2, INK)

def mouth(mood, cx=80, y=100):
    if mood == 'wow': return '<ellipse cx="%d" cy="%d" rx="6" ry="7" fill="%s"/>' % (cx, y + 2, INK)
    if mood == 'sad': return '<path d="M%d %d q8 -6 16 0" fill="none" stroke="%s" stroke-width="4" stroke-linecap="round"/>' % (cx - 8, y + 4, INK)
    return '<path d="M%d %d q10 10 20 0" fill="#FF6B7A" stroke="%s" stroke-width="3.5" stroke-linejoin="round"/><path d="M%d %d l3 5 3 -5" fill="#FFF"/>' % (cx - 10, y, INK, cx + 2, y + 1)

def dokkaebi(mood='happy', bg=NAVY, mono=False):
    if mono:
        return ('<svg viewBox="0 0 160 160" width="100%%" height="100%%" aria-hidden="true"><path d="M50 52c-6-16 2-26 8-30 2 10 6 16 12 18 6-3 14-3 20 0 6-2 10-8 12-18 6 4 14 14 8 30 10 8 16 20 16 32 0 26-20 42-46 42S34 110 34 84c0-12 6-24 16-32z" fill="#FFF"/>'
                '<rect x="112" y="76" width="14" height="44" rx="7" fill="#FFF" transform="rotate(25 119 98)"/></svg>')
    return ('<svg viewBox="0 0 160 160" width="100%%" height="100%%" aria-hidden="true"><rect width="160" height="160" fill="%s"/>' % bg +
      '<ellipse cx="80" cy="150" rx="50" ry="10" fill="#000" opacity=".15"/>'
      # horns
      '<path d="M54 48c-6-14 0-24 6-28 2 10 6 15 10 18z" fill="%s" stroke="%s" stroke-width="3.5" stroke-linejoin="round"/>' % (MINT, INK) +
      '<path d="M106 48c6-14 0-24-6-28-2 10-6 15-10 18z" fill="%s" stroke="%s" stroke-width="3.5" stroke-linejoin="round"/>' % (MINT, INK) +
      # head
      '<circle cx="80" cy="86" r="44" fill="%s" stroke="%s" stroke-width="4"/>' % (SKIN, INK) +
      # hair tuft
      '<path d="M44 74c4-22 22-34 36-34s32 12 36 34c-10-8-22-10-30-6-4-6-10-8-16-6-10-2-20 2-26 12z" fill="%s" stroke="%s" stroke-width="4" stroke-linejoin="round"/>' % (BLUE, INK) +
      '<circle cx="58" cy="98" r="7" fill="#FFB3BC" opacity=".8"/><circle cx="102" cy="98" r="7" fill="#FFB3BC" opacity=".8"/>' + eyes(mood) + mouth(mood) +
      # club
      '<g transform="rotate(28 122 108)"><rect x="114" y="78" width="16" height="54" rx="8" fill="#C98A3A" stroke="%s" stroke-width="3.5"/><circle cx="118" cy="88" r="2.5" fill="%s"/><circle cx="126" cy="98" r="2.5" fill="%s"/><circle cx="118" cy="108" r="2.5" fill="%s"/></g>' % (INK, INK, INK, INK) +
      '<circle cx="138" cy="70" r="9" fill="%s" stroke="%s" stroke-width="3"/><path d="M138 64v12M133 70h10" stroke="%s" stroke-width="2.5" stroke-linecap="round"/>' % (GOLD, INK, INK) +
      '<path d="M120 52l2 6 6 2-6 2-2 6-2-6-6-2 6-2z" fill="%s"/></svg>' % GOLD)

def drop(mood='happy', bg='#E8F3FF', mono=False):
    body = 'M80 24c4 8 10 12 10 12 22 20 40 42 40 66 0 26-22 42-50 42s-50-16-50-42c0-24 18-46 40-66 0 0 6-4 10-12z'
    if mono:
        return '<svg viewBox="0 0 160 160" width="100%%" height="100%%" aria-hidden="true"><path d="%s" fill="#FFF"/></svg>' % body
    return ('<svg viewBox="0 0 160 160" width="100%%" height="100%%" aria-hidden="true"><rect width="160" height="160" fill="%s"/>' % bg +
      '<defs><radialGradient id="dg%s" cx="35%%" cy="30%%" r="80%%"><stop offset="0" stop-color="#7FB2FF"/><stop offset=".6" stop-color="%s"/><stop offset="1" stop-color="#0048B8"/></radialGradient></defs>' % (mood, BLUE) +
      '<ellipse cx="80" cy="150" rx="46" ry="7" fill="#000" opacity=".1"/>'
      '<path d="%s" fill="url(#dg%s)" stroke="%s" stroke-width="4" stroke-linejoin="round"/>' % (body, mood, INK) +
      '<path d="M80 24c-6-8-2-16 6-18-2 6 0 10 4 12" fill="none" stroke="%s" stroke-width="5" stroke-linecap="round"/>' % MINT +
      '<ellipse cx="58" cy="70" rx="10" ry="16" fill="#FFF" opacity=".35" transform="rotate(25 58 70)"/>'
      '<g transform="translate(0 6)">' + eyes(mood, 90).replace(INK, '#FFFFFF') + mouth(mood, 80, 104).replace('stroke="%s"' % INK, 'stroke="#FFFFFF"').replace('fill="%s"' % INK, 'fill="#FFFFFF"') + '</g>'
      '<path d="M30 132c12-8 22-8 34 0s22 8 34 0 22-8 34 0" fill="none" stroke="%s" stroke-width="6" stroke-linecap="round"/>' % MINT +
      '<circle cx="112" cy="120" r="10" fill="%s" stroke="%s" stroke-width="3"/><path d="M107 116l2 8 3-5 3 5 2-8" fill="none" stroke="%s" stroke-width="2" stroke-linejoin="round"/></svg>' % (GOLD, INK, INK))

def house(mood='happy', bg=MINT, mono=False):
    hp = 'M80 22l58 46v66a8 8 0 0 1-8 8H30a8 8 0 0 1-8-8V68z'
    if mono:
        return '<svg viewBox="0 0 160 160" width="100%%" height="100%%" aria-hidden="true"><path d="%s" fill="#FFF"/></svg>' % hp
    return ('<svg viewBox="0 0 160 160" width="100%%" height="100%%" aria-hidden="true"><rect width="160" height="160" fill="%s"/>' % bg +
      '<path d="%s" fill="%s" stroke="%s" stroke-width="4" stroke-linejoin="round"/>' % (hp, BLUE, INK) +
      '<rect x="104" y="40" width="12" height="22" fill="%s" stroke="%s" stroke-width="3.5"/>' % (BLUE, INK) +
      # window with face
      '<rect x="40" y="70" width="80" height="62" rx="20" fill="%s" stroke="%s" stroke-width="4"/>' % ('#FFF6E0', INK) +
      '<path d="M58 74l-4-12 10 6M102 74l4-12-10 6" fill="%s" stroke="%s" stroke-width="3" stroke-linejoin="round"/>' % (MINT, INK) +
      '<circle cx="80" cy="102" r="26" fill="%s" stroke="%s" stroke-width="4"/>' % (SKIN, INK) +
      '<path d="M54 98c2-14 14-22 26-22s24 8 26 22c-8-6-16-6-22-4-2-4-8-6-12-4-6-2-12 2-18 8z" fill="%s" stroke="%s" stroke-width="3.5" stroke-linejoin="round"/>' % (NAVY, INK) +
      eyes(mood, 104, 70, 90) + mouth(mood, 80, 114).replace('q10 10 20 0', 'q8 8 16 0').replace('M70', 'M72') +
      '<circle cx="64" cy="112" r="4" fill="#FFB3BC"/><circle cx="96" cy="112" r="4" fill="#FFB3BC"/></svg>')

CH = [('뚝딱이', '아기 도깨비', '뿔은 머리카락 사이에 살짝, 방망이 한 번이면 금 나와라 뚝딱. 겉은 귀엽고 속은 장난꾸러기예요.', dokkaebi),
      ('흐름이', '돈 물방울 정령', '머리 위 민트 곱슬이 불꽃 같기도, 뿔 같기도 해요. 배에는 원화 동전, 꼬리는 물결.', drop),
      ('집도깨비', '우리집 지킴이', '집 창문에서 빼꼼 내다보는 지킴이. 뿔은 머리카락에 숨어 있어요. 가족 가계부와 딱 맞아요.', house)]
MOODS = [('happy', '기본'), ('wink', '저장 완료'), ('wow', '예산 초과 임박'), ('sad', '알림 꺼짐')]

def card(i):
    n, sub, desc, f = CH[i]
    big = '<span style="display:block;width:150px;height:150px;border-radius:34px;overflow:hidden;margin:0 auto;box-shadow:0 2px 8px rgba(0,0,0,.15)">%s</span>' % f()
    moods = ''.join('<div style="text-align:center"><span style="display:block;width:64px;height:64px;border-radius:32px;overflow:hidden;margin:0 auto 4px">%s</span><span class="cap">%s</span></div>' % (f(m), l) for m, l in MOODS)
    sizes = ('<div style="display:flex;align-items:center;gap:14px;justify-content:center">'
             '<span style="width:48px;height:48px;border-radius:12px;overflow:hidden;display:inline-block">%s</span>'
             '<span style="width:48px;height:48px;border-radius:24px;overflow:hidden;display:inline-block">%s</span>'
             '<span style="width:48px;height:48px;border-radius:24px;background:#2B3F5C;display:inline-flex;align-items:center;justify-content:center"><span style="width:34px;height:34px;display:inline-block">%s</span></span>'
             '<span style="width:24px;height:24px;border-radius:12px;background:#191F28;display:inline-flex;align-items:center;justify-content:center"><span style="width:18px;height:18px;display:inline-block">%s</span></span>'
             '<span class="cap">48px · 원형 · 테마 · 알림</span></div>') % (f(), f(), f(mono=True), f(mono=True))
    lock = ('<div style="display:flex;align-items:center;gap:12px;justify-content:center"><span style="width:44px;height:44px;border-radius:22px;overflow:hidden;display:inline-block">%s</span>'
            '<span style="font-size:26px;font-weight:700;letter-spacing:-.5px;color:var(--t1)">머니플로우</span></div>') % f()
    return ('<div style="display:{{ c%d }};flex-direction:column;gap:16px">' % i +
            '<section class="card" style="text-align:center">' + big + '<h2 style="margin:16px 0 0;font-size:22px;font-weight:700">%s <span class="cap" style="font-size:15px">%s</span></h2><p class="s" style="margin:6px 0 0;color:var(--t2)">%s</p></section>' % (n, sub, desc) +
            '<section class="card"><h3 class="h2" style="margin-bottom:12px">표정 (앱 안에서 쓰는 순간)</h3><div style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:8px">' + moods + '</div></section>'
            '<section class="card"><h3 class="h2" style="margin-bottom:12px">아이콘 크기 · 로고</h3>' + sizes + '<div style="margin-top:16px;padding-top:16px;border-top:1px solid var(--line2)">' + lock + '</div></section></div>')

BODY = ('<div class="body full" style="padding:16px;gap:12px">'
  '<h1 class="h1" style="padding:0 4px">캐릭터 로고 3안</h1>'
  '<div class="segw" style="background:var(--line)">' + ''.join('<button class="seg {{ s%d }}" onclick="{{ p%d }}">%s</button>' % (i, i, c[0]) for i, c in enumerate(CH)) + '</div>'
  + ''.join(card(i) for i in range(3)) + '</div>')
JS = '''state = { k: 0 };
  renderVals() { const k = this.state.k, v = {};
    for (let i = 0; i < 3; i++) { v['s' + i] = k === i ? 'on' : ''; v['p' + i] = () => this.setState({ k: i }); v['c' + i] = k === i ? 'flex' : 'none'; }
    return v; }'''
page('CharLab.dc.html', '캐릭터 로고 3안', BODY, JS)
import json
c = json.load(open(OUT + 'canvas.json'))
c['boards']['CharLab.dc.html'] = {'x': 470, 'y': 2008, 'w': 390, 'h': 844, 'title': '캐릭터 로고 3안 (뚝딱이 · 흐름이 · 집도깨비)', 'is_interactive': True}
if 'CharLab.dc.html' not in c['order']: c['order'].append('CharLab.dc.html')
json.dump(c, open(OUT + 'canvas.json', 'w'), ensure_ascii=False)
print('ok')

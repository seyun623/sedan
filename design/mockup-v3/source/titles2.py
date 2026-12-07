# -*- coding: utf-8 -*-
exec(open('/tmp/claude-0/-home-user-sedan/693bc327-4deb-5ef3-93e4-b89ea3a608d5/scratchpad/v3/screens2.py').read().split("boards = []")[0])
import json
OUT2 = '/tmp/claude-0/-home-user-sedan/693bc327-4deb-5ef3-93e4-b89ea3a608d5/scratchpad/artifact-files/03609987-e998-4dd5-8b51-4a018ed74e84/project/'

def medal(ic, st, size=56):
    g = {'got': ('#FFE6A3', '#F2B705', '#8A5B00'), 'go': ('#D6E6FF', '#3D7BFF', '#0B3FA8'), 'lock': ('#EEF0F3', '#C3C9D1', '#8B95A1')}[st]
    return ('<svg width="%d" height="%d" viewBox="0 0 64 64" aria-hidden="true"><defs><radialGradient id="m%s%s" cx="35%%" cy="30%%" r="75%%"><stop offset="0" stop-color="%s"/><stop offset="1" stop-color="%s"/></radialGradient></defs>'
            '<path d="M20 4h10l2 14H22zM34 4h10l-2 14H32z" fill="%s" opacity=".55"/><circle cx="32" cy="38" r="22" fill="url(#m%s%s)"/><circle cx="32" cy="38" r="16" fill="none" stroke="#FFF" stroke-opacity=".6" stroke-width="2"/>'
            '<g transform="translate(20 26)" stroke="%s" fill="none" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">%s</g>%s</svg>') % (
        size, size, ic, st, g[0], g[1], g[1], ic, st, g[2], P[ic].replace('<path', '<path transform="scale(1)"'),
        '<circle cx="50" cy="52" r="9" fill="#4E5968"/><rect x="46.5" y="51" width="7" height="5.5" rx="1" fill="#FFF"/><path d="M48 51v-2a2 2 0 0 1 4 0v2" stroke="#FFF" stroke-width="1.4" fill="none"/>' if st == 'lock' else '')

T = [  # name, how, cur, goal, unit, state, reward-kind, reward, icon
 ('알뜰 장보기왕', '장보기를 3개월 평균보다 10% 적게', 1, 1, '달', 'got', '꾸미기', '홈 위젯 "장보기 절약" 스타일', 'cart'),
 ('정리왕', '분류 안 된 내역 0건으로 한 달 마치기', 1, 1, '달', 'got', '편의', '월간 리포트 PDF 내보내기', 'tag'),
 ('예산 지킴이', '예산 3달 연속 지키기', 2, 3, '달', 'go', '꾸미기', '홈 테마 색 4종', 'shield'),
 ('기록 장인', '30일 매일 가계부 확인', 12, 30, '일', 'go', '꾸미기', '앱 아이콘 2종', 'check'),
 ('카드 고수', '카드 실적 3달 연속 채우기', 1, 3, '달', 'go', '편의', '카드 혜택 알림 하루 먼저', 'card'),
 ('정산 깔끔이', '받을 돈 7일 안에 다 받기', 1, 5, '번', 'go', '편의', '받을 돈 안내 문구 템플릿', 'up'),
 ('무지출 챌린저', '한 달에 무지출 데이 8일', 0, 8, '일', 'lock', '꾸미기', '달력 무지출 스탬프', 'sparkle'),
 ('알뜰 1년', '12달 중 10달 예산 지키기', 0, 10, '달', 'lock', '특별', '연간 결산 특별판 + 모든 테마', 'heart'),
]
NAMES = [t[0] for t in T]
BODY = (head('칭호 도감', 'More.dc.html') +
  # hero
  '<section class="card" style="display:flex;gap:16px;align-items:center;padding:20px">' + medal('cart', 'got', 72) +
  '<div style="flex:1"><div class="cap">대표 칭호</div><div style="font-size:22px;line-height:30px;font-weight:700">알뜰 장보기왕</div>'
  '<div style="display:flex;gap:20px;margin-top:8px" class="num"><div><div style="font-size:24px;line-height:28px;font-weight:700">2<span style="font-size:15px;color:var(--t3);font-weight:600"> / 8</span></div><div class="cap">획득</div></div>'
  '<div><div style="font-size:24px;line-height:28px;font-weight:700">4</div><div class="cap">진행 중</div></div>'
  '<div><div style="font-size:24px;line-height:28px;font-weight:700">2</div><div class="cap">사용 중 보상</div></div></div></div></section>'
  # next goal
  '<section class="card" style="background:var(--tint);padding:18px 20px"><div style="display:flex;justify-content:space-between;align-items:baseline"><b style="color:var(--brandT);font-size:16px">곧 받을 칭호 · 예산 지킴이</b><span class="num" style="font-size:16px;font-weight:700;color:var(--brandT)">2/3달</span></div>'
  '<div style="height:10px;border-radius:5px;background:#FFFFFF;margin-top:10px"><div style="height:10px;border-radius:5px;width:66%;background:var(--brand)"></div></div>'
  '<p style="margin:10px 0 0;font-size:15px;line-height:22px;color:var(--t1)">이번 달 예산만 지키면 받아요. 남은 예산 <b class="num">715,700원</b> · 하루 <b class="num">71,000원</b></p>'
  '<p class="s" style="margin:4px 0 0;color:var(--t2)">받으면 → 홈 테마 색 4종을 쓸 수 있어요</p></section>'
  # filter
  '<div class="segw" style="background:var(--line)"><button class="seg {{ f0 }}" onClick="{{ g0 }}">전체 8</button><button class="seg {{ f1 }}" onClick="{{ g1 }}">획득 2</button><button class="seg {{ f2 }}" onClick="{{ g2 }}">진행 4</button><button class="seg {{ f3 }}" onClick="{{ g3 }}">잠김 2</button></div>'
  # grid
  '<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px">'
  + ''.join(('<button class="press card" onClick="{{ o%d }}" style="display:{{ d%d }};flex-direction:column;align-items:flex-start;gap:8px;border:0;text-align:left;cursor:pointer;padding:16px;font-family:inherit;color:var(--t1)">' % (i, i)) +
            medal(ic, st, 48) +
            '<b style="font-size:16px;line-height:22px">%s</b>' % n +
            ('<span class="num" style="font-size:14px;font-weight:600;color:%s">%s</span>' % (
                {'got': 'var(--ok)', 'go': 'var(--brandT)', 'lock': 'var(--t3)'}[st],
                {'got': '✓ 획득', 'go': '%d / %d%s' % (c, g, u), 'lock': '조건 보기'}[st])) +
            ('<span style="display:block;width:100%%;height:6px;border-radius:3px;background:var(--line)"><span style="display:block;height:6px;border-radius:3px;width:%d%%;background:var(--brand)"></span></span>' % (c * 100 // g) if st == 'go' else '') +
            '<span class="s" style="font-size:13px;line-height:18px">보상 · %s</span></button>' % rw
            for i, (n, how, c, g, u, st, rk, rw, ic) in enumerate(T)) + '</div>'
  '<p class="s" style="margin:4px 4px 0">보상은 앱 안에서 쓰는 꾸미기·편의 기능이에요. 돈이나 포인트는 아니에요.</p>')
# detail sheet
SHEET = ('<div class="sheetbg" style="display:{{ shD }}" onClick="{{ close }}"></div><div class="sheet" style="display:{{ shD }}"><div class="grab"></div>'
  + ''.join(('<div style="display:{{ k%d }}"><div style="display:flex;gap:16px;align-items:center">' % i) + medal(ic, st, 64) +
            '<div><div class="cap">%s</div><div style="font-size:22px;line-height:30px;font-weight:700">%s</div></div></div>' % ({'got': '획득한 칭호', 'go': '진행 중', 'lock': '아직 잠겨 있어요'}[st], n) +
            '<div style="margin-top:16px;padding:16px;border-radius:16px;background:var(--sunk)"><div class="cap">받는 방법</div><div style="font-size:16px;font-weight:600;margin-top:2px">%s</div>' % how +
            '<div style="display:flex;justify-content:space-between;margin-top:12px" class="num"><span class="cap">진행</span><b>%d / %d%s</b></div><div class="bar" style="height:8px;margin-top:6px"><i style="height:8px;width:%d%%"></i></div></div>' % (c, g, u, c * 100 // g) +
            '<div style="margin-top:12px;padding:16px;border-radius:16px;border:1px solid var(--line)"><div class="cap">보상 · %s</div><div style="font-size:16px;font-weight:600;margin-top:2px">%s</div></div>' % (rk, rw) +
            ('<button class="btn press" style="margin-top:16px">대표 칭호로 쓰기</button>' if st == 'got' else '<button class="btn press" style="margin-top:16px;background:var(--tint);color:var(--brandT)" onClick="{{ close }}">확인</button>') + '</div>'
            for i, (n, how, c, g, u, st, rk, rw, ic) in enumerate(T)) + '</div>')
STATES = json.dumps([t[5] for t in T])
JS = '''state = { f: 0, open: -1 };
  renderVals() { const s = this.state, S = %s, F = [null, 'got', 'go', 'lock'], v = {};
    for (let i = 0; i < 4; i++) { v['f' + i] = s.f === i ? 'on' : ''; v['g' + i] = () => this.setState({ f: i }); }
    for (let i = 0; i < S.length; i++) { v['d' + i] = (!F[s.f] || F[s.f] === S[i]) ? 'flex' : 'none'; v['o' + i] = () => this.setState({ open: i }); v['k' + i] = s.open === i ? 'block' : 'none'; }
    v.shD = s.open >= 0 ? 'block' : 'none'; v.close = () => this.setState({ open: -1 });
    return v; }''' % STATES
page('Titles.dc.html', '칭호 도감', '<div class="body full" style="padding:0 16px 32px">' + BODY + '</div>' + SHEET, JS)
s = open(OUT + 'Titles.dc.html').read()
for a, b in [(':root{--brand:#0064FF;--brandT:#0050CC;--tint:#E8F3FF;--t1:#191F28;--t2:#4E5968;--t3:#5B6572;', ':root{--brand:#0064FF;--brandT:#0050CC;--tint:#E8F3FF;--t1:#191F28;--t2:#333D4B;--t3:#4E5968;'),
             ('font-size:15px;line-height:22px;letter-spacing:-.2px}', 'font-size:16px;line-height:24px;letter-spacing:0;word-break:keep-all;-webkit-font-smoothing:antialiased}'),
             ('.h2{margin:0;font-size:17px;line-height:24px;font-weight:600}', '.h2{margin:0;font-size:18px;line-height:26px;font-weight:700}'),
             ('.cap{font-size:13px;line-height:18px;color:var(--t3)}', '.cap{font-size:14px;line-height:20px;color:var(--t3)}'),
             ('.s{display:block;font-size:13px;line-height:18px;color:var(--t3)}', '.s{display:block;font-size:14px;line-height:20px;color:var(--t3)}'),
             ('.seg{flex:1;border:0;border-radius:8px;background:transparent;font-size:14px;font-weight:600;color:var(--t3)', '.seg{flex:1;border:0;border-radius:8px;background:transparent;font-size:14px;font-weight:600;color:var(--t2)')]:
    s = s.replace(a, b)
open(OUT2 + 'Titles.dc.html', 'w').write(s)
print('ok')

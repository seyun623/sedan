# -*- coding: utf-8 -*-
# Screens for mockup v3. Uses helpers from build.py (svg, P, CAT, av, tabbar, amt, page).
CHEV = svg(P['chev'], 16, 2.0, 'var(--chev)')

def txrow(cat, title, sub, money, href=None, extra=''):
    tag = 'a href="%s"' % href if href else 'div'
    end = 'a' if href else 'div'
    return '<%s class="row press"%s>%s<span class="tx"><span class="t">%s</span><span class="s">%s</span></span><b class="num" style="font-weight:600">%s</b></%s>' % (tag, extra, av(cat), title, sub, money, end)

# ---------------- Main ----------------
def main_body():
    return ('<div class="body">'
      '<div class="top"><span style="font-size:19px;font-weight:700;color:var(--brand)">머니플로우</span>'
      '<button class="ib" aria-label="알림 3건">' + svg(P['bell'], 24, 1.8, 'var(--t2)') + '<span style="position:absolute;top:12px;right:13px;width:8px;height:8px;border-radius:4px;background:var(--neg);border:2px solid var(--sunk)"></span></button></div>'

      '<section class="card" style="padding:24px 20px 20px">'
      '<div class="cap" style="font-size:15px;color:var(--t2)">11월에 쓴 돈</div>'
      '<div style="margin-top:4px">' + amt('{{ spent }}', 32, 24) + '</div>'
      '<div style="margin-top:4px">지난달 이맘때보다 <b style="color:var(--brandT);font-weight:600">18만원 덜</b> 쓰고 있어요</div>'
      '<div class="bar" style="margin-top:20px"><i style="width:64%"></i></div>'
      '<div class="cap num" style="display:flex;justify-content:space-between;margin-top:8px"><span>예산 200만원의 64%</span><span>남은 71만 6천원 · 하루 7만 1천원</span></div>'
      '<a href="ScoreSheet.dc.html" class="press" aria-label="살림 점수 81점, 지난달보다 3점 올랐어요. 눌러서 근거 보기" style="display:flex;align-items:center;gap:16px;margin-top:20px;padding-top:20px;border-top:1px solid var(--line2)">'
      '<svg width="120" height="72" viewBox="0 0 120 72" aria-hidden="true"><path d="M12 64a48 48 0 0 1 96 0" fill="none" stroke="var(--line)" stroke-width="10" stroke-linecap="round"/>'
      '<path d="M12 64a48 48 0 0 1 96 0" fill="none" stroke="var(--brand)" stroke-width="10" stroke-linecap="round" stroke-dasharray="{{ dash }} 400" style="transition:stroke-dasharray 1s cubic-bezier(.05,.7,.1,1)"/>'
      '<text x="60" y="52" text-anchor="middle" font-size="28" font-weight="700" fill="var(--t1)" font-family="Pretendard,sans-serif">{{ score }}</text>'
      '<text x="60" y="68" text-anchor="middle" font-size="12" font-weight="500" fill="var(--t3)" font-family="Pretendard,sans-serif">점</text></svg>'
      '<span style="flex:1"><span class="cap">이번 달 살림 점수 <b style="color:var(--brandT)">+3</b></span><span style="display:block;font-weight:600">예산 안에서 잘 쓰고 있어요</span><span class="s">카페 2만원 줄이면 +4점</span></span>' + CHEV + '</a>'
      '</section>'

      '<section class="card" style="padding:8px 20px">'
      '<h2 class="h2" style="margin:12px 0 4px">오늘 챙길 것</h2>'
      '<a class="row press" href="Family.dc.html"><span class="av" style="background:var(--tint);color:var(--brand)">' + svg(P['up'], 20, 1.6) + '</span><span class="tx"><span class="t">받을 돈 2건</span><span class="s num">회사 점심 · 동호회 회식 · 51,000원</span></span>' + CHEV + '</a>'
      '<a class="row press" href="Sheet.dc.html"><span class="av" style="background:var(--sunk);color:var(--t2)">' + svg(P['tag'], 20, 1.6) + '</span><span class="tx"><span class="t">분류 안 된 내역 4건</span><span class="s">10초면 끝나요</span></span>' + CHEV + '</a>'
      '<a class="row press" href="Family.dc.html"><span class="av" style="background:#FFF7DB;color:#8A5300">' + svg(P['heart'], 20, 1.6) + '</span><span class="tx"><span class="t">토요일 민수님 결혼식</span><span class="s num">2023년에 100,000원 받았어요</span></span>' + CHEV + '</a>'
      '</section>'

      '<div style="display:flex;justify-content:space-between;align-items:baseline;padding:12px 4px 0"><h2 class="h2">이번 주 이야기</h2><span class="cap">3개</span></div>'
      '<div style="display:flex;gap:8px;overflow-x:auto;margin:0 -16px;padding:0 16px">'
      + ''.join('<a href="%s" class="card press" style="flex:0 0 148px;padding:16px">%s<span class="s" style="margin-top:12px">%s</span><b style="display:block;font-size:17px;line-height:24px;font-weight:600">%s</b></a>' % (h, ic, a, b) for h, ic, a, b in [
          ('Recap.dc.html', '<span class="av" style="background:var(--tint);color:var(--brand)">' + svg(P['won'], 20, 1.6) + '</span>', '이번 주 아낀 돈', '42,000원'),
          ('Analysis.dc.html', '<span class="av" style="background:var(--tint);color:var(--brand)">' + svg(P['card'], 20, 1.6) + '</span>', '신한카드', '3만원 더 쓰면<br>다음 달 할인'),
          ('Analysis.dc.html', av('카페·간식'), '카페', '지난주보다<br>2번 덜 갔어요')]) +
      '</div>'

      '<section class="card" style="padding:12px 20px 8px">'
      '<div style="display:flex;justify-content:space-between;align-items:center;min-height:48px"><h2 class="h2">최근 내역</h2><a href="Ledger.dc.html" style="color:var(--brandT);font-size:14px;font-weight:500;min-height:48px;display:flex;align-items:center">전체 보기</a></div>'
      + txrow('장보기', '이마트 · 우유 외 2건', '오늘 18:32 · 우리집 생활비', '−9,460원', extra=' style="background:linear-gradient(90deg,var(--tint),transparent);margin:0 -20px;padding:0 20px"')
      + txrow('카페·간식', '스타벅스', '오늘 09:10 · 자동 기록', '−5,600원') +
      '</section></div>'
      '<a href="Add.dc.html" class="fab press" aria-label="내역 추가">' + svg(P['plus'], 24, 2.2, 'var(--onBrand)') + '</a>' + tabbar('홈'))

MAIN_JS = '''state = { s: 0 };
  componentDidMount() { setTimeout(() => this.setState({ s: 1 }), 200); }
  renderVals() { const on = this.state.s; return { score: on ? 81 : 0, dash: on ? 122 : 0, spent: on ? '1,284,300' : '0' }; }'''
page('Main.dc.html', '홈', main_body(), MAIN_JS)
page('MainDark.dc.html', '홈 다크', main_body(), MAIN_JS, 'dark')

# ---------------- Score sheet ----------------
items = [('예산 속도', 36, 40, '날짜 64% 지났는데 예산 64% 썼어요'), ('기록 완결', 16, 20, '분류 안 된 내역 4건'),
         ('외식·카페', 12, 20, '카페가 3개월 평균보다 2만원 많아요'), ('꾸준함', 9, 10, '30일 중 27일 확인했어요'), ('받을 돈 정리', 8, 10, '7일 넘은 받을 돈 1건')]
rows = ''.join('<div style="margin-top:16px"><div style="display:flex;justify-content:space-between"><span style="font-weight:500">%s</span><span class="num" style="font-weight:600">%d<span style="color:var(--t3);font-weight:500">/%d</span></span></div>'
               '<div class="bar" style="height:8px;margin-top:6px;background:var(--tint)"><i style="height:8px;width:%d%%"></i></div><div class="s" style="margin-top:4px">%s</div></div>' % (n, v, m, v * 100 // m, why) for n, v, m, why in items)
page('ScoreSheet.dc.html', '살림 점수 근거',
     '<div style="padding:72px 20px;opacity:.6"><div class="cap">11월에 쓴 돈</div>' + amt('1,284,300') + '</div><div class="sheetbg"></div>'
     '<div class="sheet"><div class="grab"></div><div style="display:flex;align-items:baseline;justify-content:space-between"><h2 class="h1">살림 점수 81점</h2><span class="cap">매일 아침 6시 갱신</span></div>'
     '<p class="s" style="margin:4px 0 0">지난달의 나와만 비교해요. 고정비와 경조사는 빼고 계산해요.</p>' + rows +
     '<a href="Ledger.dc.html" class="btn press" style="margin-top:24px">+9점 얻는 법 보기</a></div>', cls='white')

# ---------------- Ledger ----------------
amts = {1: 12, 2: 48, 3: 6, 5: 31, 6: 9, 8: 72, 9: 15, 10: 4, 12: 26, 14: 88, 15: 19, 17: 7, 18: 41, 20: 12, 21: 63, 22: 28, 24: 9, 25: -3450, 26: 17, 27: 5, 28: 22, 29: 58, 30: 15}
def heat(v):
    if v is None: return 'var(--surf)', 'var(--t1)'
    if v < 0: return 'var(--surf)', 'var(--t1)'
    if v < 15: return '#F2F7FF', 'var(--t1)'
    if v < 40: return '#DCEAFF', 'var(--t1)'
    return '#A9CBFF', 'var(--t1)'
cells = '<span></span>' * 6
for d in range(1, 31):
    v = amts.get(d); bg, fg = heat(v)
    lab = '' if v is None else ('+345만' if v < 0 else ('−%d만' % round(v / 10) if v >= 10 else '−%d천' % v))
    mark = '<i style="display:block;font-style:normal;font-size:11px;line-height:14px;color:var(--ok)">✓</i>' if v is None else '<i style="display:block;font-style:normal;font-size:11px;line-height:14px;color:%s">%s</i>' % ('var(--brandT)' if v < 0 else 'var(--t2)', lab)
    cells += '<button class="{{ k%d }}" onclick="{{ p%d }}" aria-label="11월 %d일 %s" style="border:0;background:%s;color:%s;border-radius:12px;min-height:52px;padding-top:6px;font-size:13px;font-weight:500;cursor:pointer">%d%s</button>' % (
        d, d, d, '무지출' if v is None else ('수입 3,450,000원' if v < 0 else '지출 %s원' % format(v * 1000, ',')), bg, fg, d, mark)
LEDGER = ('<div class="body" style="padding:0;gap:0;background:var(--bg)">'
  '<div class="top" style="padding:4px 12px 0 20px"><h1 class="h1">가계부</h1><button class="ib" aria-label="검색">' + svg(P['search']) + '</button></div>'
  '<div style="display:flex;align-items:center;justify-content:space-between;padding:0 8px"><button class="ib" aria-label="10월">' + svg(P['back'], 20, 2, 'var(--t3)') + '</button><b style="font-size:17px;font-weight:600">2026년 11월</b><button class="ib" aria-label="12월">' + svg(P['chev'], 20, 2, 'var(--t3)') + '</button></div>'
  '<div style="margin:0 16px;padding:16px 20px;border-radius:16px;background:var(--sunk);display:flex">'
  '<div style="flex:1"><div class="cap">지출</div><div class="num" style="font-size:20px;line-height:28px;font-weight:700">−1,284,300원</div></div>'
  '<div style="flex:1"><div class="cap">수입</div><div class="num" style="font-size:20px;line-height:28px;font-weight:700;color:var(--brandT)">+3,450,000원</div></div></div>'
  '<div class="segw" style="margin:16px 16px 0"><button class="seg {{ vl }}" onclick="{{ toList }}">목록</button><button class="seg {{ vc }}" onclick="{{ toCal }}">달력</button></div>'

  '<div style="padding:8px 20px 96px;display:{{ listShow }}" class="up">'
  '<h3 class="cap" style="display:flex;justify-content:space-between;margin:16px 0 4px;font-weight:500"><span>30일 오늘</span><span class="num">−15,060원</span></h3>'
  + txrow('장보기', '이마트 · 우유 외 2건', '신한카드 · 우리집 생활비', '−9,460원')
  + '<div style="position:relative;margin:0 -20px;overflow:hidden;display:{{ rowShow }}">'
    '<div style="position:absolute;inset:0;display:flex;justify-content:flex-end"><button onclick="{{ del }}" style="width:88px;border:0;background:var(--neg);color:#FFF;font-size:13px;font-weight:600;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:2px;cursor:pointer">' + svg(P['trash'], 20, 1.8, '#FFF') + '삭제</button></div>'
    '<div class="row" style="background:var(--bg);padding:0 20px;transform:translateX({{ swipeX }});transition:transform .25s cubic-bezier(.05,.7,.1,1)" onclick="{{ swipe }}">' + av('카페·간식') + '<span class="tx"><span class="t">스타벅스</span><span class="s">신한카드 · 자동 기록 · 눌러서 밀기 시연</span></span><b class="num" style="font-weight:600">−5,600원</b></div></div>'
  '<h3 class="cap" style="display:flex;justify-content:space-between;margin:20px 0 4px;font-weight:500"><span>29일 토요일</span><span class="num">−19,300원</span></h3>'
  + txrow('외식', '한우마을 성수', '우리카드 · 더치페이 4명 · 받을 돈 39,000원', '−13,000원')
  + '<a class="row press" href="Sheet.dc.html">' + av('기타') + '<span class="tx"><span class="t">GS25 성수역점</span><span class="s" style="color:var(--brandT)">카테고리를 골라 주세요</span></span><b class="num" style="font-weight:600">−6,300원</b></a>'
  '<h3 class="cap" style="display:flex;justify-content:space-between;margin:20px 0 4px;font-weight:500"><span>25일 화요일</span><span class="num" style="color:var(--brandT)">+3,450,000원</span></h3>'
  + txrow('급여', '11월 급여', '급여통장', '<span style="color:var(--brandT)">+3,450,000원</span>') + '</div>'

  '<div style="padding:16px 12px 96px;display:{{ calShow }}" class="up">'
  '<div style="display:flex;justify-content:space-between;align-items:center;padding:0 8px 12px"><span class="cap">진할수록 많이 쓴 날</span><span style="font-size:13px;font-weight:600;color:var(--ok)">✓ 무지출 7일</span></div>'
  '<div class="num" style="display:grid;grid-template-columns:repeat(7,minmax(0,1fr));gap:4px;text-align:center">'
  + ''.join('<span class="cap" style="min-height:20px%s">%s</span>' % (';color:var(--neg)' if w == '일' else '', w) for w in '일월화수목금토') + cells + '</div>'
  '<div style="margin:16px 8px 0;padding:16px;border-radius:16px;background:var(--sunk)"><div style="display:flex;justify-content:space-between"><b style="font-weight:600">11월 {{ selDay }}일</b><span class="num cap">{{ selAmt }}</span></div><div class="s" style="margin-top:4px">{{ selText }}</div></div></div>'
  '</div>'
  '<div style="position:absolute;left:16px;right:16px;bottom:88px;background:#191F28;color:#FFF;border-radius:12px;min-height:48px;display:{{ snack }};align-items:center;padding:0 8px 0 16px;box-shadow:0 8px 24px rgba(0,0,0,.12)" class="up" role="status"><span style="flex:1;font-size:14px">스타벅스 내역을 지웠어요</span><button onclick="{{ undo }}" style="border:0;background:transparent;color:#8DBBFF;font-size:14px;font-weight:600;min-height:48px;padding:0 12px;cursor:pointer">되돌리기</button></div>'
  '<a href="Add.dc.html" class="fab press" aria-label="내역 추가" style="display:{{ fab }}">' + svg(P['plus'], 24, 2.2, 'var(--onBrand)') + '</a>' + tabbar('가계부'))
LEDGER_JS = '''state = { view: 'list', sel: 29, sw: false, del: false };
  renderVals() {
    const s = this.state;
    const amt = %s;
    const text = { 29: '한우마을 13,000원 (받을 돈 39,000원) · GS25 6,300원', 30: '이마트 9,460원 · 스타벅스 5,600원', 25: '11월 급여 3,450,000원' };
    const a = amt[s.sel];
    const v = { vl: s.view === 'list' ? 'on' : '', vc: s.view === 'cal' ? 'on' : '',
      toList: () => this.setState({ view: 'list' }), toCal: () => this.setState({ view: 'cal' }),
      listShow: s.view === 'list' ? 'block' : 'none', calShow: s.view === 'cal' ? 'block' : 'none',
      selDay: s.sel, selAmt: a === undefined ? '무지출' : (a < 0 ? '+3,450,000원' : '−' + (a * 1000).toLocaleString('ko-KR') + '원'),
      selText: text[s.sel] || (a === undefined ? '돈을 안 쓴 날이에요. 무지출 데이!' : '내역 ' + (1 + s.sel %% 3) + '건'),
      swipeX: s.sw ? '-88px' : '0', swipe: () => this.setState({ sw: !s.sw }),
      rowShow: s.del ? 'none' : 'block', snack: s.del ? 'flex' : 'none', fab: s.del ? 'none' : 'flex',
      del: () => this.setState({ del: true, sw: false }), undo: () => this.setState({ del: false }) };
    for (let d = 1; d <= 30; d++) { v['k' + d] = ''; v['p' + d] = () => this.setState({ sel: d }); }
    v['k' + s.sel] = 'sel';
    return v;
  }''' % json.dumps(amts)
page('Ledger.dc.html', '가계부', LEDGER.replace('<div class="scr', '') , LEDGER_JS, 'white')
# selected day outline via css
open(OUT + 'Ledger.dc.html', 'a').close()
s = open(OUT + 'Ledger.dc.html').read().replace('</style>', 'button.sel{outline:2px solid var(--brand);outline-offset:-2px;font-weight:700}</style>', 1)
open(OUT + 'Ledger.dc.html', 'w').write(s)

# ---------------- Analysis ----------------
# cumulative line chart: x 0..30 -> 24..334, y money 0..2,000,000 -> 170..20
def X(d): return 24 + (d - 1) * 310 / 29
def Y(v): return 170 - v / 2000000 * 150
cum, t = [], 0
for d in range(1, 31):
    v = amts.get(d, 0); t += max(v, 0) * 1000 * 1.0
    cum.append(t)
scale = 1284300 / cum[-1]
cum = [c * scale for c in cum]
last = [c * 1.14 for c in cum]
pts = lambda arr, n: ' '.join('%.1f,%.1f' % (X(i + 1), Y(arr[i])) for i in range(n))
CHART = ('<svg width="358" height="196" viewBox="0 0 358 196" role="img" aria-label="11월 누적 지출 128만원, 지난달 같은 날 146만원보다 적어요. 이대로면 월말 192만원 예상.">'
  + ''.join('<line x1="24" x2="334" y1="%.1f" y2="%.1f" stroke="var(--line2)"/><text x="340" y="%.1f" font-size="11" fill="var(--t3)">%s</text>' % (Y(v), Y(v), Y(v) + 4, l) for v, l in [(0, '0'), (1000000, '100만'), (2000000, '200만')])
  + '<line x1="24" y1="%.1f" x2="334" y2="%.1f" stroke="var(--brand)" stroke-opacity=".4" stroke-dasharray="4 4"/>' % (Y(0), Y(2000000))
  + '<polyline points="%s" fill="none" stroke="#B0B8C1" stroke-width="1.5"/>' % pts(last, 30)
  + '<polyline points="%s" fill="none" stroke="var(--brand)" stroke-width="2.5" stroke-linejoin="round"/>' % pts(cum, 30)
  + '<line x1="%.1f" y1="%.1f" x2="%.1f" y2="%.1f" stroke="var(--brand)" stroke-opacity=".35" stroke-width="2" stroke-dasharray="3 4"/>' % (X(30), Y(cum[-1]), 334, Y(1920000))
  + '<circle cx="%.1f" cy="%.1f" r="5" fill="var(--brand)" stroke="var(--surf)" stroke-width="2"/>' % (X(30), Y(cum[-1]))
  + ''.join('<text x="%.1f" y="190" font-size="11" fill="var(--t3)" text-anchor="middle">%d일</text>' % (X(d), d) for d in (1, 10, 20, 30)) + '</svg>')
cats = [('장보기', 412000, 380000), ('외식', 286000, 301000), ('생활', 198000, 190000), ('카페·간식', 92000, 72000), ('교통', 88000, 95000)]
mx = cats[0][1]
CATROWS = ''.join(
    '<div class="row" style="min-height:52px">%s<span class="tx"><span style="display:flex;justify-content:space-between"><span class="t">%s</span><b class="num" style="font-weight:600">%s원</b></span>'
    '<span style="display:block;position:relative;height:8px;border-radius:4px;background:var(--sunk);margin-top:6px"><i style="position:absolute;left:0;top:0;height:8px;border-radius:4px;background:var(--brand);width:%d%%"></i><i style="position:absolute;top:-3px;height:14px;width:2px;background:var(--t1);opacity:.4;left:%d%%"></i></span>'
    '<span class="s num" style="margin-top:2px">지난달보다 %s</span></span></div>' % (av(n), n, format(v, ','), v * 100 // mx, min(l * 100 // mx, 99),
     ('<b style="color:var(--neg);font-weight:600">+%s원</b>' % format(v - l, ',')) if v > l else ('<b style="color:var(--brandT);font-weight:600">−%s원</b>' % format(l - v, ','))) for n, v, l in cats)
bars6 = [(6, 1.71), (7, 1.88), (8, 2.05), (9, 1.79), (10, 1.87), (11, 1.28)]
B6 = ('<svg width="318" height="150" viewBox="0 0 318 150" role="img" aria-label="6개월 지출: 6월 171만, 7월 188만, 8월 205만, 9월 179만, 10월 187만, 11월 진행 중 128만">'
      '<line x1="0" x2="318" y1="%.1f" y2="%.1f" stroke="var(--brand)" stroke-opacity=".5" stroke-dasharray="4 4"/><text x="318" y="%.1f" font-size="11" fill="var(--t3)" text-anchor="end">예산 200만</text>' % (120 - 2 * 50, 120 - 2 * 50, 120 - 2 * 50 - 4)
      + ''.join('<rect x="%d" y="%.1f" width="28" height="%.1f" rx="6" fill="%s"/><text x="%d" y="140" font-size="11" fill="var(--t3)" text-anchor="middle">%d월</text><text x="%d" y="%.1f" font-size="11" fill="var(--t2)" text-anchor="middle" font-weight="600">%d만</text>' % (
          12 + i * 54, 120 - v * 50, v * 50, 'var(--brand)' if m == 11 else 'var(--line)', 26 + i * 54, m, 26 + i * 54, 120 - v * 50 - 6, round(v * 100)) for i, (m, v) in enumerate(bars6)) + '</svg>')
ANALYSIS = ('<div class="body">'
  '<div class="top" style="padding-left:4px"><h1 class="h1">분석</h1><div class="segw" style="width:148px;background:var(--line)"><button class="seg on">월간</button><button class="seg">연간</button></div></div>'
  '<div style="display:flex;gap:8px;overflow-x:auto"><button class="chip on">우리집 생활비</button><button class="chip">개인</button><button class="chip">전체</button></div>'
  '<section class="card"><div class="cap">11월 1일~30일</div><div style="margin-top:2px">' + amt('1,284,300', 24, 18) + '</div>'
  '<div style="margin-top:2px">지난달 같은 날보다 <b style="color:var(--brandT);font-weight:600">18만원 덜</b> 썼어요</div>'
  '<div style="margin:16px -8px 0">' + CHART + '</div>'
  '<div class="cap" style="display:flex;gap:16px;flex-wrap:wrap;margin-top:8px"><span><i style="display:inline-block;width:12px;height:3px;background:var(--brand);vertical-align:middle;margin-right:4px"></i>이번 달</span><span><i style="display:inline-block;width:12px;height:2px;background:#B0B8C1;vertical-align:middle;margin-right:4px"></i>지난달</span><span><i style="display:inline-block;width:12px;border-top:2px dashed var(--brand);opacity:.5;vertical-align:middle;margin-right:4px"></i>예산 속도</span></div>'
  '<div style="margin-top:12px;padding:12px 16px;border-radius:12px;background:var(--tint);color:var(--brandT);font-weight:500">이대로면 월말에 192만원 쓸 것 같아요 · 예산 안이에요</div></section>'
  '<section class="card" style="padding:16px 20px 12px"><div style="display:flex;justify-content:space-between;align-items:baseline"><h2 class="h2">어디에 썼나</h2><span class="cap">세로 선 = 지난달</span></div>' + CATROWS +
  '<button class="chip" style="margin-top:8px;width:100%;justify-content:center">나머지 4개 보기</button></section>'
  '<section class="card"><h2 class="h2">카드 실적</h2>'
  '<div style="margin-top:16px"><div style="display:flex;justify-content:space-between"><span style="font-weight:500">신한 Deep Dream</span><span class="num cap">30만원 중 <b style="color:var(--t1);font-weight:600">27만원</b></span></div><div class="bar" style="height:10px;border-radius:5px;margin-top:8px"><i style="height:10px;border-radius:5px;width:90%"></i></div><div class="s" style="margin-top:6px">3만원 더 쓰면 다음 달 12,000원 할인 · 남은 5일</div></div>'
  '<div style="margin-top:16px"><div style="display:flex;justify-content:space-between"><span style="font-weight:500">우리 카드의정석</span><span style="font-size:13px;font-weight:600;color:var(--ok)">✓ 달성</span></div><div class="bar" style="height:10px;border-radius:5px;margin-top:8px"><i style="height:10px;border-radius:5px;width:100%;background:var(--ok)"></i></div></div></section>'
  '<section class="card"><div style="display:flex;justify-content:space-between;align-items:center"><h2 class="h2">고정비 · 변동비</h2></div><div style="display:flex;align-items:center;gap:20px;margin-top:12px">'
  '<svg width="96" height="96" viewBox="0 0 96 96" role="img" aria-label="고정비 38%, 변동비 62%"><circle cx="48" cy="48" r="38" fill="none" stroke="var(--tint)" stroke-width="14"/><circle cx="48" cy="48" r="38" fill="none" stroke="var(--brand)" stroke-width="14" stroke-dasharray="90.7 238.8" transform="rotate(-90 48 48)"/></svg>'
  '<div style="flex:1"><div style="display:flex;justify-content:space-between"><span><i style="display:inline-block;width:8px;height:8px;border-radius:4px;background:var(--brand);margin-right:6px"></i>고정비</span><b class="num" style="font-weight:600">488,000원</b></div><div style="display:flex;justify-content:space-between;margin-top:8px"><span><i style="display:inline-block;width:8px;height:8px;border-radius:4px;background:var(--tint);margin-right:6px"></i>변동비</span><b class="num" style="font-weight:600">796,300원</b></div><div class="s" style="margin-top:8px">다음 고정 결제 12월 3일 · 통신비 55,000원</div></div></div></section>'
  '<section class="card"><h2 class="h2">6개월 흐름</h2><div style="margin-top:16px">' + B6 + '</div></section>'
  '<a href="Recap.dc.html" class="card press" style="display:flex;align-items:center;gap:12px"><span class="av" style="background:var(--tint);color:var(--brand)">' + svg(P['sparkle'], 20, 1.6) + '</span><span class="tx"><span class="t">10월 결산 다시 보기</span><span class="s">칭호: 알뜰 장보기왕</span></span>' + CHEV + '</a>'
  '</div>' + tabbar('분석'))
page('Analysis.dc.html', '분석', ANALYSIS)

# ---------------- Family ----------------
FAM = ('<div class="body">'
  '<div class="top" style="padding-left:4px"><h1 class="h1">우리 가족 <span class="cap" style="font-size:15px">3명</span></h1><button class="ib" aria-label="가족 초대">' + svg(P['plus']) + '</button></div>'
  '<div class="segw" style="background:var(--line)"><button class="seg {{ f0 }}" onclick="{{ g0 }}">생활비</button><button class="seg {{ f1 }}" onclick="{{ g1 }}">받을 돈</button><button class="seg {{ f2 }}" onclick="{{ g2 }}">경조사</button></div>'
  # tab 0
  '<div style="display:{{ show0 }};flex-direction:column;gap:12px" class="up">'
  '<section class="card"><div class="cap">11월 내가 낸 생활비</div><div style="margin-top:2px">' + amt('1,284,300', 24, 18) + '</div><div class="s">엄마·동생도 같이 보고 있어요</div>'
  '<h3 style="margin:20px 0 4px;font-size:15px;font-weight:600">어디에 썼나</h3>'
  + ''.join('<div style="margin-top:12px"><div style="display:flex;justify-content:space-between;font-size:14px"><span>%s</span><span class="num">%s원</span></div><div class="bar" style="margin-top:6px"><i style="width:%d%%;background:%s"></i></div></div>' % (n, format(v, ','), v * 100 // 412000, c)
            for n, v, c in [('장보기', 412000, 'var(--brand)'), ('공과금·통신', 236000, '#5B8DEF'), ('외식', 186000, '#A3C0F5'), ('교육', 150000, '#A3C0F5')]) + '</section>'
  '<section class="card"><div style="display:flex;justify-content:space-between;align-items:baseline"><h2 class="h2">같이 모으는 돈</h2><span class="cap">제주 여행</span></div>'
  '<div class="num" style="margin-top:8px">' + amt('1,350,000', 20, 15) + ' <span class="cap">/ 2,000,000원</span></div><div class="bar" style="margin-top:12px"><i style="width:67%"></i></div><div class="s" style="margin-top:8px">한 달에 22만원씩이면 3월에 다 모여요</div></section></div>'
  # tab 1
  '<div style="display:{{ show1 }};flex-direction:column;gap:12px" class="up">'
  '<section class="card"><div class="cap">받을 돈</div><div style="margin-top:2px">' + amt('{{ owedTotal }}', 24, 18) + '</div>'
  '<div style="margin-top:16px;padding-top:16px;border-top:1px solid var(--line2)"><div style="display:flex;justify-content:space-between"><b style="font-weight:600">동호회 회식 · 4명</b><span class="cap">11월 29일</span></div>'
  '<div class="s num" style="margin-top:2px">{{ dutchSub }}</div>'
  '<div style="display:flex;gap:8px;margin-top:12px;flex-wrap:wrap"><sc-for list="{{ people }}" as="pp" hint-placeholder-count="3"><button class="{{ pp.cls }}" onclick="{{ pp.pick }}">{{ pp.label }}</button></sc-for></div></div>'
  '<div style="margin-top:16px;padding-top:16px;border-top:1px solid var(--line2);display:flex;align-items:center"><span class="tx" style="flex:1"><b style="font-weight:600">회사 점심 · 3명</b><span class="s num">12,000원 받을 돈 · 입금 알림 대기 중</span></span><button class="btn2 press">받았어요</button></div>'
  '<p class="s" style="margin:16px 0 0">입금 알림이 오면 알려 드릴게요. 맞으면 받았어요를 눌러 주세요.</p></section></div>'
  # tab 2
  '<div style="display:{{ show2 }};flex-direction:column;gap:12px" class="up">'
  '<section class="card" style="padding:8px 20px"><h2 class="h2" style="margin:12px 0 4px">다가오는 일</h2>'
  '<div class="row">' + av('경조사') + '<span class="tx"><span class="t">민수님 결혼식 · 12월 6일 토</span><span class="s num">2023년 내 결혼식에 100,000원 받았어요</span></span></div>'
  '<button class="btn2 press" style="width:100%;margin:4px 0 12px">보낼 돈 기록하기</button></section>'
  '<section class="card" style="padding:8px 20px"><h2 class="h2" style="margin:12px 0 4px">사람별 장부</h2>'
  + ''.join('<div class="row"><span class="av" style="background:var(--sunk);color:var(--t2);font-size:14px;font-weight:600">%s</span><span class="tx"><span class="t">%s</span><span class="s num">낸 돈 %s원 · 받은 돈 %s원</span></span>%s</div>' % (n[0], n, a, b, CHEV)
            for n, a, b in [('김민수 (회사 동기)', '0', '100,000'), ('박지영 (대학 친구)', '50,000', '50,000'), ('이모네', '200,000', '300,000')]) + '</section></div>'
  '</div>' + tabbar('가족'))
FAM_JS = '''state = { t: 0, paid: [true, false, false] };
  renderVals() {
    const s = this.state, on = i => s.t === i ? 'on' : '', sh = i => s.t === i ? 'flex' : 'none', go = i => () => this.setState({ t: i });
    const names = ['지훈', '수진', '도윤'];
    const left = s.paid.filter(p => !p).length;
    const people = names.map((n, i) => ({ cls: 'chip press' + (s.paid[i] ? ' on' : ''), pick: () => { const p = s.paid.slice(); p[i] = !p[i]; this.setState({ paid: p }); }, label: (s.paid[i] ? '✓ ' : '') + n + ' 13,000원' }));
    return { f0: on(0), f1: on(1), f2: on(2), g0: go(0), g1: go(1), g2: go(2), show0: sh(0), show1: sh(1), show2: sh(2),
      owedTotal: (left * 13000 + 12000).toLocaleString('ko-KR'), people,
      dutchSub: left === 0 ? '모두 받았어요' : '3명 중 ' + (3 - left) + '명 받음 · 남은 ' + (left * 13000).toLocaleString('ko-KR') + '원 · 이름을 눌러 받음 표시' };
  }'''
page('Family.dc.html', '가족', FAM, FAM_JS)

# ---------------- More ----------------
def tile(ic, label, href='#', hi=False):
    return '<a class="press" href="%s" style="display:flex;flex-direction:column;align-items:center;gap:8px;font-size:13px;line-height:18px;font-weight:500;color:var(--t2);text-align:center;min-height:48px"><span class="av" style="width:52px;height:52px;border-radius:26px;background:%s;color:%s">%s</span>%s</a>' % (
        href, 'var(--tint)' if hi else 'var(--sunk)', 'var(--brand)' if hi else 'var(--t2)', svg(P[ic], 24, 1.8), label)
def mrow(label, sub='', color='var(--t3)'):
    return '<a class="row press" href="#" style="min-height:52px"><span class="tx t">%s</span><span class="cap" style="color:%s">%s</span>%s</a>' % (label, color, sub, CHEV)
MORE = ('<div class="body">'
  '<div class="top" style="padding-left:4px"><h1 class="h1">전체</h1><button class="ib" aria-label="메뉴 찾기">' + svg(P['search']) + '</button></div>'
  '<section class="card"><div class="cap">우리집 가계부 · 3명이 함께 봐요</div><div style="font-size:20px;line-height:28px;font-weight:700;margin-top:2px">12일 연속 확인 중이에요</div>'
  '<div style="display:flex;gap:8px;margin-top:12px;flex-wrap:wrap"><span style="background:var(--tint);color:var(--brandT);border-radius:8px;padding:4px 10px;font-size:13px;font-weight:600">칭호 · 알뜰 장보기왕</span><span style="background:var(--sunk);color:var(--t2);border-radius:8px;padding:4px 10px;font-size:13px;font-weight:500">1,862건 중 87%를 알아서 적었어요</span></div></section>'
  '<section class="card"><div style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:16px 4px">'
  + tile('card', '카드사<br>가져오기', 'CardImport.dc.html', True) + tile('receipt', '영수증<br>찍기') + tile('sparkle', '카드<br>실적·혜택', 'Analysis.dc.html') + tile('heart', '경조사<br>장부', 'Family.dc.html')
  + tile('repeat', '정기<br>결제') + tile('tag', '분류<br>규칙') + tile('up', '받을 돈', 'Family.dc.html') + tile('chart', '연간<br>결산', 'Analysis.dc.html') + '</div></section>'
  '<section class="card" style="padding:4px 20px"><h2 class="cap" style="margin:12px 0 0;font-weight:500">연결</h2>' + mrow('계좌 · 카드', '7개') + mrow('결제 알림 자동 기록', '켜짐', 'var(--ok)') + '</section>'
  '<section class="card" style="padding:4px 20px"><h2 class="cap" style="margin:12px 0 0;font-weight:500">설정</h2>' + mrow('백업', '구글 드라이브 · 어제 23:00') + mrow('알림') + mrow('보안 · 잠금', '지문') + mrow('화면 · 간단 모드') + mrow('AI 설정') + '</section>'
  '<section class="card" style="padding:4px 20px;margin-bottom:8px"><h2 class="cap" style="margin:12px 0 0;font-weight:500">도움</h2>' + mrow('기능 점검') + mrow('문제 보고 · 앱 정보', '3.4.0') + '</section>'
  '</div>' + tabbar('전체'))
page('More.dc.html', '전체', MORE)

# ---------------- Add (keypad) ----------------
keys = ['1', '2', '3', '4', '5', '6', '7', '8', '9', '00', '0', '⌫']
KEYPAD = ''.join('<button onclick="{{ key%d }}" aria-label="%s" class="press" style="height:56px;border:0;background:transparent;font-size:24px;font-weight:500;color:var(--t1);cursor:pointer;border-radius:12px">%s</button>' % (i, '지우기' if k == '⌫' else k, k) for i, k in enumerate(keys))
ADD = ('<div class="body full" style="padding:0;gap:0;background:var(--bg)">'
  '<div style="display:flex;align-items:center;padding:4px 4px 0"><a href="Main.dc.html" class="ib" aria-label="닫기">' + svg(P['close']) + '</a>'
  '<div class="segw" style="flex:1;margin:0 8px"><button class="seg {{ k0 }}" onclick="{{ q0 }}">지출</button><button class="seg {{ k1 }}" onclick="{{ q1 }}">수입</button><button class="seg {{ k2 }}" onclick="{{ q2 }}">이체</button></div>'
  '<button class="ib" aria-label="영수증 찍기">' + svg(P['receipt']) + '</button></div>'
  '<div style="padding:20px 24px 0"><div class="cap" style="font-size:15px;color:var(--t2)">{{ question }}</div>'
  '<div class="num" style="font-size:36px;line-height:48px;font-weight:700;letter-spacing:-.5px;margin-top:4px;color:{{ amtColor }}">{{ amount }}<span style="font-size:26px;font-weight:600;color:var(--t2);margin-left:2px">원</span></div>'
  '<div style="display:flex;gap:8px;margin-top:12px"><button class="chip press" onclick="{{ a1 }}">+1만</button><button class="chip press" onclick="{{ a5 }}">+5만</button><button class="chip press" onclick="{{ a10 }}">+10만</button></div></div>'
  '<div style="margin:20px 24px 0;display:flex;flex-direction:column;gap:12px">'
  '<a href="Sheet.dc.html" class="row press" style="border-radius:12px;background:var(--sunk);padding:0 12px">' + av('장보기', 32, 18) + '<span class="tx"><span class="t">이마트 성수점</span><span class="s">장보기 · 이마트는 보통 장보기예요</span></span>' + CHEV + '</a>'
  '<div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center"><span class="cap" style="margin-right:4px">어떤 돈인가요?</span><button class="chip {{ m0 }}" onclick="{{ n0 }}">생활비</button><button class="chip {{ m1 }}" onclick="{{ n1 }}">내 개인</button><button class="chip {{ m2 }}" onclick="{{ n2 }}">더치페이</button><button class="chip {{ m3 }}" onclick="{{ n3 }}">경조사</button></div>'
  '<div class="s num" style="display:{{ dutchShow }}">4명 · 내 몫 {{ mine }}원은 지출로, {{ owed }}원은 받을 돈으로 적어요</div>'
  '<div class="s">신한카드 · 오늘 18:32</div></div>'
  '<div style="position:absolute;left:0;right:0;bottom:0;padding:8px 16px 16px;background:var(--bg);border-top:1px solid var(--line2)">'
  '<div style="display:grid;grid-template-columns:repeat(3,1fr);gap:4px">' + KEYPAD + '</div>'
  '<a href="Ledger.dc.html" class="btn press" style="margin-top:8px;opacity:{{ saveOp }};pointer-events:{{ savePe }}">기록하기</a></div></div>')
ADD_JS = '''state = { amount: 9460, kind: 0, mode: 0 };
  renderVals() {
    const s = this.state, keys = ['1','2','3','4','5','6','7','8','9','00','0','<'];
    const press = k => () => { let a = String(s.amount); if (k === '<') a = a.slice(0, -1) || '0'; else a = (a === '0' ? '' : a) + k; const n = Math.min(Number(a), 999999999); this.setState({ amount: n }); };
    const v = { amount: s.amount.toLocaleString('ko-KR'), amtColor: s.amount ? 'var(--t1)' : 'var(--dis)',
      question: ['얼마를 썼나요?', '얼마를 받았나요?', '얼마를 옮겼나요?'][s.kind],
      a1: () => this.setState({ amount: s.amount + 10000 }), a5: () => this.setState({ amount: s.amount + 50000 }), a10: () => this.setState({ amount: s.amount + 100000 }),
      dutchShow: s.mode === 2 ? 'block' : 'none', mine: Math.round(s.amount / 4).toLocaleString('ko-KR'), owed: (s.amount - Math.round(s.amount / 4)).toLocaleString('ko-KR'),
      saveOp: s.amount ? 1 : .4, savePe: s.amount ? 'auto' : 'none' };
    keys.forEach((k, i) => v['key' + i] = press(k));
    [0,1,2].forEach(i => { v['k' + i] = s.kind === i ? 'on' : ''; v['q' + i] = () => this.setState({ kind: i }); });
    [0,1,2,3].forEach(i => { v['m' + i] = s.mode === i ? 'on' : ''; v['n' + i] = () => this.setState({ mode: i }); });
    return v;
  }'''
page('Add.dc.html', '내역 추가', ADD, ADD_JS, 'white')

# ---------------- Category sheet ----------------
cl = ['장보기', '외식', '카페·간식', '교통', '생활', '의료', '경조사', '쇼핑']
GRID = ''.join('<button class="press" onclick="{{ p%d }}" aria-pressed="{{ ap%d }}" style="display:flex;flex-direction:column;align-items:center;gap:6px;border:0;background:transparent;cursor:pointer;padding:4px 0;font-size:13px;font-weight:{{ fw%d }};color:{{ fc%d }}">'
               '<span style="border-radius:28px;padding:2px;border:2px solid {{ bd%d }}">%s</span>%s</button>' % (i, i, i, i, i, av(n, 48, 22), n) for i, n in enumerate(cl))
SHEET = ('<div style="padding:72px 24px;opacity:.6"><div class="cap">{{ store }}</div>' + amt('{{ money }}') + '</div><div class="sheetbg"></div>'
  '<div class="sheet"><div class="grab"></div><div style="display:flex;justify-content:space-between;align-items:center"><h2 class="h1" style="font-size:20px">어떤 지출인가요?</h2><span class="cap num">{{ idx }}/4</span></div>'
  '<p class="s" style="margin:2px 0 16px">{{ store }} · {{ money }}원</p>'
  '<div style="display:{{ gridShow }}"><div style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:8px">' + GRID + '</div>'
  '<label style="display:flex;align-items:center;gap:12px;margin-top:16px;min-height:48px;cursor:pointer" onclick="{{ toggleRule }}"><span style="width:22px;height:22px;border-radius:6px;background:{{ rb }};border:2px solid {{ rbd }};display:flex;align-items:center;justify-content:center">' + svg(P['check'], 14, 2.4, '#FFF') + '</span>다음부터 같은 가게는 자동으로 분류</label>'
  '<p class="cap" style="margin:4px 0 0">카테고리를 누르면 다음 건으로 넘어가요</p></div>'
  '<div style="display:{{ doneShow }};text-align:center;padding:8px 0 4px" class="up"><span class="av" style="width:64px;height:64px;border-radius:32px;margin:0 auto;background:var(--okT);color:var(--ok)">' + svg(P['check'], 32, 2.4) + '</span>'
  '<h3 style="margin:16px 0 4px;font-size:20px;font-weight:700">4건 모두 정리했어요</h3><p class="s" style="margin:0">살림 점수 기록 완결 +4점</p><a href="Main.dc.html" class="btn press" style="margin-top:20px">홈으로</a></div></div>')
SHEET_JS = '''state = { i: 0, rule: true, pick: -1 };
  renderVals() {
    const s = this.state, items = [['GS25 성수역점','6,300'],['다이소 성수점','12,000'],['쿠팡','34,900'],['카카오T','8,700']];
    const done = s.i >= 4, cur = items[Math.min(s.i, 3)];
    const v = { store: cur[0], money: cur[1], idx: Math.min(s.i + 1, 4), gridShow: done ? 'none' : 'block', doneShow: done ? 'block' : 'none',
      toggleRule: () => this.setState({ rule: !s.rule }), rb: s.rule ? 'var(--brand)' : 'transparent', rbd: s.rule ? 'var(--brand)' : 'var(--dis)' };
    for (let k = 0; k < 8; k++) { const on = s.pick === k;
      v['p' + k] = () => { this.setState({ pick: k }); setTimeout(() => this.setState({ i: s.i + 1, pick: -1 }), 300); };
      v['ap' + k] = String(on); v['fw' + k] = on ? 700 : 500; v['fc' + k] = on ? 'var(--brandT)' : 'var(--t2)'; v['bd' + k] = on ? 'var(--brand)' : 'transparent'; }
    return v;
  }'''
page('Sheet.dc.html', '카테고리 고르기', SHEET, SHEET_JS, 'white')

# ---------------- Card import ----------------
CI = ('<div class="body full" style="padding:0;gap:0;background:var(--bg)">'
  '<div style="display:flex;align-items:center;padding:4px;gap:4px"><a href="More.dc.html" class="ib" aria-label="뒤로">' + svg(P['back']) + '</a>'
  '<div style="flex:1;display:flex;align-items:center;gap:8px;background:var(--sunk);border-radius:12px;padding:10px 12px">' + svg(P['lock'], 16, 2, 'var(--t2)') + '<span style="font-size:14px;font-weight:600">shinhancard.com</span><span class="cap">카드사 공식 사이트</span></div>'
  '<button class="ib" aria-label="화면이 이상해요" onclick="{{ menu }}">' + svg('<circle cx="12" cy="5" r="1.4"/><circle cx="12" cy="12" r="1.4"/><circle cx="12" cy="19" r="1.4"/>', 24, 1.8, 'var(--t1)', 'var(--t1)') + '</button></div>'
  '<div style="display:flex;align-items:center;padding:8px 24px 16px;gap:8px"><sc-for list="{{ steps }}" as="st" hint-placeholder-count="3"><sc-if value="{{ st.line }}" hint-placeholder-val="{{ false }}"><span style="flex:1;height:2px;background:{{ st.lineBg }};transition:background .3s"></span></sc-if><span style="display:flex;align-items:center;gap:6px;font-size:13px;font-weight:{{ st.fw }};color:{{ st.fc }}"><span style="width:22px;height:22px;border-radius:11px;display:flex;align-items:center;justify-content:center;font-size:12px;font-weight:600;background:{{ st.db }};color:{{ st.df }}">{{ st.mark }}</span>{{ st.name }}</span></sc-for></div>'
  '<div style="flex:1;margin:0 16px;height:470px;border-radius:16px;background:var(--sunk);display:flex;align-items:center;justify-content:center;color:var(--t3);font-size:14px;border:1px dashed var(--line)">{{ pageText }}</div>'
  '<div style="position:absolute;left:0;right:0;bottom:0;padding:16px 24px 24px;background:var(--bg)"><p class="s" style="margin:0 0 12px;font-size:14px;line-height:20px">{{ hint }}</p><button class="btn press" onclick="{{ next }}">{{ cta }}</button></div>'
  '<div class="sheetbg" style="display:{{ mShow }}" onclick="{{ menu }}"></div>'
  '<div class="sheet" style="display:{{ mShow }}"><div class="grab"></div><h2 class="h2">화면이 이상해요</h2>'
  + ''.join('<button class="row press" style="width:100%;border:0;background:transparent;text-align:left;font-size:15px;color:var(--t1)"><span class="tx"><span class="t">' + a + '</span><span class="s">' + b + '</span></span></button>' for a, b in [('아래 창 끌어올리기', '버튼이 화면 밖에 있을 때'), ('PC 화면으로 보기', '모바일 화면이 안 열릴 때'), ('처음부터 다시', '로그인부터 다시 해요')]) + '</div></div>')
CI_JS = '''state = { st: 0, m: false };
  renderVals() {
    const s = this.state, names = ['로그인', '이용내역', '가져오기'];
    const steps = names.map((n, i) => ({ name: n, line: i > 0, lineBg: i <= s.st ? 'var(--brand)' : 'var(--line)', fw: i === s.st ? 600 : 500, fc: i <= s.st ? 'var(--t1)' : 'var(--t3)',
      db: i < s.st ? 'var(--brand)' : (i === s.st ? 'var(--tint)' : 'var(--sunk)'), df: i < s.st ? '#FFFFFF' : (i === s.st ? 'var(--brandT)' : 'var(--t3)'), mark: i < s.st ? '✓' : String(i + 1) }));
    const T = [['신한카드 로그인 화면', '로그인 정보는 머니플로우가 보거나 저장하지 않아요. 카드사 화면에서 이용내역만 읽어 와요.', '로그인했어요'],
      ['카드 이용내역 화면', '이용내역 화면을 열어 두었어요. 기간이 맞는지 확인해 주세요.', '이 화면에서 가져오기'],
      ['42건을 찾았어요 · 새 내역 17건', '같은 날·같은 금액 25건은 이미 있어서 건너뛰어요. 건너뛴 내역 보기', '17건 가져오기']][s.st];
    return { steps, pageText: T[0], hint: T[1], cta: T[2], next: () => this.setState({ st: (s.st + 1) % 3 }), menu: () => this.setState({ m: !s.m }), mShow: s.m ? 'block' : 'none' };
  }'''
page('CardImport.dc.html', '카드사 가져오기', CI, CI_JS, 'white')

# ---------------- 3D objects ----------------
def obj3d(kind, size=160):
    g = '<defs><radialGradient id="b%s" cx="35%%" cy="28%%" r="80%%"><stop offset="0" stop-color="#CFE0FF"/><stop offset=".55" stop-color="#3D7BFF"/><stop offset="1" stop-color="#1A47C9"/></radialGradient>' \
        '<radialGradient id="y%s" cx="35%%" cy="28%%" r="80%%"><stop offset="0" stop-color="#FFF4C8"/><stop offset=".55" stop-color="#FFC342"/><stop offset="1" stop-color="#D98A00"/></radialGradient>' \
        '<radialGradient id="g%s" cx="35%%" cy="28%%" r="80%%"><stop offset="0" stop-color="#C9F5E0"/><stop offset=".6" stop-color="#20C997"/><stop offset="1" stop-color="#0A8F63"/></radialGradient></defs>' % (kind, kind, kind)
    won = '<path d="M-22-18l9 36 13-28 13 28 9-36M-28-4h56" fill="none" stroke="#FFF" stroke-width="7" stroke-linecap="round" stroke-linejoin="round"/>'
    shapes = {
     'coin': '<circle cx="80" cy="74" r="58" fill="url(#b%s)"/><ellipse cx="58" cy="44" rx="22" ry="11" fill="#FFF" opacity=".5" transform="rotate(-30 58 44)"/><g transform="translate(80 76)">%s</g>' % (kind, won),
     'trophy': '<path d="M46 30h68v32a34 34 0 0 1-68 0z" fill="url(#y%s)"/><path d="M46 40H32a16 16 0 0 0 16 24M114 40h14a16 16 0 0 1-16 24" fill="none" stroke="#D98A00" stroke-width="8"/><rect x="72" y="94" width="16" height="24" fill="#D98A00"/><rect x="54" y="116" width="52" height="18" rx="7" fill="url(#y%s)"/><ellipse cx="64" cy="44" rx="8" ry="15" fill="#FFF" opacity=".55"/>' % (kind, kind),
     'card': '<g transform="rotate(-12 80 80)"><rect x="22" y="42" width="116" height="76" rx="14" fill="url(#b%s)"/><rect x="22" y="62" width="116" height="14" fill="#0B2E8F" opacity=".4"/><ellipse cx="56" cy="52" rx="24" ry="7" fill="#FFF" opacity=".4"/></g><circle cx="122" cy="116" r="28" fill="url(#g%s)"/><path d="M109 116l9 9 17-17" fill="none" stroke="#FFF" stroke-width="7" stroke-linecap="round" stroke-linejoin="round"/>' % (kind, kind),
     'coins': '<circle cx="60" cy="90" r="44" fill="url(#y%s)"/><g transform="translate(60 92) scale(.75)">%s</g><circle cx="106" cy="66" r="40" fill="url(#b%s)"/><ellipse cx="92" cy="44" rx="14" ry="8" fill="#FFF" opacity=".5" transform="rotate(-30 92 44)"/><g transform="translate(106 68) scale(.7)">%s</g>' % (kind, won, kind, won),
     'house': '<path d="M80 22l58 46v62a8 8 0 0 1-8 8H30a8 8 0 0 1-8-8V68z" fill="url(#b%s)"/><path d="M80 22l58 46" stroke="#1A47C9" stroke-width="6" stroke-linecap="round"/><rect x="66" y="92" width="28" height="46" rx="5" fill="#FFC342"/><ellipse cx="54" cy="64" rx="16" ry="8" fill="#FFF" opacity=".45" transform="rotate(-35 54 64)"/>' % kind,
     'note': '<g transform="rotate(-6 80 80)"><rect x="34" y="20" width="92" height="116" rx="14" fill="url(#b%s)"/><rect x="50" y="44" width="56" height="8" rx="4" fill="#FFF" opacity=".85"/><rect x="50" y="62" width="40" height="8" rx="4" fill="#FFF" opacity=".6"/><ellipse cx="58" cy="32" rx="18" ry="6" fill="#FFF" opacity=".45"/></g><circle cx="118" cy="114" r="24" fill="#FFC342"/><path d="M118 104v20M108 114h20" stroke="#FFF" stroke-width="6" stroke-linecap="round"/>' % kind,
    }
    return '<svg width="%d" height="%d" viewBox="0 0 160 160" aria-hidden="true">%s<ellipse cx="80" cy="150" rx="44" ry="6" fill="#000" opacity=".08"/>%s</svg>' % (size, size, g, shapes[kind])

SUCC = ('<div class="devbar">시안 상태: <button class="{{ s0 }}" onclick="{{ p0 }}">예산 지킴</button><button class="{{ s1 }}" onclick="{{ p1 }}">가져오기</button><button class="{{ s2 }}" onclick="{{ p2 }}">더치페이</button><button class="{{ s3 }}" onclick="{{ p3 }}">30일 연속</button></div>'
  '<div style="position:absolute;inset:0;background:linear-gradient(180deg,var(--tint) 0%,var(--bg) 55%);display:flex;flex-direction:column;text-align:center">'
  '<div style="flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;padding:0 24px">'
  '<div class="hero">' + ''.join('<div style="display:{{ show%d }}">%s</div>' % (i, obj3d(k, 180)) for i, k in enumerate(['trophy', 'card', 'coins', 'house'])) + '</div>'
  '<h1 class="t1" style="margin:24px 0 8px;font-size:24px;line-height:32px;font-weight:700">{{ title }}</h1><p style="margin:0;color:var(--t2);white-space:pre-line">{{ sub }}</p>'
  '<div class="num" style="margin-top:20px;background:var(--surf);border-radius:12px;padding:12px 20px;box-shadow:0 1px 2px rgba(0,0,0,.08);font-weight:500">{{ chip }}</div>'
  '<div style="margin-top:12px;font-size:13px;font-weight:600;color:var(--brandT)">{{ score }}</div></div>'
  '<div style="padding:16px 24px 24px"><a href="Main.dc.html" class="btn press">확인</a><a href="Ledger.dc.html" style="display:flex;align-items:center;justify-content:center;height:48px;color:var(--t2);font-weight:500">{{ cta2 }}</a></div></div>')
SUCC_CSS = '@keyframes pop{0%{transform:scale(.4) translateY(24px);opacity:0}70%{transform:scale(1.06)}100%{transform:none}}@keyframes fl{50%{transform:translateY(-6px)}}.hero{animation:pop .6s cubic-bezier(.2,1.2,.4,1) both,fl 3s ease-in-out .6s 1}.t1{animation:up .4s .35s both}'
SUCC_JS = '''state = { k: 0 };
  renderVals() {
    const k = this.state.k;
    const T = [['10월 예산을 지켰어요!', '200만원 중 187만원만 썼어요.\\n3달 연속이에요.', '남은 13만원, 비상금으로 기록할까요?', '살림 점수 +5', '10월 결산 보기'],
      ['17건을 가져왔어요', '신한카드 11월 이용내역을\\n가계부에 넣었어요.', '이미 있던 25건은 건너뛰었어요', '', '가져온 내역 보기'],
      ['받을 돈 다 받았어요', '동호회 회식 3명 모두\\n돈을 보냈어요.', '받은 돈 39,000원', '살림 점수 +3', '내역 보기'],
      ['30일 연속 확인!', '한 달 동안 매일 가계부를 봤어요.\\n새 앱 아이콘을 쓸 수 있어요.', '휴식권 2개 남아 있어요', '', '아이콘 바꾸기']][k];
    const v = { k, title: T[0], sub: T[1], chip: T[2], score: T[3], cta2: T[4] };
    for (let i = 0; i < 4; i++) { v['s' + i] = k === i ? 'on' : ''; v['p' + i] = () => this.setState({ k: i }); v['show' + i] = k === i ? 'block' : 'none'; }
    return v;
  }'''
page('Success.dc.html', '성공 순간', SUCC, SUCC_JS, 'white')
s = open(OUT + 'Success.dc.html').read().replace('</style>', SUCC_CSS + '</style>', 1); open(OUT + 'Success.dc.html', 'w').write(s)

# ---------------- Recap (monthly story) ----------------
REC = ('<div style="position:absolute;inset:0;background:{{ bg }};color:{{ fg }};transition:background .4s;display:flex;flex-direction:column" onclick="{{ next }}">'
  '<div style="display:flex;gap:4px;padding:12px 16px 0"><sc-for list="{{ bars }}" as="b" hint-placeholder-count="6"><span style="flex:1;height:3px;border-radius:2px;background:{{ b.bg }};opacity:{{ b.op }}"></span></sc-for></div>'
  '<div style="display:flex;justify-content:space-between;align-items:center;padding:8px 8px 0 20px"><span style="font-size:13px;font-weight:600;opacity:.8">10월 결산</span><a href="Main.dc.html" class="ib" aria-label="닫기" style="color:inherit">' + svg(P['close']) + '</a></div>'
  '<div style="flex:1;display:flex;flex-direction:column;justify-content:center;padding:0 28px">'
  '<div class="up" style="font-size:17px;font-weight:500;opacity:.85">{{ a }}</div>'
  '<div class="up num" style="font-size:40px;line-height:52px;font-weight:700;letter-spacing:-1px;margin-top:8px;animation-delay:.1s;white-space:pre-line">{{ b }}</div>'
  '<div class="up" style="font-size:15px;margin-top:12px;opacity:.85;animation-delay:.2s;white-space:pre-line">{{ c }}</div>'
  '<div class="up" style="margin-top:28px;animation-delay:.3s;display:{{ objShow }}">' + obj3d('house', 140) + '</div></div>'
  '<div style="padding:0 24px 32px;text-align:center;font-size:13px;opacity:.7">{{ foot }}</div></div>')
REC_JS = '''state = { i: 0 };
  renderVals() {
    const P = [['10월 우리집은', '187만원', '예산 200만원 안에서 썼어요', 1],
      ['제일 많이 쓴 곳', '장보기\\n41만원', '지난달보다 3만원 줄었어요', 0],
      ['단골 가게', '이마트 9번', '그다음은 스타벅스 7번, GS25 6번', 0],
      ['무지출 데이', '7일', '주말 무지출이 4일이나 있었어요', 0],
      ['이번 달 칭호', '알뜰\\n장보기왕', '살림 점수 평균 81점 · 지난달 +4', 0],
      ['친구에게 자랑하기', '공유 카드', '금액은 가리고 칭호만 보여 줘요', 0]];
    const i = this.state.i, p = P[i], blue = i % 2 === 0;
    const bars = P.map((_, j) => ({ bg: blue ? '#FFFFFF' : 'var(--brand)', op: j <= i ? 1 : .3 }));
    return { i, a: p[0], b: p[1], c: p[2], objShow: p[3] ? 'block' : 'none', bars,
      bg: blue ? '#0064FF' : 'var(--bg)', fg: blue ? '#FFFFFF' : 'var(--t1)', foot: i < 5 ? '화면을 누르면 다음으로' : '처음부터 다시 보기',
      next: () => this.setState({ i: (i + 1) % 6 }) };
  }'''
page('Recap.dc.html', '월간 결산', REC, REC_JS, 'white')

# ---------------- States (empty / loading / errors) ----------------
def state_block(i, icon_html, title, sub, btn, btn2=''):
    return ('<div style="display:{{ show%d }};text-align:center;padding:72px 32px 0" class="up">%s<h2 style="margin:24px 0 8px;font-size:20px;line-height:28px;font-weight:700">%s</h2><p class="s" style="font-size:15px;line-height:22px;margin:0;white-space:pre-line">%s</p>'
            '<button class="btn2 press" style="margin-top:24px">%s</button>%s</div>') % (i, icon_html, title, sub, btn,
            ('<div><button style="border:0;background:transparent;min-height:48px;color:var(--t3);font-size:14px;cursor:pointer">%s</button></div>' % btn2) if btn2 else '')
def circ(ic, bg='var(--sunk)', fg='var(--t3)'):
    return '<span class="av" style="width:96px;height:96px;border-radius:48px;margin:0 auto;background:%s;color:%s">%s</span>' % (bg, fg, svg(P[ic], 44, 1.6))
SK = ''.join('<div style="display:flex;gap:12px;align-items:center;margin-bottom:20px"><div class="sk" style="width:40px;height:40px;border-radius:20px"></div><div style="flex:1"><div class="sk" style="height:14px;width:%d%%"></div><div class="sk" style="height:12px;width:%d%%;margin-top:8px"></div></div><div class="sk" style="height:14px;width:64px"></div></div>' % (a, b) for a, b in [(60, 40), (50, 30), (70, 35), (45, 30)])
ST = ('<div class="devbar" style="flex-wrap:wrap">시안 상태: ' + ''.join('<button class="{{ s%d }}" onclick="{{ p%d }}">%s</button>' % (i, i, n) for i, n in enumerate(['내역 없음', '불러오는 중', '검색 없음', '알림 꺼짐', '로그인 풀림', '새 내역 0건', '오프라인', '결제 취소'])) + '</div>'
  '<div class="body full" style="padding:56px 0 0;gap:0;background:var(--bg)"><h1 class="h1" style="padding:0 20px">가계부</h1>'
  + state_block(0, '<div style="width:140px;margin:0 auto">' + obj3d('note', 140) + '</div>', '아직 기록이 없어요', '카드 결제 알림을 켜 두면\n결제할 때마다 알아서 적어 드려요', '결제 알림 켜기', '직접 적을게요')
  + '<div style="display:{{ show1 }};padding:24px 20px 0"><div class="sk" style="height:76px;border-radius:16px;margin-bottom:28px"></div>' + SK + '</div>'
  + state_block(2, circ('search'), "'올리브영' 내역이 없어요", '이번 달에는 없어요.\n기간을 넓혀 볼까요?', '3개월 동안 찾아보기')
  + state_block(3, circ('bellx', 'var(--tint)', 'var(--brand)'), '결제 알림을 못 읽고 있어요', '휴대폰 설정에서 권한이 꺼졌어요.\n다시 켜면 빠진 결제도 찾아 드려요', '다시 켜기', '나중에 할게요')
  + state_block(4, circ('lock', 'var(--tint)', 'var(--brand)'), '카드사 로그인이 풀렸어요', '다시 로그인하면\n어디까지 가져왔는지 기억하고 이어서 가져올게요', '다시 로그인하기')
  + state_block(5, circ('check', 'var(--okT)', 'var(--ok)'), '새로 가져올 내역이 없어요', '11월 내역이 모두 기록돼 있어요', '확인')
  + state_block(6, circ('wifioff'), '인터넷 연결이 불안정해요', '기록은 이 휴대폰에 저장해 뒀어요.\n연결되면 백업도 이어서 할게요', '다시 시도')
  + state_block(7, circ('swap', 'var(--tint)', 'var(--brand)'), '스타벅스 결제가 취소됐어요', '취소 알림을 받아서\n5,600원 내역을 지웠어요', '내역 보기', '잘못 지웠어요 · 되살리기')
  + '</div>' + tabbar('가계부'))
ST_CSS = '@keyframes sh{0%{background-position:-200px 0}100%{background-position:200px 0}}.sk{background:linear-gradient(90deg,var(--sunk) 0,var(--line) 50%,var(--sunk) 100%);background-size:400px 100%;animation:sh 1.2s linear infinite;border-radius:8px}'
ST_JS = '''state = { k: 0 };
  renderVals() { const k = this.state.k, v = {};
    for (let i = 0; i < 8; i++) { v['s' + i] = k === i ? 'on' : ''; v['p' + i] = () => this.setState({ k: i }); v['show' + i] = k === i ? 'block' : 'none'; }
    return v; }'''
page('Empty.dc.html', '빈 화면 · 오류', ST, ST_JS, 'white')
s = open(OUT + 'Empty.dc.html').read().replace('</style>', ST_CSS + '</style>', 1); open(OUT + 'Empty.dc.html', 'w').write(s)

# ---------------- Onboarding ----------------
def opt(i, label, sub=''):
    return '<button class="press opt {{ a%d }}" onclick="{{ pa%d }}"><span><b style="display:block;font-weight:600">%s</b>%s</span></button>' % (i, i, label, ('<span class="s">%s</span>' % sub) if sub else '')
def cardopt(i, n):
    return '<button class="press opt {{ c%d }}" onclick="{{ pc%d }}" style="justify-content:center"><b style="font-weight:600">%s</b></button>' % (i, i, n)
ONB_CSS = '.opt{display:flex;align-items:center;width:100%;min-height:64px;border-radius:16px;border:2px solid var(--line2);background:var(--sunk);padding:0 16px;font-size:16px;color:var(--t1);cursor:pointer;text-align:left}.opt.on{border-color:var(--brand);background:var(--tint)}'
ONB = ('<div class="body full" style="padding:0;gap:0;background:var(--bg)">'
  '<div style="display:flex;align-items:center;padding:4px"><button class="ib" onclick="{{ back }}" aria-label="이전" style="visibility:{{ backVis }}">' + svg(P['back']) + '</button>'
  '<div style="flex:1;height:4px;border-radius:2px;background:var(--line2);margin:0 12px"><div style="height:4px;border-radius:2px;background:var(--brand);width:{{ prog }};transition:width .3s cubic-bezier(.05,.7,.1,1)"></div></div><span class="cap" style="width:48px;text-align:center">{{ stepLabel }}</span></div>'
  '<div style="padding:24px 24px 0;display:{{ q0 }}" class="up"><h1 style="margin:0;font-size:24px;line-height:34px;font-weight:700">누구와 함께<br>가계부를 보나요?</h1><p class="s" style="margin:8px 0 28px;font-size:15px">나중에 언제든 바꿀 수 있어요</p><div style="display:flex;flex-direction:column;gap:8px">'
  + opt(0, '혼자 봐요') + opt(1, '가족과 같이 봐요', '생활비는 내가 내고, 가족은 함께 봐요') + opt(2, '부부가 같이 써요', '둘 다 기록하고 한 가계부로 합쳐요') + '</div></div>'
  '<div style="padding:24px 24px 0;display:{{ q1 }}" class="up"><h1 style="margin:0;font-size:24px;line-height:34px;font-weight:700">주로 쓰는 카드를<br>골라 주세요</h1><p class="s" style="margin:8px 0 28px;font-size:15px">여러 개 골라도 돼요</p><div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">'
  + ''.join(cardopt(i, n) for i, n in enumerate(['신한카드', 'KB국민카드', '우리카드', '삼성카드', '현대카드', 'NH농협카드'])) + '</div></div>'
  '<div style="padding:24px 24px 0;display:{{ q2 }};text-align:center" class="up"><span class="av" style="width:96px;height:96px;border-radius:48px;margin:24px auto 0;background:var(--tint);color:var(--brand)">' + svg(P['bell'], 44, 1.6) + '</span>'
  '<h1 style="margin:24px 0 8px;font-size:24px;line-height:34px;font-weight:700">결제 알림을 읽어도 될까요?</h1><p class="s" style="font-size:15px;line-height:22px;margin:0">카드 결제 알림이 오면 금액과 가게만 읽어서<br>가계부에 바로 적어 드려요</p>'
  '<div style="margin-top:24px;text-align:left;background:var(--sunk);border-radius:16px;padding:16px">' + ''.join('<div style="display:flex;gap:12px;align-items:center;min-height:36px"><span class="av" style="width:24px;height:24px;border-radius:12px;background:var(--surf);font-size:12px;font-weight:700;color:var(--brandT)">%d</span><span style="font-size:14px">%s</span></div>' % (i + 1, t) for i, t in enumerate(['다음 화면에서 <b>머니플로우</b>를 찾아요', '스위치를 켜요', '뒤로 가면 자동으로 돌아와요'])) + '</div>'
  '<div style="margin-top:16px;font-size:14px;font-weight:600;color:var(--ok);display:{{ permOk }}">✓ 연결됐어요</div></div>'
  '<div style="padding:24px 24px 0;display:{{ q3 }}" class="up"><h1 style="margin:0;font-size:24px;line-height:34px;font-weight:700">한 달 생활비는<br>얼마로 할까요?</h1><p class="s" style="margin:8px 0 28px;font-size:15px">비슷한 3인 가족은 평균 210만원 써요</p>'
  '<div class="num" style="font-size:36px;line-height:48px;font-weight:700;border-bottom:2px solid var(--brand);padding-bottom:8px">{{ budget }}<span style="font-size:26px;font-weight:600;color:var(--t2)">만원</span></div>'
  '<div style="display:flex;gap:8px;margin-top:16px"><button class="chip press" onclick="{{ bm }}">−10만</button><button class="chip press" onclick="{{ bp }}">+10만</button></div></div>'
  '<div style="padding:48px 24px 0;display:{{ q4 }};text-align:center" class="up"><div style="width:150px;margin:0 auto">' + obj3d('coin', 150) + '</div>'
  '<h1 style="margin:16px 0 20px;font-size:24px;line-height:34px;font-weight:700">준비가 끝났어요</h1><div style="display:inline-flex;flex-direction:column;align-items:flex-start;gap:8px"><sc-for list="{{ checks }}" as="c" hint-placeholder-count="3"><div style="display:flex;align-items:center;gap:10px;font-size:16px"><span style="width:22px;height:22px;border-radius:11px;background:{{ c.bg }};color:#FFF;display:flex;align-items:center;justify-content:center;font-size:13px;font-weight:700">{{ c.mark }}</span>{{ c.t }}</div></sc-for></div>'
  '<div style="margin-top:28px;text-align:left;background:var(--tint);border-radius:16px;padding:16px;display:flex;gap:12px;align-items:center"><span class="av" style="background:var(--surf);color:var(--brand)">' + svg(P['card'], 20, 1.6) + '</span><span class="tx"><b style="display:block;font-weight:600;color:var(--brandT)">지난달 내역도 가져올까요?</b><span class="s">카드사에서 한 번에 가져오면 바로 분석을 볼 수 있어요</span></span></div></div>'
  '<div style="position:absolute;left:0;right:0;bottom:0;padding:16px 24px 24px;background:var(--bg)"><button class="btn press" onclick="{{ next }}">{{ cta }}</button>'
  '<button onclick="{{ skip }}" style="display:{{ skipShow }};width:100%;border:0;background:transparent;min-height:48px;color:var(--t3);font-size:14px;cursor:pointer;margin-top:4px">{{ skipText }}</button></div></div>')
ONB_JS = '''state = { step: 0, who: 1, cards: [0], budget: 200, perm: false };
  renderVals() {
    const s = this.state, st = s.step, sh = i => st === i ? 'block' : 'none';
    const ok = (t, good) => ({ t, bg: good ? 'var(--brand)' : 'var(--line)', mark: good ? '✓' : '·' });
    const v = { q0: sh(0), q1: sh(1), q2: sh(2), q3: sh(3), q4: sh(4), budget: s.budget,
      prog: ((st + 1) * 20) + '%', stepLabel: st < 4 ? (st + 1) + '/4' : '', backVis: st > 0 && st < 4 ? 'visible' : 'hidden', back: () => this.setState({ step: st - 1 }),
      bm: () => this.setState({ budget: Math.max(50, s.budget - 10) }), bp: () => this.setState({ budget: s.budget + 10 }),
      permOk: s.perm ? 'block' : 'none',
      cta: st === 2 ? (s.perm ? '다음' : '알림 읽기 허용하기') : (st === 4 ? '지난달 내역 가져오기' : '다음'),
      next: () => { if (st === 2 && !s.perm) { this.setState({ perm: true }); return; } this.setState({ step: (st + 1) % 5 }); },
      skipShow: st === 2 || st === 4 ? 'block' : 'none', skipText: st === 2 ? '나중에 할게요 · 직접 적거나 카드사에서 가져올 수 있어요' : '나중에 할게요',
      skip: () => this.setState({ step: st === 4 ? 0 : 3 }),
      checks: [ok(['혼자 쓰는', '가족 3명', '부부'][s.who] + ' 가계부 만들기', true), ok('카드 결제 알림 ' + (s.perm ? '연결' : '나중에 연결'), s.perm), ok('생활비 예산 ' + s.budget + '만원', true)] };
    [0,1,2].forEach(i => { v['a' + i] = s.who === i ? 'on' : ''; v['pa' + i] = () => this.setState({ who: i }); });
    [0,1,2,3,4,5].forEach(i => { v['c' + i] = s.cards.includes(i) ? 'on' : ''; v['pc' + i] = () => this.setState({ cards: s.cards.includes(i) ? s.cards.filter(x => x !== i) : [...s.cards, i] }); });
    return v;
  }'''
page('Onboarding.dc.html', '시작하기', ONB, ONB_JS, 'white')
s = open(OUT + 'Onboarding.dc.html').read().replace('</style>', ONB_CSS + '</style>', 1); open(OUT + 'Onboarding.dc.html', 'w').write(s)

# ---------------- Icons ----------------
def icon1(size=72, mono=False, bgc=None):
    # wave two lines
    bg = 'none' if mono else (bgc or 'url(#ig1)')
    w2 = '#FFFFFF' if mono else '#7FE3D4'
    defs = '' if mono else '<defs><linearGradient id="ig1" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#3D8BFF"/><stop offset="1" stop-color="#0057E6"/></linearGradient></defs>'
    return ('<svg width="%d" height="%d" viewBox="0 0 108 108" aria-hidden="true">%s<rect width="108" height="108" fill="%s"/>'
            '<path d="M28 46c8-9 16-9 24 0s16 9 24 0" fill="none" stroke="#FFF" stroke-width="9" stroke-linecap="round"/>'
            '<path d="M28 62c8 9 16 9 24 0s16-9 24 0" fill="none" stroke="%s" stroke-width="%s" stroke-linecap="round"/>'
            '<circle cx="80" cy="54" r="5" fill="#FFF"/></svg>') % (size, size, defs, bg, w2, 7 if mono else 9)
def icon2(size=72, mono=False):
    bg = 'none' if mono else '#FFFFFF'
    c1 = '#FFF' if mono else '#0064FF'; c2 = '#FFF' if mono else '#00B39A'
    return ('<svg width="%d" height="%d" viewBox="0 0 108 108" aria-hidden="true"><rect width="108" height="108" fill="%s"/>'
            '<path d="M40 70v-24a6 6 0 0 1 6-6h24a6 6 0 0 1 6 6v24a6 6 0 0 1-6 6H56" fill="none" stroke="%s" stroke-width="8" stroke-linecap="round"/>'
            '<path d="M30 84l18-18M48 66H36M48 66v12" fill="none" stroke="%s" stroke-width="7" stroke-linecap="round" stroke-linejoin="round"/></svg>') % (size, size, bg, c1, c2)
def mask(inner, shape, size=72):
    r = {'sq': '22%', 'circle': '50%', 'squircle': '30%'}[shape]
    return '<span style="display:inline-block;width:%dpx;height:%dpx;border-radius:%s;overflow:hidden;box-shadow:0 1px 3px rgba(0,0,0,.15)">%s</span>' % (size, size, r, inner)
others = [('#0064FF', '토스형'), ('#FFE300', '카카오형'), ('#03C75A', '네이버형'), ('#00C27A', '뱅샐형'), ('#3182F6', '은행형'), ('#1F2A44', '증권형')]
def ibox(inner, r, size):
    return '<span style="display:inline-block;width:%dpx;height:%dpx;border-radius:%s;overflow:hidden;box-shadow:0 1px 3px rgba(0,0,0,.15);vertical-align:middle">%s</span>' % (size, size, r, inner)
def iset(k):
    f = icon1 if k == 0 else icon2
    big = f(132); sm = f(48); sh = f(56)
    mono = f(56, mono=True).replace('#FFF', '#2B3F5C'); st = f(24, mono=True); st18 = f(18, mono=True)
    return dict(big=big, sm=sm, shapes=''.join(ibox(sh, r, 56) for r in ['22%', '50%', '30%']), mono=mono, st=st, st18=st18)
I = [iset(0), iset(1)]
def both(key):
    return ''.join('<span style="display:{{ c%d }}">%s</span>' % (k, I[k][key]) for k in (0, 1))
ICONS = ('<div class="body full" style="padding:16px;gap:16px">'
  '<h1 class="h1" style="padding:0 4px">앱 아이콘 후보</h1>'
  '<div class="segw" style="background:var(--line)"><button class="seg {{ i0 }}" onclick="{{ j0 }}">1위 물결 두 줄</button><button class="seg {{ i1 }}" onclick="{{ j1 }}">2위 ㅁ + 화살표</button></div>'
  '<section class="card" style="text-align:center"><div style="display:{{ c0 }}">' + ibox(I[0]['big'], '22%', 132) + '<p class="s" style="margin:12px 0 0">흰 물결과 민트 물결이 흐르다 한 점으로 모여요.<br>가족의 돈이 한곳에 모인다는 뜻이에요.</p></div>'
  '<div style="display:{{ c1 }}">' + ibox(I[1]['big'], '22%', 132) + '<p class="s" style="margin:12px 0 0">흰 바탕의 \'ㅁ\'(머니) 안으로 화살표가 들어와요.<br>결제가 알아서 기록된다는 뜻이에요.</p></div>'
  '<div style="display:flex;justify-content:center;gap:16px;margin-top:16px">' + ''.join('<span style="display:{{ c%d }};gap:16px">%s</span>' % (k, I[k]['shapes']) for k in (0, 1)) + '</div><p class="cap" style="margin:8px 0 0">기종별 모양: 둥근 사각 · 원 · 스퀘어클</p></section>'
  '<section class="card"><h2 class="h2">다른 앱 사이에서 (48px)</h2>'
  '<div style="margin-top:12px;border-radius:16px;padding:16px 8px;background:linear-gradient(160deg,#4A6A92,#22344F);display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:16px 0;text-align:center;color:#FFF;font-size:11px">'
  + ''.join('<div><span style="display:block;width:48px;height:48px;margin:0 auto 4px;border-radius:14px;background:%s"></span>%s</div>' % (c, n) for c, n in others[:3])
  + '<div><span style="display:block;width:48px;height:48px;margin:0 auto 4px;border-radius:14px;overflow:hidden">' + both('sm') + '</span><b>머니플로우</b></div>'
  + ''.join('<div><span style="display:block;width:48px;height:48px;margin:0 auto 4px;border-radius:14px;background:%s"></span>%s</div>' % (c, n) for c, n in others[3:]) + '<div></div></div>'
  '<p class="cap" style="margin:8px 0 0">색 네모는 다른 금융 앱의 대표색만 표시했어요(실제 아이콘 아님).</p></section>'
  '<section class="card"><h2 class="h2">테마 아이콘 · 알림 아이콘</h2><div style="display:flex;gap:20px;align-items:center;margin-top:12px">'
  '<div style="text-align:center"><span style="display:inline-flex;width:56px;height:56px;border-radius:28px;background:#D8E2F1;align-items:center;justify-content:center;overflow:hidden">' + both('mono') + '</span><div class="cap">테마(단색)</div></div>'
  '<div style="flex:1;background:#191F28;border-radius:12px;padding:10px 14px;color:#FFF;font-size:13px;display:flex;align-items:center;gap:8px"><span>9:41</span><span style="display:inline-flex;width:18px;height:18px">' + both('st18') + '</span><span style="opacity:.7;margin-left:auto">상태 표시줄</span></div></div>'
  '<div style="margin-top:12px;display:flex;gap:12px;background:var(--sunk);border-radius:16px;padding:12px"><span style="width:24px;height:24px;border-radius:12px;background:var(--brand);display:inline-flex;overflow:hidden;flex:none">' + both('st') + '</span><span class="tx"><b style="font-size:14px;font-weight:600">이마트 9,460원 기록했어요</b><span class="s">장보기 · 우리집 생활비 · 신한카드</span><span style="display:flex;gap:16px;margin-top:6px;font-size:13px;font-weight:600;color:var(--brandT)"><span>카테고리 바꾸기</span><span>더치페이</span></span></span></div></section>'
  '</div>')
ICON_JS = """state = { k: 0 };
  renderVals() { const k = this.state.k;
    return { i0: k === 0 ? 'on' : '', i1: k === 1 ? 'on' : '', j0: () => this.setState({ k: 0 }), j1: () => this.setState({ k: 1 }),
      c0: k === 0 ? 'inline-block' : 'none', c1: k === 1 ? 'inline-block' : 'none' }; }"""
page('Icons.dc.html', '아이콘 · 알림', ICONS, ICON_JS)

# ---------------- canvas ----------------
order = [('Onboarding', '0 시작하기 (권한 단계 포함)'), ('Main', '① 홈'), ('ScoreSheet', '① 살림 점수 근거'), ('Ledger', '② 가계부 (목록·달력·밀어서 삭제)'), ('Analysis', '③ 분석'), ('Family', '④ 가족 (생활비·받을 돈·경조사)'), ('More', '⑤ 전체'),
         ('Add', '내역 추가 (숫자 키패드)'), ('Sheet', '카테고리 고르기'), ('CardImport', '카드사 가져오기'), ('Success', '성공 순간'), ('Recap', '월간 결산'), ('Empty', '빈 화면 · 오류'), ('MainDark', '홈 · 다크'), ('Icons', '앱 아이콘')]
boards = {}
for i, (n, t) in enumerate(order):
    boards[n + '.dc.html'] = {'x': (i % 7) * 470, 'y': (i // 7) * 1004, 'w': 390, 'h': 844, 'title': t, 'is_interactive': True}
canvas = {'v': 3, 'createdOnFiles': {'v': 1, 'at': '2026-11-30T09:00:00Z'}, 'title': '머니플로우 시안', 'launch': {'view': 'canvas'}, 'pages': [], 'boards': boards,
          'order': [n + '.dc.html' for n, _ in order],
          'notes': {'t1': {'x': 0, 'y': -300, 'text': '머니플로우 시안 v3 — 디자인 토큰 통일 · Pretendard · 대비 4.5:1 · 터치 48 · 분석/결산/권한/오류 추가', 'kind': 'title1', 'maxW': 3200}},
          'designSystems': []}
json.dump(canvas, open(OUT + 'canvas.json', 'w'), ensure_ascii=False)
print('ok', len(order))

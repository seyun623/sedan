# -*- coding: utf-8 -*-
exec(open('/tmp/claude-0/-home-user-sedan/693bc327-4deb-5ef3-93e4-b89ea3a608d5/scratchpad/v3/screens2.py').read().split("boards = []")[0])
import json

def st(kind, text):
    return badge(text, {'got': 'ok', 'wait': 'blue', 'no': 'warn', 'full': 'gray'}[kind])

CARDS = [
 dict(name='신한 Deep Dream', tail='1234', grad='#3D7BFF,#1A47C9', need=300000, done=270000, excl=84000, days=5, pace='달성할 것 같아요', paceKind='wait',
      total='8,600', bens=[
        ('got', '스타벅스 50% 할인', '받았어요 · 3,000원 (월 한도 5,000원)', ['11.30 스타벅스 성수 5,600원 → 2,800원 할인', '11.12 스타벅스 서울숲 400원 할인'], 60),
        ('got', '대중교통 10% 할인', '받았어요 · 5,000원 (한도 다 씀)', ['11월 지하철·버스 52,300원 → 5,000원 할인'], 100),
        ('wait', '편의점 5% 할인', '이번 달 실적을 채우면 다음 달부터 받아요', ['GS25 6,300원 · CU 4,200원 이용'], 0),
        ('no', '영화 2,000원 할인', '이번 달 영화관 이용이 없어요', [], 0)]),
 dict(name='우리 카드의정석', tail='5678', grad='#2EC7A6,#0A8F63', need=300000, done=341000, excl=12000, days=5, pace='달성했어요', paceKind='got',
      total='12,400', bens=[
        ('got', '쇼핑 10% 청구할인', '받았어요 · 10,000원 (한도 다 씀)', ['11.28 쿠팡 34,900원', '11.21 쿠팡 12,800원 외 4건'], 100),
        ('got', '배달앱 5% 할인', '받았어요 · 2,400원', ['배민 3건 48,000원'], 48),
        ('full', '주유 리터당 60원', '이번 달 주유 이용이 없어요', [], 0)]),
]

def ben_rows(ci, c):
    out = ''
    for bi, (k, n, s, tx, pct) in enumerate(c['bens']):
        lst = ''.join('<div class="s num" style="padding:4px 0 0 0">· %s</div>' % t for t in tx) or '<div class="s">해당 결제가 없어요</div>'
        out += ('<div style="padding:12px 0;border-top:1px solid var(--line2)">'
                '<button onclick="{{ o%d_%d }}" class="press" aria-expanded="{{ e%d_%d }}" style="display:flex;width:100%%;gap:12px;align-items:center;border:0;background:transparent;text-align:left;cursor:pointer;padding:0;color:var(--t1);min-height:44px">'
                '<span class="tx"><span class="t">%s</span><span class="s">%s</span></span>%s</button>'
                '%s<div style="display:{{ d%d_%d }};margin-top:6px;padding:10px 12px;border-radius:12px;background:var(--sunk)">%s<div class="cap" style="margin-top:6px">%s</div></div></div>') % (
            ci, bi, ci, bi, n, s, st(k, {'got': '받음', 'wait': '다음 달', 'no': '안 받음', 'full': '해당 없음'}[k]),
            ('<div class="bar" style="margin-top:8px;height:6px"><i style="width:%d%%;background:%s"></i></div>' % (pct, 'var(--ok)' if pct == 100 else 'var(--brand)')) if k == 'got' else '',
            ci, bi, lst, '명세서 할인 금액과 비교해 확인했어요' if k == 'got' else '공식 혜택 안내 기준')
    return out

def card_block(ci, c):
    pct = min(c['done'] * 100 // c['need'], 100)
    left = max(c['need'] - c['done'], 0)
    return ('<div style="display:{{ show%d }};flex-direction:column;gap:12px">' % ci +
      '<section class="card"><div style="display:flex;justify-content:space-between;align-items:center"><b style="font-weight:600">11월 실적</b>%s</div>' % st(c['paceKind'], c['pace']) +
      '<div style="margin-top:8px">' + amt(format(c['done'], ','), 24, 18) + ' <span class="cap num">/ %s원</span></div>' % format(c['need'], ',') +
      '<div style="position:relative;height:10px;border-radius:5px;background:var(--line);margin-top:10px"><i style="position:absolute;left:0;top:0;height:10px;border-radius:5px;width:%d%%;background:%s"></i>%s</div>' % (
          pct, 'var(--ok)' if pct == 100 else 'var(--brand)', '' if pct == 100 else '<i style="position:absolute;top:0;height:10px;border-radius:0 5px 5px 0;left:%d%%;width:%d%%;background:var(--brand);opacity:.25"></i>' % (pct, min(100 - pct, 12))) +
      '<div class="s num" style="margin-top:8px">%s</div>' % ('3만원 더 쓰면 다음 달 혜택을 받아요 · 남은 %d일 · 평소 속도면 %d일쯤 채워요' % (c['days'], 28) if left else '실적을 채웠어요. 다음 달 혜택이 그대로 유지돼요') +
      '<div style="display:flex;gap:8px;margin-top:12px"><div style="flex:1;padding:10px 12px;border-radius:12px;background:var(--sunk)"><div class="cap">실적 인정</div><b class="num" style="font-weight:600">%s원</b></div>' % format(c['done'], ',') +
      '<div style="flex:1;padding:10px 12px;border-radius:12px;background:var(--sunk)"><div class="cap">실적 제외</div><b class="num" style="font-weight:600">%s원</b><div class="cap">관리비·상품권·세금</div></div></div></section>'
      '<section class="card" style="padding:12px 20px 8px"><div style="display:flex;justify-content:space-between;align-items:baseline"><h2 class="h2">혜택 현황</h2><span class="cap">눌러서 결제 보기</span></div>' % format(c['excl'], ',') +
      ben_rows(ci, c) + '</section></div>')

TOP = (head('카드 혜택 현황', 'More.dc.html') +
  '<section class="card" style="background:var(--tint)"><div class="cap" style="color:var(--brandT)">11월에 받은 카드 혜택</div><div class="num" style="font-size:28px;line-height:36px;font-weight:700;color:var(--brandT)">21,000<span style="font-size:20px;font-weight:600">원</span></div>'
  '<div class="s" style="color:var(--t2)">2장 중 1장 실적 달성 · 놓친 혜택 1개</div></section>'
  '<div style="display:flex;gap:8px;overflow-x:auto;margin:0 -16px;padding:0 16px">' +
  ''.join('<button onclick="{{ p%d }}" class="press" aria-pressed="{{ ap%d }}" style="flex:0 0 auto;display:flex;align-items:center;gap:10px;border:2px solid {{ bd%d }};background:var(--surf);border-radius:16px;padding:10px 14px;cursor:pointer;text-align:left"><span style="width:36px;height:24px;border-radius:4px;background:linear-gradient(135deg,%s)"></span><span><b style="display:block;font-size:14px;font-weight:600;color:var(--t1)">%s</b><span class="cap num">혜택 %s원</span></span></button>' % (i, i, i, c['grad'], c['name'], c['total']) for i, c in enumerate(CARDS)) + '</div>'
  + ''.join(card_block(i, c) for i, c in enumerate(CARDS)) +
  '<section class="card" style="padding:12px 20px 8px"><h2 class="h2">어디서 어떤 카드를 쓸까</h2>'
  + ''.join('<div class="row">%s<span class="tx"><span class="t">%s</span><span class="s">%s</span></span></div>' % (av(c), a, b) for c, a, b in [
      ('카페·간식', '카페는 신한 Deep Dream', '50% 할인 · 이번 달 2,000원 남았어요'), ('쇼핑', '쿠팡은 우리 카드의정석', '한도 다 썼어요 · 12월 1일부터 다시'), ('장보기', '장보기는 신한 Deep Dream', '실적 3만원 채우기에 좋아요')]) +
  '</section><p class="cap" style="margin:0 4px">혜택 조건은 카드사 공식 안내에서 확인했고, 받은 금액은 명세서·청구 안내의 할인 금액으로 맞춰 봐요.</p>')
JS = '''state = { c: 0, open: {} };
  renderVals() { const s = this.state, v = {};
    for (let i = 0; i < 2; i++) { v['p' + i] = () => this.setState({ c: i }); v['ap' + i] = String(s.c === i); v['bd' + i] = s.c === i ? 'var(--brand)' : 'transparent'; v['show' + i] = s.c === i ? 'flex' : 'none';
      for (let b = 0; b < 4; b++) { const k = i + '_' + b, on = !!s.open[k];
        v['o' + k] = () => { const o = Object.assign({}, s.open); o[k] = !on; this.setState({ open: o }); }; v['e' + k] = String(on); v['d' + k] = on ? 'block' : 'none'; } }
    return v; }'''
scr('Benefits.dc.html', '카드 혜택 현황', TOP, JS)
c = json.load(open(OUT + 'canvas.json'))
c['boards']['Benefits.dc.html'] = {'x': 1880, 'y': 4016, 'w': 390, 'h': 844, 'title': '카드 혜택 현황 (실적 가능·받았는지)', 'is_interactive': True}
if 'Benefits.dc.html' not in c['order']: c['order'].append('Benefits.dc.html')
json.dump(c, open(OUT + 'canvas.json', 'w'), ensure_ascii=False)
print('ok')

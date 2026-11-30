# -*- coding: utf-8 -*-
# Remaining screens (v3 tokens). Run: python3 -I screens2.py
exec(open('/tmp/claude-0/-home-user-sedan/693bc327-4deb-5ef3-93e4-b89ea3a608d5/scratchpad/v3/build.py').read().split("exec(open(")[0])
import json
CHEV = svg(P['chev'], 16, 2.0, 'var(--chev)')

def head(title, back='More.dc.html', right=''):
    return ('<div style="display:flex;align-items:center;min-height:56px;padding:4px 4px 0;gap:4px"><a href="%s" class="ib" aria-label="뒤로">%s</a>'
            '<h1 style="margin:0;flex:1;font-size:19px;line-height:26px;font-weight:700">%s</h1>%s</div>') % (back, svg(P['back']), title, right)
def sw(on=True):
    return ('<span role="switch" aria-checked="%s" style="flex:none;width:48px;height:28px;border-radius:14px;background:%s;position:relative;display:inline-block">'
            '<span style="position:absolute;top:3px;left:%s;width:22px;height:22px;border-radius:11px;background:#FFF;box-shadow:0 1px 2px rgba(0,0,0,.2)"></span></span>') % (
            'true' if on else 'false', 'var(--brand)' if on else 'var(--dis)', '23px' if on else '3px')
def srow(t, s='', right=None, href='#'):
    right = CHEV if right is None else right
    return '<a class="row press" href="%s"><span class="tx"><span class="t">%s</span>%s</span>%s</a>' % (href, t, ('<span class="s">%s</span>' % s) if s else '', right)
def sec(title, inner, pad='4px 20px'):
    return '<section class="card" style="padding:%s">%s%s</section>' % (pad, ('<h2 class="cap" style="margin:12px 0 0;font-weight:500">%s</h2>' % title) if title else '', inner)
def badge(text, kind='ok'):
    c = {'ok': ('var(--okT)', 'var(--ok)'), 'warn': ('#FFF4DB', '#8A5300'), 'blue': ('var(--tint)', 'var(--brandT)'), 'gray': ('var(--sunk)', 'var(--t2)')}[kind]
    return '<span style="display:inline-flex;align-items:center;height:24px;padding:0 8px;border-radius:6px;background:%s;color:%s;font-size:12px;font-weight:600;white-space:nowrap">%s</span>' % (c[0], c[1], text)
def scr(name, title, inner, js='renderVals() { return {}; }', white=False, tab=None):
    body = '<div class="body%s" style="%s">%s</div>' % ('' if tab else ' full', 'padding:0 16px 32px', inner)
    page(name, title, body + (tabbar(tab) if tab else ''), js, 'white' if white else '')
def toggles(n):
    return '''state = { t: [%s] };
  renderVals() { const s = this.state, v = {};
    s.t.forEach((on, i) => { v['tb' + i] = on ? 'var(--brand)' : 'var(--dis)'; v['tl' + i] = on ? '23px' : '3px'; v['ta' + i] = String(on);
      v['tp' + i] = () => { const t = s.t.slice(); t[i] = !t[i]; this.setState({ t }); }; });
    return v; }''' % ','.join(['true'] * n)
def tsw(i):
    return ('<button role="switch" aria-checked="{{ ta%d }}" onclick="{{ tp%d }}" style="flex:none;width:48px;height:28px;border:0;border-radius:14px;background:{{ tb%d }};position:relative;cursor:pointer;transition:background .2s">'
            '<span style="position:absolute;top:3px;left:{{ tl%d }};width:22px;height:22px;border-radius:11px;background:#FFF;box-shadow:0 1px 2px rgba(0,0,0,.2);transition:left .2s"></span></button>') % (i, i, i, i)
def trow(i, t, s=''):
    return '<div class="row"><span class="tx"><span class="t">%s</span>%s</span>%s</div>' % (t, ('<span class="s">%s</span>' % s) if s else '', tsw(i))

boards = []

# 1 Account / card detail
ACC = (head('신한 Deep Dream', 'More.dc.html', '<button class="ib" aria-label="카드 수정">' + svg('<path d="M4 20h4L19 9l-4-4L4 16z"/>') + '</button>') +
  '<section class="card"><div style="display:flex;gap:12px;align-items:center"><span class="av" style="width:48px;height:32px;border-radius:6px;background:linear-gradient(135deg,#3D7BFF,#1A47C9)"></span><span class="tx"><span class="t">신용카드 · 끝자리 1234</span><span class="s">결제일 매달 3일 · 결제 계좌 급여통장</span></span></div>'
  '<div class="cap" style="margin-top:16px">12월 3일 결제 예정</div><div>' + amt('634,890', 24, 18) + '</div>'
  '<div class="s" style="margin-top:2px">청구 안내에서 읽었어요 · 11월 25일</div></section>'
  '<div class="segw" style="background:var(--line)"><button class="seg {{ a0 }}" onclick="{{ b0 }}">실적·혜택</button><button class="seg {{ a1 }}" onclick="{{ b1 }}">포인트</button><button class="seg {{ a2 }}" onclick="{{ b2 }}">내역</button></div>'
  '<div style="display:{{ v0 }};flex-direction:column;gap:12px">'
  '<section class="card"><div style="display:flex;justify-content:space-between"><b style="font-weight:600">11월 실적</b><span class="num cap">30만원 중 <b style="color:var(--t1)">27만원</b></span></div><div class="bar" style="height:10px;border-radius:5px;margin-top:8px"><i style="height:10px;border-radius:5px;width:90%"></i></div>'
  '<div class="s" style="margin-top:6px">3만원 더 쓰면 다음 달 할인 12,000원 · 남은 5일</div><div class="s" style="margin-top:2px">실적 제외: 상품권·세금·관리비 (공식 안내 기준)</div></section>'
  '<section class="card" style="padding:8px 20px"><div style="display:flex;justify-content:space-between;align-items:center;min-height:48px"><h2 class="h2">혜택</h2><button class="btn2 press" style="height:36px;font-size:13px">공식 사이트에서 다시 찾기</button></div>'
  + ''.join('<div class="row"><span class="tx"><span class="t">%s</span><span class="s">%s</span></span>%s</div>' % (a, b, c) for a, b, c in [
      ('스타벅스 50% 할인', '월 1회 · 최대 5,000원', badge('✓ 확인됨')), ('대중교통 10% 할인', '월 최대 5,000원', badge('✓ 확인됨')), ('편의점 5% 할인', '공식 페이지에서 찾지 못했어요', badge('⚠ 확인 필요', 'warn'))]) +
  '<p class="cap" style="margin:4px 0 12px">출처: shinhancard.com 상품 안내 · 11월 20일</p></section></div>'
  '<div style="display:{{ v1 }};flex-direction:column;gap:12px"><section class="card"><div class="cap">마이신한포인트</div><div class="num" style="font-size:24px;font-weight:700">12,480<span style="font-size:16px;color:var(--t2)">P</span></div><div class="s">다음 달 소멸 예정 1,200P</div><button class="btn2 press" style="margin-top:12px;width:100%">카드사에서 포인트 다시 읽기</button></section></div>'
  '<div style="display:{{ v2 }};flex-direction:column;gap:12px"><section class="card" style="padding:8px 20px">'
  + ''.join('<div class="row">%s<span class="tx"><span class="t">%s</span><span class="s">%s</span></span><b class="num" style="font-weight:600">%s</b></div>' % (av(c), a, b, m) for c, a, b, m in [
      ('장보기', '이마트 · 우유 외 2건', '11월 30일', '−9,460원'), ('카페·간식', '스타벅스', '11월 30일 · 50% 할인 적용', '−5,600원'), ('교통', '카카오T', '11월 28일', '−8,700원')]) + '</section></div>')
ACC_JS = '''state = { t: 0 };
  renderVals() { const t = this.state.t, v = {};
    for (let i = 0; i < 3; i++) { v['a' + i] = t === i ? 'on' : ''; v['b' + i] = () => this.setState({ t: i }); v['v' + i] = t === i ? 'flex' : 'none'; }
    return v; }'''
scr('AccountDetail.dc.html', '계좌·카드 상세', ACC, ACC_JS); boards.append(('AccountDetail', '계좌·카드 상세 (실적·혜택 ✓/⚠·포인트)'))

# 2 Budget
cats = [('장보기', 412000, 450000), ('외식', 286000, 250000), ('생활', 198000, 300000), ('카페·간식', 92000, 80000), ('교통', 88000, 120000)]
BUD = (head('예산', 'Main.dc.html', '<button class="ib" aria-label="예산 수정">' + svg('<path d="M4 20h4L19 9l-4-4L4 16z"/>') + '</button>') +
  '<section class="card"><div class="cap">11월 생활비 예산</div><div>' + amt('715,700', 28, 20) + ' <span class="cap">남았어요</span></div>'
  '<div class="bar" style="margin-top:12px;height:8px"><i style="height:8px;width:64%"></i></div><div class="cap num" style="display:flex;justify-content:space-between;margin-top:8px"><span>2,000,000원 중 1,284,300원</span><span>하루 7만 1천원</span></div>'
  '<div style="margin-top:16px;padding:12px 16px;border-radius:12px;background:var(--sunk);display:flex;align-items:center;gap:12px"><span class="tx"><span class="t">10월에서 이월된 130,000원</span><span class="s">예산에 더해 두었어요</span></span>' + tsw(0) + '</div></section>'
  '<section class="card" style="padding:8px 20px"><h2 class="h2" style="margin:12px 0 4px">카테고리 예산</h2>'
  + ''.join('<div class="row" style="min-height:64px">%s<span class="tx"><span style="display:flex;justify-content:space-between"><span class="t">%s</span><span class="num s">%s / %s원</span></span><span class="bar" style="display:block;margin-top:6px"><i style="width:%d%%;background:%s"></i></span><span class="s" style="margin-top:2px;%s">%s</span></span></div>' % (
      av(n), n, format(v, ','), format(b, ','), min(v * 100 // b, 100), 'var(--neg)' if v > b else 'var(--brand)', 'color:var(--neg)' if v > b else '', ('%s원 넘었어요' % format(v - b, ',')) if v > b else ('%s원 남았어요' % format(b - v, ','))) for n, v, b in cats) +
  '<button class="chip" style="width:100%;justify-content:center;margin:8px 0 12px">+ 카테고리 예산 추가</button></section>'
  + sec('알림', trow(1, '80% 쓰면 알려 주기', '하루에 쓸 수 있는 금액으로 알려 드려요') + trow(2, '카테고리 예산 넘으면 알려 주기')))
scr('Budget.dc.html', '예산', BUD, toggles(3)); boards.append(('Budget', '예산 (이월·카테고리·알림)'))

# 3 Transaction detail / edit
TX = (head('내역', 'Ledger.dc.html', '<button class="ib" aria-label="삭제">' + svg(P['trash'], 24, 1.8, 'var(--neg)') + '</button>') +
  '<section class="card" style="text-align:center;padding:24px 20px">' + av('장보기', 56, 28).replace('class="av"', 'class="av" style="margin:0 auto"', 1) +
  '<div class="s" style="margin-top:12px;font-size:15px">이마트 성수점</div><div>' + amt('−9,460', 32, 24) + '</div><div class="s">11월 30일 18:32 · 신한카드 · 자동 기록</div></section>'
  + sec('', ''.join(srow(a, '', '<span class="s" style="margin-right:4px">%s</span>%s' % (b, CHEV), 'Sheet.dc.html' if a == '카테고리' else '#') for a, b in [
      ('카테고리', '장보기'), ('어떤 돈인가요', '우리집 생활비'), ('결제 수단', '신한카드'), ('날짜', '11월 30일 18:32'), ('태그', '#주말장보기'), ('메모', '없음')]))
  + sec('상품', ''.join('<div class="row" style="min-height:44px"><span class="tx t">%s</span><span class="num s">%s</span></div>' % (a, b) for a, b in [('서울우유 1L', '2,980원'), ('계란 15구', '5,480원'), ('대파', '1,000원')]) + '<p class="cap" style="margin:4px 0 12px">영수증 사진에서 읽었어요 · 사진 보기</p>')
  + sec('더 하기', srow('할부로 나눠 기록', '3개월이면 매달 3,153원') + srow('환불 받았어요', '환불 금액만큼 줄여요') + srow('외화 결제', '환율 적용해서 원화로 기록') + srow('더치페이로 바꾸기', '받을 돈을 따로 적어요')))
scr('TxDetail.dc.html', '내역 상세', TX); boards.append(('TxDetail', '내역 상세·수정 (할부·환불·외화·상품)'))

# 4 Ledger filter sheet
FIL = ('<div style="padding:72px 20px;opacity:.5"><div class="h1">가계부</div></div><div class="sheetbg"></div>'
  '<div class="sheet" style="max-height:760px;overflow:auto"><div class="grab"></div><div style="display:flex;justify-content:space-between;align-items:center"><h2 class="h1" style="font-size:20px">필터</h2><button style="border:0;background:transparent;color:var(--t3);min-height:48px;font-size:14px;cursor:pointer">초기화</button></div>'
  '<h3 class="cap" style="margin:12px 0 8px;font-weight:500">저장한 필터</h3><div style="display:flex;gap:8px;flex-wrap:wrap"><button class="chip on">주말 외식</button><button class="chip">아이 교육비</button><button class="chip">5만원 넘는 결제</button></div>'
  '<h3 class="cap" style="margin:20px 0 8px;font-weight:500">기간</h3><div style="display:flex;gap:8px;flex-wrap:wrap"><button class="chip">이번 달</button><button class="chip">지난달</button><button class="chip on">3개월</button><button class="chip">직접 고르기</button></div>'
  '<h3 class="cap" style="margin:20px 0 8px;font-weight:500">종류</h3><div style="display:flex;gap:8px;flex-wrap:wrap"><button class="chip on">지출</button><button class="chip">수입</button><button class="chip">이체</button><button class="chip">받을 돈</button></div>'
  '<h3 class="cap" style="margin:20px 0 8px;font-weight:500">카테고리</h3><div style="display:flex;gap:8px;flex-wrap:wrap">' + ''.join('<button class="chip%s">%s</button>' % (' on' if n == '외식' else '', n) for n in ['장보기', '외식', '카페·간식', '교통', '생활', '의료', '경조사', '쇼핑']) + '</div>'
  '<h3 class="cap" style="margin:20px 0 8px;font-weight:500">금액</h3><div style="display:flex;gap:8px;align-items:center"><span class="chip num" style="flex:1">0원</span><span class="cap">~</span><span class="chip num" style="flex:1">제한 없음</span></div>'
  '<h3 class="cap" style="margin:20px 0 8px;font-weight:500">결제 수단 · 요일</h3><div style="display:flex;gap:8px;flex-wrap:wrap"><button class="chip">전체 카드</button><button class="chip on">토·일만</button></div>'
  '<div style="display:flex;gap:8px;margin-top:24px"><button class="btn2 press" style="flex:1;height:56px;border-radius:16px">이 필터 저장</button><a href="Ledger.dc.html" class="btn press" style="flex:2">23건 보기</a></div></div>')
page('Filter.dc.html', '가계부 필터', FIL, cls='white'); boards.append(('Filter', '가계부 상세 필터·저장한 필터'))

# 5 Card site list
sites = [('신한카드', 'shinhancard.com', '어제 가져옴'), ('KB국민카드', 'card.kbcard.com', '3일 전'), ('삼성카드', 'samsungcard.com', ''), ('현대카드', 'hyundaicard.com', ''), ('롯데카드', 'lottecard.co.kr', ''), ('하나카드', 'hanacard.co.kr', '')]
CIL = (head('카드사에서 가져오기') +
  '<section class="card" style="display:flex;gap:12px;align-items:center;padding:16px 20px"><span class="av" style="background:var(--tint);color:var(--brand)">' + svg(P['lock'], 20, 1.6) + '</span><span class="tx"><span class="t">로그인 정보는 저장하지 않아요</span><span class="s">카드사 공식 화면에서 이용내역만 읽어 와요</span></span></section>'
  + sec('카드사', ''.join(srow(a, b + (' · ' + c if c else ''), (badge(c, 'blue') if c else '') + CHEV, 'CardImport.dc.html') for a, b, c in sites))
  + sec('BC카드로 묶인 카드', srow('우리 · NH농협 · IBK기업', 'bccard.com 한 곳에서 카드별로 골라 가져와요', None, 'CardImport.dc.html'))
  + sec('다른 방법', srow('엑셀 · CSV 파일', '카드사에서 받은 파일', None, 'FileImport.dc.html') + srow('쇼핑몰 주문 연동', '상품명을 결제에 붙여요', None, 'OrderLink.dc.html')))
scr('CardList.dc.html', '카드사 목록', CIL); boards.append(('CardList', '카드사 목록 (BC 묶음·다른 방법)'))

# 6 Import preview
rows = [('신한', '이마트 성수점', '11.30', '9,460', 'new'), ('신한', '스타벅스 성수', '11.30', '5,600', 'dup'), ('우리', '한우마을 성수', '11.29', '52,000', 'new'), ('우리', 'GS25 성수역점', '11.29', '6,300', 'new'), ('농협', '쿠팡', '11.28', '34,900', 'new'), ('농협', '카카오T', '11.28', '8,700', 'dup')]
PRV = (head('가져올 내역 확인', 'CardImport.dc.html') +
  '<section class="card" style="padding:16px 20px"><div style="display:flex;justify-content:space-between;align-items:baseline"><b style="font-weight:600">42건 찾았어요</b><span class="cap">새 내역 17건 · 이미 있는 25건</span></div>'
  '<h3 class="cap" style="margin:12px 0 8px;font-weight:500">카드별로 고르기 (BC)</h3><div style="display:flex;gap:8px;flex-wrap:wrap"><button class="chip on">전체</button><button class="chip">우리카드 4건</button><button class="chip">NH농협 2건</button></div>'
  '<div style="margin-top:12px;padding:12px 16px;border-radius:12px;background:var(--sunk)" class="s num">우리카드(4) 12월 결제 632,990원 · 청구서에서 읽었어요</div></section>'
  '<section class="card" style="padding:8px 20px">' + ''.join(
      '<label class="row" style="cursor:pointer"><span style="width:22px;height:22px;border-radius:6px;flex:none;display:flex;align-items:center;justify-content:center;background:%s;border:2px solid %s">%s</span><span class="tx"><span class="t">%s</span><span class="s">%s · %s카드%s</span></span><b class="num" style="font-weight:600;%s">−%s원</b></label>' % (
        'var(--brand)' if k == 'new' else 'transparent', 'var(--brand)' if k == 'new' else 'var(--dis)', svg(P['check'], 14, 2.4, '#FFF') if k == 'new' else '', n, d, c, ' · 이미 있어서 건너뛰어요' if k == 'dup' else '', 'color:var(--dis)' if k == 'dup' else '', m) for c, n, d, m, k in rows) +
  '<button class="chip" style="width:100%;justify-content:center;margin:8px 0 12px">건너뛴 25건 보기</button></section>'
  '<a href="Success.dc.html" class="btn press">17건 가져오기</a>')
scr('ImportPreview.dc.html', '가져오기 미리보기', PRV); boards.append(('ImportPreview', '가져오기 미리보기 (카드별·중복 건너뛰기)'))

# 7 File import
FI = (head('파일로 가져오기', 'CardList.dc.html') +
  '<section class="card" style="text-align:center;padding:28px 20px;border:2px dashed var(--line);background:var(--surf)"><span class="av" style="width:64px;height:64px;border-radius:32px;margin:0 auto;background:var(--tint);color:var(--brand)">' + svg('<path d="M12 16V4M7 9l5-5 5 5M4 20h16"/>', 28, 1.8) + '</span>'
  '<b style="display:block;margin-top:12px;font-weight:600">엑셀 · CSV 파일 고르기</b><span class="s">카드사·은행에서 받은 파일이면 돼요. 병합된 칸도 읽어요</span></section>'
  '<section class="card"><div style="display:flex;gap:12px;align-items:center"><span class="av" style="background:var(--okT);color:var(--ok)">' + svg(P['check'], 20, 2) + '</span><span class="tx"><span class="t">신한카드_11월.xlsx</span><span class="s">48줄 · 첫 줄이 제목이에요</span></span></div>'
  '<h3 class="cap" style="margin:16px 0 8px;font-weight:500">어느 칸이 무엇인가요?</h3>'
  + ''.join('<div class="row" style="min-height:48px"><span class="tx t">%s</span><span class="chip" style="min-height:36px">%s ▾</span></div>' % (a, b) for a, b in [('날짜', 'A열 이용일자'), ('가게', 'C열 가맹점명'), ('금액', 'E열 이용금액'), ('할부', 'F열 (없으면 일시불)')]) +
  '<p class="s" style="margin:8px 0 0">다음에도 같은 모양이면 기억해 둘게요</p></section>'
  '<a href="ImportPreview.dc.html" class="btn press">48건 미리보기</a>')
scr('FileImport.dc.html', '파일 가져오기', FI); boards.append(('FileImport', '파일 가져오기 (칸 맞추기)'))

# 8 Order link
OL = (head('쇼핑몰 주문 연동', 'CardList.dc.html') +
  '<p class="s" style="margin:0 4px;font-size:14px;line-height:20px">쇼핑몰 주문 내역을 읽어서 카드 결제에 상품 이름을 붙여요. "쿠팡 34,900원"이 "쿠팡 · 기저귀 외 1건"이 돼요.</p>'
  + sec('쇼핑몰', ''.join(srow(a, b, (badge(c, 'ok') if c else '<span class="btn2" style="height:36px;font-size:13px">연결</span>'), '#') for a, b, c in [('쿠팡', '최근 3개월 주문 12건', '연결됨'), ('네이버쇼핑', '', ''), ('11번가', '', ''), ('G마켓', '', '')]))
  + sec('최근에 붙인 상품', ''.join('<div class="row">%s<span class="tx"><span class="t">%s</span><span class="s">%s</span></span><b class="num" style="font-weight:600">%s</b></div>' % (av(c), a, b, m) for c, a, b, m in [
      ('쇼핑', '쿠팡 · 기저귀 외 1건', '11월 28일 · 농협카드', '−34,900원'), ('생활', '쿠팡 · 세탁세제', '11월 21일 · 신한카드', '−12,800원')])))
scr('OrderLink.dc.html', '쇼핑몰 주문 연동', OL); boards.append(('OrderLink', '쇼핑몰 주문 연동'))

# 9 Auto capture settings + diagnostics
AC = (head('결제 알림 자동 기록') +
  '<section class="card" style="display:flex;gap:12px;align-items:center"><span class="av" style="background:var(--okT);color:var(--ok)">' + svg(P['check'], 20, 2) + '</span><span class="tx"><span class="t">잘 읽고 있어요</span><span class="s">오늘 3건 기록 · 마지막 18:32 신한카드</span></span></section>'
  + sec('읽어 올 곳', trow(0, '카드사 앱 알림', '신한 · KB · 우리 · 삼성 외 6곳') + trow(1, '문자', '카드 결제 문자') + trow(2, '카카오 알림톡', '카드사 알림톡') + trow(3, '은행 입출금 알림', '더치페이 받은 돈 찾기'))
  + sec('영수증', trow(4, '사진첩 영수증 자동 인식', '찍은 영수증을 결제에 붙여요'))
  + sec('잘 안 될 때', srow('진단하기', '권한·배터리·알림 설정을 한 번에 점검해요') + srow('테스트 알림 보내기', '가짜 결제 알림으로 기록되는지 확인') + srow('읽지 못한 알림', '최근 2건 · 눌러서 직접 기록'))
  )
scr('AutoCapture.dc.html', '자동 기록 설정', AC, toggles(5)); boards.append(('AutoCapture', '결제 알림 자동 기록·진단'))

# 10 Security
SEC = (head('보안 · 잠금') + sec('앱 잠금', trow(0, '앱 열 때 잠금', '') + trow(1, '지문으로 열기', '지문이 안 되면 휴대폰 잠금으로') + srow('잠금 시간', '', '<span class="s" style="margin-right:4px">바로</span>' + CHEV) + srow('비밀번호 바꾸기'))
  + sec('비밀번호를 잊었을 때', srow('복구 코드', '종이에 적어 두세요 · 만든 날 9월 2일') + srow('구글 비밀번호 관리자에 저장', '', badge('저장됨')))
  + sec('데이터', '<div class="row"><span class="tx"><span class="t">이 휴대폰 안에서 암호화돼 있어요</span><span class="s">카드 비밀번호·로그인 정보는 저장하지 않아요</span></span>' + svg(P['shield'], 24, 1.8, 'var(--ok)') + '</div>'))
scr('Security.dc.html', '보안', SEC, toggles(2)); boards.append(('Security', '보안·잠금'))

# 11 Backup + Drive
BK = (head('백업') +
  '<section class="card"><div style="display:flex;gap:12px;align-items:center"><span class="av" style="background:var(--tint);color:var(--brand)">' + svg(P['cloud'], 20, 1.6) + '</span><span class="tx"><span class="t">구글 드라이브에 백업했어요</span><span class="s">어제 23:00 · 1,862건 · 4.2MB</span></span></div><button class="btn press" style="margin-top:16px">지금 백업하기</button></section>'
  + sec('자동 백업', trow(0, '매일 밤 자동 백업', '와이파이에서만') + trow(1, '휴대폰 안에도 한 부 보관', '최근 7개'))
  + sec('구글 드라이브', srow('연결된 계정', '가계부 전용 계정 · 가족 3명 공유') + srow('가족 합산', '엄마·동생 가계부를 함께 보기'))
  + sec('복원', srow('백업에서 되살리기', '복원 전에 지금 상태를 한 번 더 백업해요') + '<p class="cap" style="margin:0 0 12px">다른 사람의 백업 파일이면 미리 알려 드려요</p>'))
scr('Backup.dc.html', '백업', BK, toggles(2)); boards.append(('Backup', '백업·구글 드라이브·복원'))

# 12 AI settings
AI = (head('AI 설정') +
  '<p class="s" style="margin:0 4px;font-size:14px;line-height:20px">카드 혜택 찾기, 영수증 읽기, 분류 추천에 AI를 써요. 내 키로 쓰니 비용은 무료 한도 안에서 들어요.</p>'
  + sec('기본 AI', srow('Gemini', '키 연결됨 · 오늘 12회 사용', badge('사용 중')) + srow('모델', '', '<span class="s" style="margin-right:4px">자동 선택</span>' + CHEV))
  + sec('예비 AI', trow(0, '한도가 차면 예비 AI로', '글자만 보내요. 사진은 보내지 않아요') + srow('Groq', '키 연결됨', badge('준비됨')) + srow('OpenRouter', '선택', '<span class="btn2" style="height:36px;font-size:13px">연결</span>'))
  + sec('영수증 글자 읽기', srow('구글 비전', '키 연결됨 · 이번 달 41/1,000회', badge('사용 중')) + srow('키 만드는 방법', '처음이면 단계별로 알려 드려요'))
  + sec('', '<div class="row"><span class="tx"><span class="t">AI 연결 점검</span><span class="s">모든 키를 한 번에 확인해요</span></span><button class="btn2 press" style="height:40px">점검</button></div>'))
scr('AiSettings.dc.html', 'AI 설정', AI, toggles(1)); boards.append(('AiSettings', 'AI 설정 (기본·예비·비전)'))

# 13 Rules
RL = (head('분류 규칙', 'More.dc.html', '<button class="ib" aria-label="규칙 추가">' + svg(P['plus']) + '</button>') +
  '<section class="card" style="padding:16px 20px;background:var(--tint)"><b style="font-weight:600;color:var(--brandT)">추천 규칙 2개</b><p class="s" style="margin:4px 0 12px;color:var(--t2)">자주 직접 고친 가게예요</p>'
  + ''.join('<div class="row" style="min-height:48px"><span class="tx"><span class="t">%s → %s</span><span class="s">%s</span></span><button class="btn2 press" style="height:36px;font-size:13px;background:var(--surf)">추가</button></div>' % (a, b, c) for a, b, c in [('다이소', '생활', '4번 고쳤어요'), ('카카오T', '교통', '3번 고쳤어요')]) + '</section>'
  + sec('내 규칙 12개', ''.join('<div class="row">%s<span class="tx"><span class="t">%s</span><span class="s">%s</span></span>%s</div>' % (av(c), k, '→ ' + c + ' · ' + n, CHEV) for k, c, n in [
      ('이마트, 홈플러스, 롯데마트', '장보기', '이번 달 9건'), ('스타벅스, 투썸, 메가커피', '카페·간식', '이번 달 7건'), ('GS25, CU, 세븐일레븐', '카페·간식', '이번 달 6건'), ('카카오T, 티머니', '교통', '이번 달 11건')])))
scr('Rules.dc.html', '분류 규칙', RL); boards.append(('Rules', '분류 규칙 (추천 규칙)'))

# 14 Feature check
FC = (head('기능 점검') +
  '<section class="card"><div class="cap">3.4.0에서 확인할 것</div><div style="font-size:20px;font-weight:700;margin-top:2px">6개 중 2개 확인했어요</div><div class="bar" style="margin-top:12px"><i style="width:33%"></i></div></section>'
  + sec('', ''.join('<div class="row" style="min-height:64px"><span class="tx"><span class="t">%s</span><span class="s">%s</span></span>%s</div>' % (a, b, c) for a, b, c in [
      ('새 탭 구조', '홈·가계부·분석·가족·전체', badge('✓ 잘 돼요')), ('살림 점수 근거 보기', '홈 게이지를 눌러 보세요', badge('✓ 잘 돼요')),
      ('가계부 밀어서 삭제', '행을 왼쪽으로 밀어 보세요', '<button class="btn2 press" style="height:36px;font-size:13px">해 보기</button>'), ('카테고리 4건 연속 정리', '', '<button class="btn2 press" style="height:36px;font-size:13px">해 보기</button>'),
      ('월간 결산', '테스트 데이터로 볼 수 있어요', '<button class="btn2 press" style="height:36px;font-size:13px">해 보기</button>'), ('알림 아이콘', '테스트 알림을 보내요', badge('⚠ 이상해요', 'warn'))]))
  + '<button class="chip" style="width:100%;justify-content:center">테스트 데이터 모두 지우기</button>')
scr('FeatureCheck.dc.html', '기능 점검', FC); boards.append(('FeatureCheck', '기능 점검'))

# 15 Problem report + release notes
PR = (head('문제 보고 · 앱 정보') +
  '<section class="card"><h2 class="h2">무엇이 안 되나요?</h2><div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:12px"><button class="chip on">자동 기록</button><button class="chip">카드사 가져오기</button><button class="chip">백업</button><button class="chip">기타</button></div>'
  '<label for="pr" class="cap" style="display:block;margin-top:16px">자세히 (선택)</label><textarea id="pr" rows="3" style="width:100%;margin-top:6px;border:1px solid var(--line);border-radius:12px;padding:12px;font:inherit;resize:none">신한카드 결제가 기록이 안 돼요</textarea>'
  '<div class="row" style="min-height:48px"><span class="tx"><span class="t">진단 기록 함께 보내기</span><span class="s">금액·가게 이름은 지우고 보내요</span></span>' + tsw(0) + '</div><button class="btn press" style="margin-top:8px">보내기</button></section>'
  '<section class="card" style="padding:8px 20px"><div style="display:flex;justify-content:space-between;align-items:center;min-height:48px"><h2 class="h2">업데이트 내역</h2><span class="cap">현재 3.4.0</span></div>'
  + ''.join('<div style="padding:12px 0;border-top:1px solid var(--line2)"><div style="display:flex;justify-content:space-between"><b style="font-weight:600">%s</b><span class="cap">%s</span></div><div class="s" style="margin-top:4px;white-space:pre-line">%s</div></div>' % (a, b, c) for a, b, c in [
      ('3.4.0', '12월', '새 디자인 · 분석 탭 · 살림 점수\n밀어서 삭제와 되돌리기'), ('3.2.3', '11월 29일', 'BC 카드별 가져오기 · 혜택 공식 확인'), ('3.2.2', '11월 26일', '영수증 자동 인식 · 예산 이월')]) + '</section>')
scr('Report.dc.html', '문제 보고', PR, toggles(1)); boards.append(('Report', '문제 보고·업데이트 내역'))

# 16 Lock screen
keys = ['1', '2', '3', '4', '5', '6', '7', '8', '9', 'fp', '0', '⌫']
def lkey(i, k):
    lab = svg('<path d="M12 11v4M8 7a6 6 0 0 1 10 4v1M6 11a6 6 0 0 1 1-3M7 15c0-2 1-4 1-4M16 13c0 3-1 5-2 7M10 20c1-2 2-4 2-7"/>', 28, 1.8) if k == 'fp' else k
    return '<button onclick="{{ k%d }}" aria-label="%s" class="press" style="height:64px;border:0;background:transparent;font-size:28px;font-weight:500;color:var(--t1);cursor:pointer;border-radius:32px;display:flex;align-items:center;justify-content:center">%s</button>' % (i, '지문' if k == 'fp' else ('지우기' if k == '⌫' else k), lab)
LOCK = ('<div class="body full" style="padding:0;gap:0;background:var(--bg);align-items:center;text-align:center">'
  '<div style="margin-top:96px;width:72px;height:72px;border-radius:20px;overflow:hidden;background:linear-gradient(#3D8BFF,#0057E6);display:flex;align-items:center;justify-content:center">' + svg('<path d="M5 10c3-3.5 6-3.5 7 0s4 3.5 7 0M5 15c3 3.5 6 3.5 7 0s4-3.5 7 0"/>', 44, 2.2, '#FFF') + '</div>'
  '<h1 style="margin:24px 0 8px;font-size:20px;font-weight:700">{{ msg }}</h1><p class="s" style="margin:0">{{ sub }}</p>'
  '<div style="display:flex;gap:16px;margin-top:28px">{{ dots }}</div>'
  '<div style="position:absolute;left:32px;right:32px;bottom:40px;display:grid;grid-template-columns:repeat(3,1fr);gap:8px">' + ''.join(lkey(i, k) for i, k in enumerate(keys)) + '</div></div>')
LOCK = LOCK.replace('{{ dots }}', '<sc-for list="{{ dots }}" as="d" hint-placeholder-count="6"><span style="width:14px;height:14px;border-radius:7px;background:{{ d.bg }};transition:background .15s"></span></sc-for>')
LOCK_JS = '''state = { n: 0, fp: false };
  renderVals() { const s = this.state, keys = ['1','2','3','4','5','6','7','8','9','fp','0','<'], v = {};
    keys.forEach((k, i) => v['k' + i] = () => { if (k === 'fp') this.setState({ fp: true, n: 6 }); else if (k === '<') this.setState({ n: Math.max(0, s.n - 1) }); else this.setState({ n: Math.min(6, s.n + 1) }); });
    v.dots = [0,1,2,3,4,5].map(i => ({ bg: i < s.n ? 'var(--brand)' : 'var(--line)' }));
    v.msg = s.n >= 6 ? '열렸어요' : '비밀번호를 눌러 주세요'; v.sub = s.fp ? '지문으로 열었어요' : '지문을 대도 열려요';
    return v; }'''
page('Lock.dc.html', '잠금 화면', LOCK, LOCK_JS, 'white'); boards.append(('Lock', '잠금 화면 (지문)'))

# 17 Widgets on home screen
WG = ('<div style="position:absolute;inset:0;background:linear-gradient(160deg,#4A6A92,#22344F);padding:24px 16px;display:flex;flex-direction:column;gap:16px">'
  '<div style="color:#FFF;font-size:13px;opacity:.8">휴대폰 홈 화면 위젯</div>'
  '<div style="display:grid;grid-template-columns:1fr 1fr;gap:16px">'
  '<div style="background:var(--surf);border-radius:24px;padding:16px;aspect-ratio:1"><div class="cap">11월 쓴 돈</div><div class="num" style="font-size:22px;font-weight:700;margin-top:2px">128만원</div><div class="bar" style="margin-top:12px"><i style="width:64%"></i></div><div class="cap" style="margin-top:8px">하루 7만 1천원</div><div style="margin-top:12px;display:flex;justify-content:flex-end"><span class="av" style="width:36px;height:36px;border-radius:18px;background:var(--brand);color:#FFF">' + svg(P['plus'], 20, 2.2) + '</span></div></div>'
  '<div style="background:var(--surf);border-radius:24px;padding:16px;aspect-ratio:1;display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center"><svg width="100" height="60" viewBox="0 0 120 72" aria-hidden="true"><path d="M12 64a48 48 0 0 1 96 0" fill="none" stroke="var(--line)" stroke-width="10" stroke-linecap="round"/><path d="M12 64a48 48 0 0 1 96 0" fill="none" stroke="var(--brand)" stroke-width="10" stroke-linecap="round" stroke-dasharray="122 400"/></svg><div style="font-size:22px;font-weight:700;margin-top:-20px">81점</div><div class="cap">살림 점수</div></div></div>'
  '<div style="background:var(--surf);border-radius:24px;padding:16px 20px"><div style="display:flex;justify-content:space-between;align-items:center"><b style="font-weight:600">오늘</b><span class="cap num">−15,060원</span></div>'
  + ''.join('<div class="row" style="min-height:44px">%s<span class="tx"><span class="t" style="font-size:14px">%s</span></span><b class="num" style="font-weight:600;font-size:14px">%s</b></div>' % (av(c, 32, 16), a, m) for c, a, m in [('장보기', '이마트 · 우유 외 2건', '−9,460원'), ('카페·간식', '스타벅스', '−5,600원')]) +
  '<div style="display:flex;gap:8px;margin-top:8px"><span class="btn2" style="flex:1;height:40px">+ 기록</span><span class="btn2" style="flex:1;height:40px;background:var(--sunk);color:var(--t2)">영수증</span></div></div>'
  '<div style="display:flex;gap:16px;align-items:center;background:var(--surf);border-radius:999px;padding:8px 8px 8px 20px"><span class="tx"><span class="t" style="font-size:14px">받을 돈 51,000원</span></span><span class="btn2" style="height:40px;border-radius:999px">보기</span></div>'
  '<p style="color:#FFF;opacity:.8;font-size:12px;margin:0">2×2 지출 · 2×2 점수 · 4×2 오늘 내역 · 4×1 받을 돈</p></div>')
page('Widgets.dc.html', '위젯', WG); boards.append(('Widgets', '위젯 4종'))

# 18 Yearly + tax
months = [171, 188, 205, 179, 166, 190, 188, 205, 179, 187, 128, 0]
YR = (head('2026년 결산', 'Analysis.dc.html') +
  '<div class="segw" style="background:var(--line)"><button class="seg {{ y0 }}" onclick="{{ z0 }}">연간 결산</button><button class="seg {{ y1 }}" onclick="{{ z1 }}">연말정산 미리보기</button></div>'
  '<div style="display:{{ w0 }};flex-direction:column;gap:12px">'
  '<section class="card"><div class="cap">올해 쓴 돈 (11월까지)</div><div>' + amt('19,860,000', 28, 20) + '</div><div class="s">한 달 평균 181만원 · 작년보다 −4%</div>'
  '<svg width="318" height="120" viewBox="0 0 318 120" role="img" aria-label="월별 지출 막대, 8월이 205만원으로 가장 많았어요" style="margin-top:16px">' + ''.join(
      '<rect x="%d" y="%d" width="18" height="%d" rx="4" fill="%s"/><text x="%d" y="116" font-size="10" fill="var(--t3)" text-anchor="middle">%d</text>' % (6 + i * 26, 100 - v // 2.4, v // 2.4, 'var(--brand)' if v == 205 else ('var(--line2)' if v == 0 else 'var(--line)'), 15 + i * 26, i + 1) for i, v in enumerate(months)) + '</svg></section>'
  + sec('올해의 기록', ''.join('<div class="row"><span class="tx"><span class="t">%s</span><span class="s">%s</span></span><b class="num" style="font-weight:600">%s</b></div>' % (a, b, c) for a, b, c in [
      ('가장 많이 쓴 곳', '장보기', '460만원'), ('가장 많이 간 가게', '이마트', '98번'), ('무지출 데이', '1년 중', '74일'), ('지킨 예산', '11달 중', '8달')])) + '</div>'
  '<div style="display:{{ w1 }};flex-direction:column;gap:12px">'
  '<section class="card"><div class="cap">카드 공제 예상 (참고용)</div><div>' + amt('1,240,000', 28, 20) + '</div><div class="s">총급여 25% 넘게 쓴 금액부터 공제돼요</div>'
  '<div class="bar" style="margin-top:12px;height:8px"><i style="height:8px;width:78%"></i></div><div class="cap num" style="margin-top:8px">공제 한도 300만원 중 41%</div></section>'
  + sec('결제 수단별', ''.join('<div class="row"><span class="tx"><span class="t">%s</span><span class="s">공제율 %s</span></span><b class="num" style="font-weight:600">%s</b></div>' % (a, b, c) for a, b, c in [
      ('신용카드', '15%', '14,200,000원'), ('체크·현금영수증', '30%', '3,860,000원'), ('전통시장·대중교통', '40~80%', '1,180,000원')]))
  + '<section class="card" style="background:var(--tint)"><b style="font-weight:600;color:var(--brandT)">12월에는 체크카드가 유리해요</b><p class="s" style="margin:4px 0 0;color:var(--t2)">신용카드로 25%를 이미 넘었어요. 남은 한 달은 공제율이 높은 체크카드로 쓰면 좋아요. 정확한 금액은 국세청 간소화 자료로 확인하세요.</p></section>'
  '<button class="chip" style="width:100%;justify-content:center">국세청 금액 직접 입력해서 맞추기</button></div>')
YR_JS = '''state = { t: 0 };
  renderVals() { const t = this.state.t, v = {};
    for (let i = 0; i < 2; i++) { v['y' + i] = t === i ? 'on' : ''; v['z' + i] = () => this.setState({ t: i }); v['w' + i] = t === i ? 'flex' : 'none'; }
    return v; }'''
scr('Yearly.dc.html', '연간 결산', YR, YR_JS); boards.append(('Yearly', '연간 결산·연말정산 미리보기'))

# canvas: two new rows starting y = 2008 after existing row-3 boards (Icons x0, CharLab x470)
c = json.load(open(OUT + 'canvas.json'))
used = {(b['x'], b['y']) for b in c['boards'].values()}
slots = [(x, y) for y in (2008, 3012, 4016) for x in range(0, 8 * 470, 470) if (x, y) not in used]
for (n, t), (x, y) in zip(boards, slots):
    key = n + '.dc.html'
    c['boards'][key] = {'x': x, 'y': y, 'w': 390, 'h': 844, 'title': t, 'is_interactive': True}
    if key not in c['order']:
        c['order'].append(key)
c['notes']['t2'] = {'x': 940, 'y': 1780, 'text': '나머지 화면 18개 — 기능은 그대로, 같은 디자인 기준', 'kind': 'title1', 'maxW': 2800}
json.dump(c, open(OUT + 'canvas.json', 'w'), ensure_ascii=False)
print('ok', len(boards), [b[0] for b in boards])

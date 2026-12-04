# -*- coding: utf-8 -*-
exec(open('/tmp/claude-0/-home-user-sedan/693bc327-4deb-5ef3-93e4-b89ea3a608d5/scratchpad/v3/screens2.py').read().split("boards = []")[0])
import json, shutil
AF = '/tmp/claude-0/-home-user-sedan/693bc327-4deb-5ef3-93e4-b89ea3a608d5/scratchpad/artifact-files/03609987-e998-4dd5-8b51-4a018ed74e84/project/'
R = [(':root{--brand:#0064FF;--brandT:#0050CC;--tint:#E8F3FF;--t1:#191F28;--t2:#4E5968;--t3:#5B6572;', ':root{--brand:#0064FF;--brandT:#0050CC;--tint:#E8F3FF;--t1:#191F28;--t2:#333D4B;--t3:#4E5968;'),
     ('font-size:15px;line-height:22px;letter-spacing:-.2px}', 'font-size:16px;line-height:24px;letter-spacing:0;word-break:keep-all;-webkit-font-smoothing:antialiased}'),
     ('.h2{margin:0;font-size:17px;line-height:24px;font-weight:600}', '.h2{margin:0;font-size:18px;line-height:26px;font-weight:700}'),
     ('.cap{font-size:13px;line-height:18px;color:var(--t3)}', '.cap{font-size:14px;line-height:20px;color:var(--t3)}'),
     ('.t{display:block;font-size:15px;font-weight:500}', '.t{display:block;font-size:16px;line-height:24px;font-weight:500}'),
     ('.s{display:block;font-size:13px;line-height:18px;color:var(--t3)}', '.s{display:block;font-size:14px;line-height:20px;color:var(--t3)}'),
     ('font-size:11px;line-height:14px;font-weight:500;color:#6B7684}', 'font-size:12px;line-height:16px;font-weight:500;color:#4E5968}')]
def finish(name):
    s = open(OUT + name).read()
    for a, b in R: s = s.replace(a, b)
    open(AF + name, 'w').write(s)

# Subscriptions
subs = [('넷플릭스', '매달 18일 · 신한카드', '13,500원', '카페·간식', '티빙과 비슷해요'), ('티빙', '매달 3일 · 우리카드', '9,500원', '카페·간식', ''), ('통신비 (SKT)', '매달 25일 · 자동이체', '55,000원', '생활', ''),
        ('쿠팡 와우', '매달 7일 · 신한카드', '7,890원', '쇼핑', ''), ('헬스장', '매달 1일 · 우리카드', '69,000원', '생활', '지난달 4번 갔어요'), ('관리비', '매달 25일 · 자동이체', '238,000원', '생활', '')]
SUB = (head('정기 결제') +
  '<section class="card"><div class="cap">매달 나가는 돈</div><div>' + amt('392,890', 28, 20) + '</div><div class="s">6건 · 다음 결제 12월 1일 헬스장 69,000원</div></section>'
  '<section class="card" style="background:#FFF4DB"><b style="color:#8A5300">살펴볼 만한 것 2개</b><p class="s" style="margin:4px 0 0;color:var(--t2)">넷플릭스·티빙이 비슷해요 · 헬스장은 지난달 4번 이용 (1번에 17,250원)</p></section>'
  + sec('목록 (결제일 순)', ''.join('<div class="row">%s<span class="tx"><span class="t">%s</span><span class="s">%s%s</span></span><b class="num" style="font-weight:600">%s</b></div>' % (
      av(c), n, d, (' · <b style="color:#8A5300">%s</b>' % w) if w else '', m) for n, d, m, c, w in subs))
  + '<p class="s" style="margin:0 4px">같은 가게에 비슷한 금액이 3달 넘게 나가면 자동으로 찾아 드려요. 해지는 각 서비스에서 해 주세요.</p>')
scr('Subscriptions.dc.html', '정기 결제', SUB); finish('Subscriptions.dc.html')

# Notification settings
NT = (head('알림') +
  sec('결제', trow(0, '결제 기록 알림', '기록할 때마다 · 카테고리 바로 바꾸기 버튼') + trow(1, '결제 취소·환불 알림'))
  + sec('예산·점수', trow(2, '예산 80% 알림', '하루에 쓸 수 있는 금액으로') + trow(3, '살림 점수 알림', '매일 아침 6시 · 바꾸기'))
  + sec('카드', trow(4, '실적 부족 알림', '마감 5일 전') + trow(5, '결제일 알림', '3일 전'))
  + sec('사람', trow(6, '받을 돈 알림', '7일 지나면 한 번') + trow(7, '경조사 알림', '하루 전'))
  + sec('조용한 시간', '<div class="row"><span class="tx"><span class="t">밤 10시 ~ 아침 8시</span><span class="s">이 시간엔 결제 기록 알림만 와요</span></span>' + CHEV + '</div>')
  + '<p class="s" style="margin:0 4px">알림 기록은 30일 동안 홈의 알림함에 남아요.</p>')
scr('NotifySettings.dc.html', '알림 설정', NT, toggles(8)); finish('NotifySettings.dc.html')

# Display settings
DP = (head('화면 · 간단 모드') +
  '<section class="card"><h2 class="h2">테마</h2><div class="segw" style="margin-top:12px"><button class="seg on">시스템</button><button class="seg">밝게</button><button class="seg">어둡게</button></div></section>'
  '<section class="card"><h2 class="h2">글자 크기</h2><div style="display:flex;align-items:center;gap:12px;margin-top:12px"><span style="font-size:14px">가</span><div class="bar" style="flex:1;height:6px"><i style="width:50%"></i></div><span style="font-size:22px;font-weight:700">가</span></div><p class="s" style="margin:8px 0 0">휴대폰 설정을 따라요</p></section>'
  + sec('홈에 보일 것', trow(0, '살림 점수') + trow(1, '이번 주 이야기') + trow(2, '최근 내역'))
  + sec('간단 모드', '<div class="row"><span class="tx"><span class="t">간단 모드</span><span class="s">큰 글자 · 이번 달 쓴 돈과 기록하기만 보여요</span></span>' + tsw(3) + '</div>')
  + sec('금액 표시', '<div class="row"><span class="tx"><span class="t">홈에서 금액 가리기</span><span class="s">누르면 잠깐 보여요</span></span>' + tsw(4) + '</div>'))
scr('Display.dc.html', '화면 설정', DP, toggles(5).replace('[true,true,true,true,true]', '[true,true,true,false,false]')); finish('Display.dc.html')
print('ok')

# -*- coding: utf-8 -*-
exec(open('/tmp/claude-0/-home-user-sedan/693bc327-4deb-5ef3-93e4-b89ea3a608d5/scratchpad/v3/more_screens.py').read().split("# Subscriptions")[0])
def it(n, d, r, href='AccountDetail.dc.html'):
    return '<a class="row press" href="%s"><span class="tx"><span class="t">%s</span><span class="s">%s</span></span><b class="num" style="font-weight:600">%s</b>%s</a>' % (href, n, d, r, CHEV)
B = (head('계좌 · 카드', 'More.dc.html') +
  '<section class="card"><div class="cap">연결된 계좌·카드</div><div style="font-size:22px;font-weight:700">7개</div><div class="s">카드 4 · 계좌 2 · 페이 1 · 모두 자동 기록 중</div></section>'
  + sec('카드', it('신한 Deep Dream', '실적 42만 / 30만 ✓ · 결제일 14일', '412,300원') + it('우리 카드의정석', '실적 18만 / 30만 · 12만원 남음', '186,000원') + it('현대 M', '이번 달 사용 없음', '0원') + it('KB 국민 체크', '체크카드', '74,500원'))
  + sec('계좌', it('카카오뱅크 입출금', '월급 통장', '2,384,000원') + it('토스뱅크 모으기', '비상금', '1,200,000원'))
  + sec('페이', it('네이버페이', '충전 잔액', '18,200원'))
  + '<button class="btn2 press" style="width:100%">계좌·카드 추가하기</button>'
  + '<p class="s" style="margin:0 4px">카드나 계좌를 누르면 실적·혜택·결제일을 자세히 볼 수 있어요. 숨기고 싶은 건 길게 눌러 숨겨요.</p>')
scr('Accounts.dc.html', '계좌·카드 목록', B); finish('Accounts.dc.html')
print('ok')

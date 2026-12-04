# -*- coding: utf-8 -*-
exec(open('/tmp/claude-0/-home-user-sedan/693bc327-4deb-5ef3-93e4-b89ea3a608d5/scratchpad/v3/screens2.py').read().split("boards = []")[0])
OUT2 = '/tmp/claude-0/-home-user-sedan/693bc327-4deb-5ef3-93e4-b89ea3a608d5/scratchpad/artifact-files/03609987-e998-4dd5-8b51-4a018ed74e84/project/'
T = [  # name, how, progress(0-100), state, reward, icon
 ('알뜰 장보기왕', '장보기를 3개월 평균보다 10% 적게 쓰기', 100, 'got', '홈 위젯 "장보기 절약" 스타일', 'cart'),
 ('기록 장인', '30일 동안 매일 가계부 확인', 40, 'go', '앱 아이콘 2종 해금', 'check'),
 ('예산 지킴이', '예산을 3달 연속 지키기', 66, 'go', '홈 테마 색 4종 해금', 'shield'),
 ('정리왕', '분류 안 된 내역 0건으로 한 달 마치기', 100, 'got', '월간 리포트 PDF 내보내기', 'tag'),
 ('정산 깔끔이', '받을 돈을 7일 안에 다 받기 5번', 20, 'go', '받을 돈 자동 독촉 문구 템플릿', 'up'),
 ('카드 고수', '카드 실적을 3달 연속 채우기', 33, 'go', '카드 혜택 알림을 하루 먼저 받기', 'card'),
 ('무지출 챌린저', '한 달에 무지출 데이 8일', 0, 'lock', '달력 "무지출 스탬프" 꾸미기', 'sparkle'),
 ('알뜰 1년', '12달 중 10달 예산 지키기', 0, 'lock', '연간 결산 특별판 + 모든 테마', 'heart'),
]
def item(n, how, p, st, rew, ic):
    col = {'got': ('var(--okT)', 'var(--ok)'), 'go': ('var(--tint)', 'var(--brand)'), 'lock': ('var(--sunk)', 'var(--dis)')}[st]
    badge_ = {'got': badge('획득', 'ok'), 'go': badge('%d%%' % p, 'blue'), 'lock': badge('잠김', 'gray')}[st]
    return ('<div style="padding:14px 0;border-top:1px solid var(--line2)"><div style="display:flex;gap:12px;align-items:center">'
            '<span class="av" style="background:%s;color:%s">%s</span><span class="tx"><b style="display:block">%s</b><span class="s">%s</span></span>%s</div>'
            '%s<div class="s" style="margin:6px 0 0 52px;color:var(--t2)">보상 · %s</div></div>') % (
        col[0], col[1], svg(P[ic], 20, 1.8), n, how, badge_,
        ('<div class="bar" style="margin:8px 0 0 52px"><i style="width:%d%%"></i></div>' % p) if st == 'go' else '', rew)
BODY = (head('칭호 도감', 'More.dc.html') +
  '<section class="card"><div class="cap">지금 내 칭호</div><div style="font-size:20px;font-weight:700;margin-top:2px">알뜰 장보기왕</div>'
  '<div style="display:flex;gap:16px;margin-top:12px" class="num"><span><b style="font-size:20px">2</b><span class="cap"> / 8 획득</span></span><span><b style="font-size:20px">4</b><span class="cap"> 진행 중</span></span></div>'
  '<div class="bar" style="margin-top:12px;height:8px"><i style="height:8px;width:25%"></i></div>'
  '<p class="s" style="margin:10px 0 0">다음 칭호까지: 예산 지킴이 · 이번 달만 지키면 돼요</p></section>'
  '<section class="card" style="padding:8px 20px"><h2 class="h2" style="margin:12px 0 4px">모든 칭호</h2>' + ''.join(item(*t) for t in T) + '</section>'
  '<section class="card" style="background:var(--tint)"><b style="color:var(--brandT)">칭호 혜택은 이렇게 써요</b><p class="s" style="margin:4px 0 0;color:var(--t2)">앱 안에서 쓰는 꾸미기와 편의 기능이에요. 돈이나 포인트는 주지 않아요. 대표 칭호는 하나만 고를 수 있고, 가족에게도 보여요.</p></section>')
page('Titles.dc.html', '칭호 도감', '<div class="body full" style="padding:0 16px 32px">' + BODY + '</div>', 'renderVals() { return {}; }')
import shutil; shutil.copy(OUT + 'Titles.dc.html', OUT2 + 'Titles.dc.html')
print('ok')

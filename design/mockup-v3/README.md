# 머니플로우 시안 v3 (Design 캔버스 백업)

- `project/` : 캔버스 "머니플로우 시안"의 화면 파일(`*.dc.html`)과 배치(`canvas.json`) 원본.
- `source/` : 화면 파일을 만드는 파이썬 스크립트. `python3 source/build.py`, `python3 source/iconlab.py` (출력 경로는 스크립트 안 `OUT`).
- 기준 문서: `docs/ui-design-brief.md`, `docs/ui-review-2026-11.md`.

주의
- `.dc.html`은 Design 캔버스 런타임(`support.js`)에서 동작한다. 브라우저로 바로 열면 `{{ }}` 자리가 채워지지 않는다.
- Pretendard 글꼴과 비교용 다른 앱 아이콘은 캔버스 자산(`/_blob/...`)으로만 올려 두었고 저장소에는 넣지 않았다(아이콘은 각 회사 상표).

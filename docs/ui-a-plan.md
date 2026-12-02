# UI-A (3.4.0) 구현 계획 — 시안 v3 → 앱

시안: Design 캔버스 "머니플로우 시안" v122 (2026-12-02 최종 승인). 남은 일·결정 기록: `docs/ui-backlog-2026-12.md`.
원칙: 기능과 화면별 동작은 그대로, 위치·모양만 시안대로. 단계마다 빌드 + 단위 테스트 통과 후 커밋.

| 단계 | 범위 | 시안 화면 | 상태 |
|---|---|---|---|
| A1 | 기반: 탭 5개(홈·가계부·분석·가족·전체), 예산은 탭 → 화면(뒤로), 글자 최소 14sp, 다크 색(바탕 #0E1116·카드 #1F242D·선 #3A414D), 공통 부품 `ui/common/DesignKit.kt` | 전체 | 완료 |
| A2 | 홈: 첫 숫자 28+원 20, 예산 줄 → 예산, 살림 점수 새 구성(35·25·15·15·10, 앱 사용 삭제), 점수 근거 시트, 오늘 챙길 것 7일, 이번 주 한 줄, 처음 쓰는 사람 홈 | Main, ScoreSheet, MainNew | 완료 — 점수는 `domain/HouseholdScore.kt`(순수 함수·테스트), 비상금 통장 고르기·점수 숨기기는 설정에 저장 |
| A3 | 가계부·내역: 요약 한 줄 접기, 목록/달력 아이콘, 줄 64dp, 내역 상세 개별 분류, 내역 추가(종류별 칸, 누구 돈/무슨 거래, 결제 수단 줄, 더치페이 사람, 영수증 채움) | Ledger, TxDetail, Add, Sheet, Filter | |
| A4 | 분석·연간·월간 결산: 결론 한 줄, 6개월 → 연간 링크, 빨강은 예산 넘음만 | Analysis, Yearly, Recap | |
| A5 | 가족·가족 공유·전체: 보는 범위 한 곳, 초대 한 곳, 내보내기·나가기, 부부 홈 기준, 전체 탭 정리, 휴지통, 개인정보 처리방침 | Family, FamilyShare, More | |
| A6 | 시작하기·자동 기록 시작하기(전부 꺼짐)·가져오기 흐름·성공·빈 화면·잠금·위젯 기본형 | Onboarding, CaptureStart, AutoCapture, CardImport, FileImport, ImportPreview, Success, Empty, Lock, Widgets | |
| A7 | 설정 화면들 스위치 줄 전체·용어 통일·백업 복원 미리보기·문제 보고 상태·칭호 18개, 접근성 점검, 3.4.0 출시 노트 | Security, Backup, Report, AiSettings, NotifySettings, Display, Titles 등 | |

보류: 분석 주제 카드(O5), 로고·캐릭터(O10). 글꼴 Pretendard는 앱에 넣을지 확인 필요(지금은 시스템 글꼴).

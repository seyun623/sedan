# 11. Android 성능·자원 수명 검토

검토 대상은 `/tmp/moneyflow-review-3efef2f`의 앱 소스이며, 요청에서 지정한 SHA는 `3efef2f1281b76c63013e743b278b67e956758ba`이다. 이 디렉터리는 `.git`이 없는 소스 스냅샷이므로 SHA를 현장에서 재검증하지는 못했다. 앱·테스트는 수정하지 않았다.

아래 3건은 **정적 코드 경로에서 확인한 위험**이다. 기기 실행, Perfetto, 쿼리 로그, 프레임 시간, 힙 사용량을 실측한 결과는 없으며 지연 시간이나 ANR 발생을 단정하지 않는다. P2는 해당 작업량에서 사용자에게 의미 있는 성능 저하를 줄 수 있어 개선·측정이 필요한 수준이다. 백업의 무제한 readBytes/gzip 메모리 문제는 별도 담당 보고서와 중복하지 않았다.

## PERF-01 — P2: 홈 한 화면에서 전체 거래 Flow를 여러 번 독립 수집한다

- **근거:** [HomeViewModel.kt:92](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/ui/home/HomeViewModel.kt#L92)는 `ledger.transactions`, `cards.statuses`, `cards.guide`를 함께 수집한다. [LedgerRepository.kt:41](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/LedgerRepository.kt#L41)는 DAO Flow를 그대로 노출한다. [CardRepository.kt:37](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/CardRepository.kt#L37)의 `transactions`, `statuses`, `guide`에도 `shareIn/stateIn`이 없다. `guide`는 `statuses`와 `transactions`를 다시 수집한다. 따라서 홈 구독 그래프에는 전체 거래 조회로 연결되는 독립 수집 경로가 최소 4개 생긴다: 홈 직접 1개, 홈 statuses 1개, guide 내부 statuses 1개, guide 내부 transactions 1개. [Daos.kt:57](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/local/Daos.kt#L57)는 기간 제한 없는 `SELECT * FROM transactions ORDER BY timestamp DESC, id DESC`다.
- **작업량·영향:** 거래가 수만~수십만 건으로 누적된 사용자가 홈을 열거나 거래를 추가하는 경우. Room의 cold Flow를 재수집할 때마다 전체 행을 다시 매핑하는 비용과 목록 메모리가 중복된다. 카드 실적 계산도 direct statuses와 guide 쪽에서 반복된다. 카드가 없어 guide 결과가 비어도 combine 입력 구독은 이미 존재한다. 홈의 `flowOn(Default)`는 Main 차단을 줄이지만 DB I/O·객체 할당·CPU 중복을 제거하지 않는다. 결과 전달 지연, GC 압력, 배터리 비용이 위험이다. 정확한 SQL 실행 횟수는 Room의 invalidation 병합과 취소 시점에 따라 달라지므로 위 숫자는 런타임 측정치가 아닌 구독 경로 수다.
- **개선:** 카드 상태와 가이드를 한 계산 흐름에서 생성하거나 애플리케이션 수명의 명시적 scope와 `WhileSubscribed` 정책으로 공유한다. 전체 이력의 영구 캐시만 추가하기보다는 카드 실적·가이드에 필요한 기간을 DB에서 제한하고 홈 월 합계·최근 10개는 집계/제한 쿼리로 분리한다.
- **측정 계획:** 테스트 빌드의 Room QueryCallback으로 홈 첫 진입 및 단건 저장 전후 전체 SELECT 횟수를 기록한다. 동일한 1천/1만/10만 건 데이터로 allocation recording, GC, 홈 데이터 준비 시간을 비교하고 카드 0개/여러 개를 나누어 측정한다. 개인정보가 포함된 SQL 인자는 수집하지 않는다.

## PERF-02 — P2: 카드 명세서 미리보기가 행마다 DB를 조회하고 기존 거래를 선형 탐색한다

- **근거:** [CardImportRepository.kt:76](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/CardImportRepository.kt#L76)는 기존 거래를 한 번 불러온 뒤 각 입력 행에서 `existing.firstOrNull`을 수행한다(89행). 각 행의 분류 함수는 [같은 파일 102행](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/CardImportRepository.kt#L102)에서 동일한 전체 분류 규칙을 `getAll()`로 재조회하고, 규칙에 맞지 않으면 `lastCategoryFor`까지 조회한다. 기존 첫 할부 거래마다 `ledger.installmentGroup` 조회도 추가된다(83행). [CardImportViewModels.kt:478](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/ui/cardimport/CardImportViewModels.kt#L478) 등은 `viewModelScope` 경로에서 이 함수를 호출한다. Room suspend 쿼리 자체는 백그라운드에서 실행되지만 반환 후 `firstOrNull` 등의 Kotlin 연산은 호출 컨텍스트에서 이어진다.
- **작업량·영향:** 여러 달의 파일을 가져와 입력 N건과 해당 계좌 기존 거래 M건이 모두 큰 경우. 중복 검사 최악 비용은 O(N×M)이고, 할부 부가 조회를 제외해도 규칙 조회 N회와 과거 분류 조회 최대 N회가 직렬로 추가된다. 같은 가맹점이 반복되어도 매번 조회한다. 사용자는 미리보기 대기 증가를 겪을 수 있고, 많은 기존 거래와 불일치하는 행이 반복되면 Main의 비교 루프가 입력/로딩 표시를 지연시킬 위험도 있다. 백업 파일 용량 제한 문제와는 별개의, 정상적으로 읽은 명세서의 후처리 비용이다.
- **개선:** 규칙은 검토 시작 시 한 번 읽고 가맹점·거래유형별 분류 결과를 이번 검토 범위에서 캐시한다. 기존 거래는 유형·금액 및 날짜 버킷으로 인덱싱하되 `used`에 의한 일대일 매칭과 ±1일 규칙을 보존한다. 할부 합계는 필요한 그룹을 묶어서 조회한다. 순수 비교/분류 연산은 Default로 옮긴다.
- **측정 계획:** 입력 100/1천/1만 건, 기존 거래 1천/1만 건, 중복 없음/대부분 중복, 동일 가맹점/서로 다른 가맹점 조합을 사용한다. 쿼리 수, 미리보기 준비 시간, Main thread CPU slice를 기록한다. 최적화 전후 결과 행·기본 선택·중복·취소 매칭이 같음을 함께 검증한다.

## PERF-03 — P2: 수동 영수증의 Gemini 단독 경로에서 비트맵 변환·JPEG 압축을 Main에서 수행한다

- **근거:** [TransactionFormScreen.kt:869](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/ui/transaction/TransactionFormScreen.kt#L869)의 Compose `rememberCoroutineScope().launch`가 `reading.read`를 호출한다. [ReceiptReading.kt:63](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/domain/receipt/ReceiptReading.kt#L63)의 `jpeg`는 lazy이므로 첫 접근한 컨텍스트에서 `ReceiptScanner.jpegForAi`가 실행된다. Vision 키가 있으면 69행의 Default 블록에서 초기화되지만, **Vision 키가 없고 Gemini가 설정되어 있으면** 78행의 `ai.read(jpeg, today)` 인자 평가가 호출 컨텍스트인 Main에서 일어난다. [ReceiptScanner.kt:60](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/ui/transaction/ReceiptScanner.kt#L60)는 회전 복사, 축소 비트맵 생성, 동기 `compress(JPEG)` 및 바이트 배열 복사를 한다.
- **작업량·영향:** 갤러리/카메라 사진에서 두 번의 로컬 OCR이 합계를 못 찾고 Gemini로 넘어가며 Vision 키는 없는 경우. EXIF 회전이 필요한 큰 사진이면 추가 복사도 생긴다. 디코딩과 흑백 보정에 이미 dispatcher를 지정했어도 이 분기만 UI 실행을 점유하므로 로딩 애니메이션·터치·화면 갱신이 끊길 수 있다. `loadScaled`의 power-of-two 샘플 선택은 실제 긴 변이 `maxSide`보다 클 수 있어(예: 3999px 입력은 maxSide=2000에서 sample=1), 실제 변환 작업량을 2000px 상한으로 계산해서는 안 된다. 이 사실만으로 영구 비트맵 누수나 OOM 발생을 주장하지는 않는다.
- **개선:** 필요 시 JPEG를 명시적인 `withContext(Default)`에서 한 번 생성하도록 바꾸고, AI/Vision 모두 동일한 결과를 사용한다. 회전/축소 과정의 임시 비트맵 수명을 명확히 하되 ML Kit가 사용하는 동안에는 recycle하지 않는다. 디코드 후 목표 크기보다 크면 최종 크기를 맞추어 메모리·CPU 작업량을 제한하는 방안도 검토한다.
- **측정 계획:** Vision 미설정 + Gemini 설정, 로컬 OCR 실패 조건을 고정하고 0도/90도 사진을 사용한다. Perfetto 또는 CPU profiler로 `jpegForAi`/`Bitmap.compress` 실행 스레드를 확인하고 해당 구간 프레임 지연과 allocation peak를 비교한다. 측정 때 네트워크 응답 시간과 이미지 전처리 시간을 분리한다.

## 확인했지만 별도 결함으로 단정하지 않은 항목

- 위젯 변경 감시는 `MoneyFlowApplication.kt:71`에서 행 목록 대신 invalidation을 구독하고 3초 debounce한다. `SpendingWidget.kt:133`은 월 범위만 조회하고 배치 내 위젯들에 한 번 계산한 내용을 재사용한다. 과거의 일반적인 '모든 변경마다 전체 이력 위젯 조회' 지적은 현재 코드에 적용하지 않는다.
- 카드 WebView는 세션 보존을 의도하고 `close()`에서 팝업·메인 WebView를 destroy한다(`CardWebSession.kt:135`, `CardImportViewModels.kt:124`). 숨김/백그라운드 상태에서 타이머·renderer 비용은 실제 카드 사이트와 기기에서 측정할 추가 항목이지만 정적 근거만으로 영구 누수를 선언하지 않았다.
- 홈·가계부·통계·연간 결산 계산은 현재 `flowOn(Default)`로 이동되어 있다. 전체 데이터 처리의 확장성은 PERF-01과 연관되지만 이들 계산이 전부 Main에서 수행된다는 주장은 하지 않는다.

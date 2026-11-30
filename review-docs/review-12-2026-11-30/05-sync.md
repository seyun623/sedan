# 05 · 가족 합산 및 Google Drive 동기화 검토

대상: 전달받은 SHA `3efef2f1281b76c63013e743b278b67e956758ba`의 읽기 전용 스냅샷 `/tmp/moneyflow-review-3efef2f`. 스냅샷에는 `.git`이 없어 SHA 자체의 독립 확인은 불가했다. 앱·테스트를 수정하지 않았고 실제 Drive 요청·파일 변경은 하지 않았다. 아래 5건은 코드 경로를 독립적으로 추적해 확인한 정적 검증 결과이며, 실행 재현 완료를 뜻하지 않는다.

가족 기능은 가계 공동 조회로 평가했다. 친구 간 금전 분할·정산 요구사항을 가족 기능에 적용하지 않았다. 기존 검토 R05·R12·R13은 모두 현 코드에서 유지되며, R13의 영향은 가계 조회·공동 목표로 한정한다.

## S01 · P1 · 복원 되돌리기가 데이터 소유자만 되돌리고 원격 업로드 대상은 남김 [기존 R12 유지]

- **정확한 위치:** [DriveSettingsScreen.kt:196](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/ui/settings/DriveSettingsScreen.kt#L196), [FamilySyncRepository.kt:80](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/FamilySyncRepository.kt#L80), [BackupViewModel.kt:195](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/ui/settings/BackupViewModel.kt#L195), [BackupRepository.kt:227](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/BackupRepository.kt#L227).
- **실패 시나리오:** A의 휴대폰에서 B의 가족 백업으로 Drive 복원하면 DB·installId는 B가 되고 동기화 파일도 B 이름으로 바뀐다. 이후 '복원 전 기록으로 되돌리기'는 DB·installId를 A로 되돌리지만 B의 파일명·가족 비밀번호·동기화 활성 상태는 유지한다. 사용자가 A 거래를 추가하고 자동 업로드하거나 '지금 합산'하면 B 파일에 A의 전체 백업을 쓴다. adopt 시 `familySyncMyModified`도 비우므로 B가 다시 쓰기 전에는 자동 업로드 경로에도 소유권 방어가 없다.
- **영향:** 다른 가족 구성원의 원격 백업이 잘못된 사람의 데이터로 교체된다. 일반 백업 복원과 Worker의 동시 실행에도 같은 소유권 일관성 검토가 필요하다.
- **수정:** 복원·되돌리기 동안 업로드를 중지하고, DB 소유자와 `(remoteFileId, ownerPersonId)` 바인딩을 함께 복구한다. 기존 바인딩 복구가 불가능하면 되돌리기 후 동기화를 해제한다. 프로세스 종료에도 안전한 복원 진행 상태를 둔다.
- **회귀 테스트 제안:** FakeFolder에서 A→B 복원→undo→A 거래 추가→자동/강제 합산을 각각 실행해 B 바이트가 A로 바뀌지 않는지 검사한다. DB 복원 직후·installId 갱신 직전·파일 채택 직전 Worker 실행도 제어한다.
- **검증 수준:** 복원·설정·백업 생성·업로드의 정적 상태 전이 확인. 실행 테스트 미수행.

## S02 · P1 · 동명 원격 파일을 경고만 하고 다른 사람의 최신 파일에 덮어씀 [신규]

- **정확한 위치:** [FamilySyncRepository.kt:108](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/FamilySyncRepository.kt#L108), [FamilySyncRepository.kt:110](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/FamilySyncRepository.kt#L110), [FamilySyncRepository.kt:124](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/FamilySyncRepository.kt#L124), [FamilySyncRepository.kt:134](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/FamilySyncRepository.kt#L134), [SettingsRepository.kt:580](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/SettingsRepository.kt#L580).
- **실패 시나리오:** 서로 다른 installId를 가진 가족 A·B가 같은 표시 이름을 사용해 같은 폴더에 동일 이름 파일을 각각 만든다. Drive는 동일 이름 파일을 허용한다. A가 아직 봇 업로드를 하지 않아 `lastMine == null`인 상태에서 거래를 추가하면, A는 자기 파일 ID를 보존하지 않았으므로 B가 나중에 만든 파일을 `maxByOrNull(modifiedTime)`로 선택해 A 백업으로 덮어쓴다. 중복 경고를 추가해도 업로드는 계속된다. 모든 동명 파일 ID를 `myIds`로 제외하므로 B의 정상 기록을 가족으로 읽지도 않는다.
- **영향:** 동명이인 또는 파일 복사만으로 다른 구성원의 원격 백업을 파괴하고 공동 조회에서 그 사람을 누락할 수 있다. 중복 이름 경고는 사후 안내이며 쓰기 보호가 아니다.
- **수정:** 최초 파일 선택/생성 시 실제 Drive 파일 ID와 백업 소유자 ID를 바인딩하고 이후 ID로 접근한다. ID가 확정되지 않았거나 이름 검색 결과가 여러 개면 업로드를 중지하고 대상 선택을 요구한다. 표시 이름을 소유권 증거로 사용하지 않는다.
- **회귀 테스트 제안:** 서로 다른 deviceId의 동명 파일 2개를 FakeFolder에 생성하고 A의 첫 자동/강제 업로드를 수행한다. B 파일이 바뀌지 않고 B가 구성원으로 유지되는지 확인한다. 기존 파일 삭제 후 같은 이름의 타인 파일만 남는 경우도 포함한다.
- **검증 수준:** 이름 기반 선택·null 기준값·무조건 덮어쓰기·가족 파일 제외 경로 정적 확인. 실제 Drive 재현 미수행.

## S03 · P1 · modifiedTime 확인과 업로드가 원자적이지 않아 구형 휴대폰이 최신 파일을 덮어쓸 수 있음 [신규]

- **정확한 위치:** [FamilySyncRepository.kt:106](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/FamilySyncRepository.kt#L106), [FamilySyncRepository.kt:118](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/FamilySyncRepository.kt#L118), [FamilySyncRepository.kt:124](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/FamilySyncRepository.kt#L124), [DriveClient.kt:96](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/drive/DriveClient.kt#L96).
- **실패 시나리오:** 휴대폰 이전 직후 구형 폰의 마지막 업로드와 Drive 현재 버전이 모두 v1이다. 두 폰이 동시에 v1 목록을 조회한다. 새 폰이 새 거래를 포함해 v2를 쓴 뒤 구형 폰이 백업 생성을 마치고 PATCH하면 v1에서 갈라진 구형 기록이 v3으로 올라간다. 구형 폰은 검사 시점의 v1을 자기 마지막 업로드와 비교했기 때문에 충돌을 발견하지 못한다. `Mutex`는 한 프로세스 내부만 직렬화하고 PATCH에는 원격 버전 전제조건이 없다.
- **영향:** 기존 순차 이전 테스트가 보장하는 '예전 폰은 새 폰 기록을 덮어쓰지 않는다'는 동시 실행에서 성립하지 않는다. 가족이 받는 백업에서 새 폰의 거래가 사라지며 마지막 파일의 복구 수단도 줄어든다.
- **수정:** 사용하는 Drive 엔드포인트가 지원하는 조건부 갱신 전제조건을 공식 문서·통합 시험으로 확인해 적용하고 충돌을 쓰기 실패로 처리한다. 지원이 부족하면 휴대폰별 불변 스냅샷 파일과 소유권 이전 프로토콜 등 덮어쓰기를 피하는 구조를 사용한다. 단순 재조회만 추가하면 검사와 쓰기 사이 경합은 남는다.
- **회귀 테스트 제안:** FakeTransport에 barrier를 두어 구형 폰의 목록 응답 후 PATCH를 멈춘다. 새 폰 업로드를 먼저 완료하고 구형 PATCH를 재개했을 때 새 기록이 보존되거나 명시적 충돌이 반환되는지 검증한다. 기존 `aNewPhoneIsRestoredFromItsFamilyFileAndKeepsSyncing`은 두 폰을 순서대로 실행하므로 이 경합을 다루지 않는다.
- **검증 수준:** 두 클라이언트의 인터리빙과 PATCH 인자 정적 확인. 실제 네트워크 경합 시험 미수행.

## S04 · P2 · 사용자 조치가 필요한 상태에서도 60초 후속 작업이 계속 이어짐 [기존 R05 유지]

- **정확한 위치:** [FamilySyncWorker.kt:31](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/work/FamilySyncWorker.kt#L31), [FamilySyncWorker.kt:35](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/work/FamilySyncWorker.kt#L35), [FamilySyncWorker.kt:65](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/work/FamilySyncWorker.kt#L65), [FamilySyncRepository.kt:112](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/FamilySyncRepository.kt#L112), [FamilySyncRepository.kt:119](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/FamilySyncRepository.kt#L119).
- **실패 시나리오:** 로컬 변경으로 `generation > uploaded`가 된 뒤 내 원격 파일이 삭제되거나 다른 폰 변경이 감지된다. sync는 업로드하지 않고 문제 목록을 정상 반환한다. Worker는 결과를 보지 않고 미업로드 세대만 보고 APPEND_OR_REPLACE 후속 작업을 붙인다. 사용자가 파일을 재생성/소유권 충돌을 해결할 때까지 같은 조건이 반복된다.
- **영향:** 실제 실행 간격은 OS 제약에 따르지만 불필요한 WorkManager 체인, 폴더 조회, 네트워크·배터리 사용이 계속 생긴다. 예외 재시도의 `runAttemptCount < 3` 제한은 정상 반환하는 이 경로에 적용되지 않는다.
- **수정:** 결과에 업로드 성공·일시 오류·사용자 조치 필요를 구분하고, 성공한 실행 중 발생한 새 세대에만 즉시 후속 작업을 붙인다. 파일 없음/소유권 충돌은 정기 확인 또는 명시적 사용자 재시도로 넘긴다.
- **회귀 테스트 제안:** WorkManager 테스트 드라이버로 파일 없음/인수 충돌에서 실행을 여러 차례 완료해 60초 후속 체인이 생기지 않는지 확인한다. 정상 업로드 중 변경은 후속 1회, 429/5xx·IOException은 기존 제한 재시도 정책을 검증한다.
- **검증 수준:** 반환값과 세대 갱신·스케줄링 분기 정적 확인. Worker 실행 시험 미수행.

## S05 · P2 · 표시 이름을 사람 키로 집계해 동명이인과 '나'가 합쳐짐 [기존 R13 유지, 가족 정산 범위 제외]

- **정확한 위치:** [FamilyRepository.kt:145](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/FamilyRepository.kt#L145), [FamilyRepository.kt:149](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/FamilyRepository.kt#L149), [FamilyRepository.kt:154](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/FamilyRepository.kt#L154), [FamilyRepository.kt:197](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/FamilyRepository.kt#L197), [FamilyRepository.kt:201](https://github.com/seyun623/sedan/blob/3efef2f1281b76c63013e743b278b67e956758ba/app/src/main/java/com/moneyflow/data/repository/FamilyRepository.kt#L201).
- **실패 시나리오:** 서로 다른 memberId의 두 구성원이 같은 표시 이름을 쓰고 식비를 각각 1만 원·2만 원 지출하면 카테고리별 사람 내역은 한 사람 3만 원으로 합쳐진다. 가족 표시 이름이 '나'이면 로컬 사용자 금액에도 합쳐진다. 공동 목표도 참여자를 이름 distinct로 세고 같은 이름으로 기여금을 합친다. 따라서 동명이인만 참여하는 목표는 참여자 1명으로 판단해 누락될 수 있다.
- **영향:** 전체 지출 합계는 유지되더라도 가계 공동 조회의 구성원별 소비·목표 기여도가 잘못 표시된다. 가족 정산 구현의 적정성은 이 지적의 전제나 영향 범위에 포함하지 않았다.
- **수정:** 사람별 값에 stable personId/memberId를 유지하고 이름은 표시 속성으로만 전달한다. 로컬 사용자도 별도 ID로 표현하며 참여자 수·기여금·카테고리 집계를 같은 ID 기준으로 수행한다.
- **회귀 테스트 제안:** 다른 ID/같은 이름인 두 가족과 '나'라는 이름의 가족을 각각 만들고 카테고리 사람 내역과 공동 목표의 참여자·기여금이 분리되는지 검사한다. 이름 변경 후 금액·참여자 수가 유지되는지도 확인한다.
- **검증 수준:** Flow 집계 키 및 도메인 모델 정적 확인. 계산 실행/기존 테스트 실행 미수행.

## 추가 확인 범위

Drive 목록 페이지네이션, 401 토큰 갱신 1회, 429/5xx 재시도, 파일별 파싱/비밀번호 실패 격리, `allowOlder=false`의 이전 백업 차단, 미업로드 세대 보존, 폴더 공유 해제 확인 경로를 읽었다. 이들은 정적 검토 범위이며 실서비스에서 검증됐다는 의미는 아니다. 원격 파일 삭제 시 구성원 사본을 자동 삭제하지 않는 동작은 로컬 조회 보존 정책일 수 있어 별도 결함으로 단정하지 않았다. 테스트·앱 수정 및 비밀정보 출력은 없었다.

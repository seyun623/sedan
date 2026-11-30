# 검토 12 — 릴리스·테스트·재현성

검토 기준: `3efef2f1281b76c63013e743b278b67e956758ba`, 읽기 전용 스냅샷 `/tmp/moneyflow-review-3efef2f`. 앱·테스트·설정 파일은 변경하지 않았다. 아래 경로·줄 번호는 해당 스냅샷 기준이다. 심각도 P2는 조건부 배포 차단 또는 검증 누락, P3는 개발·디자인 전달 재현성 문제다.

## 실행 및 검토 범위

- **직접 실행:** README의 `python3 source/build.py`는 종료 코드 1, `FileNotFoundError`로 실패했다. 첫 출력 파일을 열기 전에 실패하여 생성물 변경은 없다.
- **독립 재현:** 릴리스 버전 산식을 Python으로 계산했다. 별도 임시 Git 저장소에서 새로운 스키마 파일을 만들고 CI의 `git diff --exit-code app/schemas`가 0을 반환하는 것을 확인했다.
- **정적 확인:** 두 flavor의 빌드·단위 테스트·서명 설정, 기기 테스트, Room 마이그레이션 테스트, 스크린샷 생성·업로드 경로, 신규 시안 생성기를 읽었다. `support.js`와 `_blob` 디렉터리가 시안 백업에 없음을 파일 목록으로 확인했다.
- **미실행:** 이 검토자는 Gradle·에뮬레이터·APK 설치·실제 서명 검증·브라우저 렌더링을 실행하지 않았다. 루트 검토자의 최종 실행에서는 Gradle 9.3.1 다운로드 및 AGP 9.1.1 초기화가 성공했다. `/home/agent/.android` 쓰기 제한은 `ANDROID_USER_HOME=/tmp/moneyflow-android-user`로 해결했다. 이후 `SDK location not found`로 task 의존성 결정이 실패해 Android 단위 테스트는 **시작되지 않았고 실행 0건**이다. SDK·샌드박스 문제는 저장소 결함으로 집계하지 않는다. 별도 원본 파서 Kotlin JVM probe 결과는 회귀 2건 FAIL·대조군 1건 PASS이며, 앱 테스트 결과가 아니다(루트 검증 자료 `verification/parser-probe-output.txt`).

## 12-01 [P2] 릴리스 versionCode가 배포 순서의 단조 증가를 보장하지 않는다

- **근거:** `.github/workflows/release.yml:45`, `:48–49`. 태그나 수동 선택 ref에서 `git rev-list --count HEAD + 100`을 쓰고 136 이하일 때만 136을 추가한다.
- **발생 조건:** 커밋 수 36인 ref에서 배포 후 37인 ref를 배포하면 코드가 **272 → 137**로 감소한다. 이 경계와 무관하게, 수동 실행이나 유지보수 태그로 이미 설치된 배포보다 커밋 수가 적은 ref를 더 높은 버전명으로 내보내도 감소한다. 루트가 확인한 검토 SHA의 커밋 수는 92이며 산식 결과는 192다. 따라서 이 SHA가 위 경계에 있다는 주장은 아니며, 현재 출시가 반드시 실패한다는 주장도 아니다.
- **출시 영향:** 같은 키로 서명되어도 Android가 낮은 versionCode를 업데이트로 받아들이지 않아 데이터 보존 업데이트가 막힌다. versionName 정규식과 인증서 검사로는 잡지 못한다.
- **수정:** 기존 배포 최고 코드보다 높은 명시적 릴리스 코드를 관리하고, 발행 전 최고 코드와 비교해 감소·재사용을 거부한다. Git 커밋 수를 배포 순서로 취급하지 않는다.
- **회귀 확인:** 36→37 커밋 경계, 커밋 수가 작은 유지보수 ref, 동일 ref 재배포에 대해 정책을 검증하고 이전 APK 위에 새 APK를 데이터 유지 설치한다.
- **증거 수준:** 산식 실행으로 수치 확인; Android 설치는 미실행.

## 12-02 [P2] 새 Room 스키마 미커밋을 CI 검사가 놓친다

- **근거:** `.github/workflows/android.yml:30–31`의 검사는 `git diff --exit-code app/schemas`뿐이다. `app/build.gradle.kts:95`는 스키마를 이 디렉터리에 생성한다.
- **발생 조건:** DB 버전을 올리고 새 `<version>.json`을 커밋하지 않은 상태에서 빌드가 스키마를 생성한다. 새 파일은 untracked이므로 `git diff`에 나타나지 않는다. 단위 테스트도 새 버전으로의 migration을 추가하지 않았다면 누락을 강제하지 않는다.
- **출시 영향:** “Room schemas committed” 단계가 성공해도 배포 버전의 스키마 이력이 저장소에서 빠질 수 있다. 이후 업그레이드 검증·마이그레이션 재현에 필요한 자료를 잃는다. 현재 8번 스키마가 누락됐다는 뜻은 아니다.
- **수정:** tracked diff와 함께 `git ls-files --others --exclude-standard app/schemas`가 비었는지 검사한다. 현재 `AppDatabase.VERSION`에 해당하는 커밋된 스키마 존재도 확인한다.
- **회귀 확인:** 수정된 기존 JSON과 새 untracked JSON 각각에서 검사가 실패하고, 스키마가 모두 커밋된 빌드에서는 성공해야 한다.
- **증거 수준:** 독립 임시 Git 저장소에서 새 `app/schemas/example/9.json`이 있는데도 기존 검사가 종료 코드 0인 것을 직접 확인했다.

## 12-03 [P3] 시안 생성기가 작성자 임시 절대 경로에 묶여 README 명령이 실패한다

- **근거:** `design/mockup-v3/source/build.py:2`, `:115`; `source/iconlab.py:2`, `source/charlab.py:2`; `design/mockup-v3/README.md:4`. build의 OUT뿐 아니라 나머지 두 스크립트의 공통 소스 로딩 경로도 `/tmp/claude-0/.../scratchpad/`로 고정돼 있다.
- **발생 조건:** 새 체크아웃에서 README대로 `python3 source/build.py`를 실행하면 존재하지 않는 외부 `project/Main.dc.html`을 열다가 실패한다. OUT만 고쳐도 iconlab/charlab의 외부 build.py 의존성은 남는다.
- **출시 영향:** 디자인 인수·수정·재생성 작업을 다른 개발 환경에서 반복할 수 없다. Android APK 빌드 결함이나 신규 앱 기능 미구현으로 집계하지 않는다.
- **수정:** 모든 입력·출력을 `Path(__file__).resolve()` 기준으로 지정하고, 출력 디렉터리를 생성한다. 공통 생성 함수는 실행 부작용 없는 모듈로 분리하고 필요하면 명시적인 출력 인자를 지원한다.
- **회귀 확인:** 작업 디렉터리가 다른 새 임시 체크아웃에서도 세 생성기를 실행하고, 결과가 지정한 project 아래에만 만들어지며 버전 관리된 결과와 일치하는지 비교한다.
- **증거 수준:** build 명령의 실제 실패 확인. iconlab/charlab은 소스 정적 확인.

## 12-04 [P3] 시안 백업만으로 런타임·글꼴을 복원할 수 없다

- **근거:** `design/mockup-v3/source/build.py:4–5`, `:112`; `project/Main.dc.html:6`, `:11`; `design/mockup-v3/README.md:8–9`. HTML이 `./support.js`와 `/_blob/<id>`에 의존하지만 관련 자산은 저장소에 없다. README도 이를 인정하지만 런타임을 획득·고정하는 절차는 제공하지 않는다.
- **발생 조건:** 원래 캔버스 세션 밖에서 저장소 백업만 복구하거나 시안 스크린샷을 새로 만든다. 출력 경로를 고쳐도 런타임과 글꼴 의존성이 해결되지 않는다.
- **출시 영향:** 템플릿 보간·상호작용·타이포그래피를 같은 조건으로 확인할 수 없어 디자인 비교와 전달 자료의 재현성이 깨진다. 모든 브라우저의 구체적 렌더링 결과를 직접 확인한 것은 아니다.
- **수정:** 허용되는 자산과 버전 고정된 런타임을 패키징하거나 공식 캔버스 복원 절차와 필요한 자산 목록을 제공한다. 재배포할 수 없는 자산에는 명시적 대체물과 정적인 완성 화면을 함께 보관한다.
- **회귀 확인:** 원본 캔버스 세션에 접근하지 않는 환경에서 문서만으로 복원하고, 미해결 템플릿·자산 404 없이 기준 화면을 생성한다.
- **증거 수준:** 파일 부재·참조 정적 확인. 브라우저 실행과 404 관측은 미실행.

## 12-05 [P2] CI가 생성한 화면 검토용 PNG를 아티팩트에서 누락한다

- **근거:** `app/src/test/java/com/moneyflow/screenshots/ScreenshotTest.kt:55–57`, `:104–105`는 `app/build/screenshots`에 PNG를 기록한다. `.github/workflows/android.yml:36–42`의 reports 업로드는 `app/build/reports/`와 `app/build/test-results/`만 포함한다. 릴리스 업로드 `.github/workflows/release.yml:93–99`에도 해당 경로는 없다.
- **발생 조건:** CI의 단위 테스트에서 ScreenshotTest가 성공해 PNG를 만든 뒤 runner가 폐기된다. 업로드된 테스트 보고서에는 PNG가 연결·포함되지 않는다.
- **출시 영향:** 현재 테스트는 golden 비교 없이 육안 확인용으로 설계되어 있으므로, 검토자가 CI 결과에서 이미지에 접근할 수 없으면 이 검증 수단을 활용할 수 없다. 픽셀 회귀 검사가 있다는 주장을 해서는 안 된다.
- **수정:** `app/build/screenshots/`를 별도 또는 기존 reports 아티팩트에 포함한다. 두 flavor가 같은 이름을 쓰므로 필요하면 variant별 출력 디렉터리도 구분한다.
- **회귀 확인:** CI 한 번의 실행에서 artifact를 내려받아 예상 PNG 개수와 정상 디코딩을 확인하고, 각 variant 증거가 보존되는지 확인한다.
- **증거 수준:** 생성·업로드 경로 정적 비교. 이번 CI PNG 생성 성공은 확인하지 않았다.

## 확인한 보호 장치와 추가 실행 기준

기본판·자동수집판은 applicationId와 서명 구성을 공유한다(`app/build.gradle.kts:14`, `:67–78`). CI와 release 모두 두 flavor 단위 테스트를 명시하며 release는 두 APK의 인증서 해시를 검사한다. 기기 CI는 full/API 34 한 조합이고, 실제 basic↔full 데이터 보존 업데이트 검사는 없다. 이는 호환성 보증의 한계이며, 실제 손실 결함으로 보고하지 않는다.

Room은 현재 버전 8이며 2→3부터 7→8까지 개별 migration 테스트가 있다. 전체 경로 테스트는 2→4까지다(`MigrationTest.kt:62–64`). 다음 검증에는 실제 과거 DB fixture를 현재 버전 8까지 업그레이드하고, 동일 데이터로 basic↔full 업데이트를 실행하는 절차가 유용하다. 현재 개별 테스트가 실패하거나 migration이 누락됐다는 정적 근거는 확보하지 못했다.

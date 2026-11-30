# Reviewer 03 — Android 보안·개인정보 검토

대상: `/tmp/moneyflow-review-3efef2f`, 요청으로 전달된 기준 SHA `3efef2f1281b76c63013e743b278b67e956758ba`. 이 디렉터리는 Git 메타데이터 없는 읽기 전용 스냅샷이므로 SHA 자체를 `git rev-parse`로 재검증하지는 못했다. 앱·테스트·설정은 수정하지 않았다.

판정은 **정적 소스 확인**이다. 기기 실행, 네트워크 캡처, 메모리 고갈 공격, OEM별 인증 우회는 검증하지 않았다. `security-and-hardening`, `code-review-and-quality` 지침을 적용했다. 우선순위는 P1(민감정보 경계), P2(조건부 가용성 문제)로 구분한다.

## SEC-01 · P1 · 기존 유지 — 기기 내 영수증 인식이 별도 사진 전송 선택 없이 Gemini로 넘어간다

**기존과의 관계:** 이전 UI/UX 보고서 UX01의 기술 경로를 재확인한 항목이다. 새 취약점으로 중복 집계하지 않는다. 이전 종합 코드 리뷰의 확정 결함 목록에는 별도 보안 항목으로 없었다.

**정확한 근거:**

- `app/src/main/java/com/moneyflow/ui/settings/SettingsScreen.kt:68` — 자동 인식을 “휴대폰 안에서 읽어” 처리한다고 설명한다.
- `app/src/main/java/com/moneyflow/work/ReceiptWatchWorker.kt:76` 및 `:78` — 사진이 영수증처럼 보이면 `reading.read(uri, clock.today())`를 호출한다.
- `app/src/main/java/com/moneyflow/domain/receipt/ReceiptReading.kt:46` — `allowNetwork` 기본값은 `true`다. `:60`의 차단 분기를 통과하면 `:69`~`:70`은 Vision으로, `:75`~`:78`은 Gemini로 사진을 전달한다.
- `app/src/main/java/com/moneyflow/domain/receipt/ReceiptParser.kt:105`, `:116`~`:117` — AI 준비 상태와 Gemini 선택 여부가 사진 전송 조건이고, JPEG 전체를 Base64로 전송한다.
- `app/src/main/java/com/moneyflow/ui/settings/AiSettingsScreen.kt:323` — AI 켜기 동의문은 메모 기반 카테고리 추천이며 “금액·계좌 정보와 결제 문자 내용은 보내지 않아요”라고 설명한다.

**전제·영향:** 사용자가 사진 접근 및 자동 인식을 허용하고, Gemini 키·모델과 AI 추천을 켠 상태에서, 영수증 형태로 인식된 사진의 합계 파싱이 기기에서 실패해야 한다. 이때 사진 전송 전용 선택 없이 영수증 사진 전체가 Gemini 전송 경로에 들어간다. 금액·상점·품목뿐 아니라 사진에 함께 찍힌 다른 개인정보도 전송 대상이다. 공격자가 필요하지 않은 개인정보 처리 경계 문제다. Vision 키 등록 화면의 사진 전송 안내와는 구분한다. 그 안내가 없는 Gemini만의 구성으로도 경로가 성립한다. 실제 사용자 사진이 전송됐다는 증거는 수집하지 않았다.

**수정:** 자동 인식은 `allowNetwork = false`로 호출한다. 사진 클라우드 처리가 필요하면 대상 서비스와 전송 데이터 종류를 밝힌 별도 선택을 저장하고, 자동·수동 사진 처리 모두 해당 선택으로 네트워크 진입을 차단한다. 일반 메모 추천 동의와 사진 전송 동의를 분리한다.

**검증:** 로컬 OCR은 영수증 형태를 인식하지만 합계 파싱은 실패하는 입력을 고정한다. Gemini 키와 메모 추천만 켠 상태에서는 자동·수동 사진 읽기의 HTTP 호출이 0회여야 한다. 별도 사진 전송 선택 후에만 승인된 서비스로 호출되는지 가짜 transport로 확인한다. 실제 기기에서는 테스트 사진으로 수신 대상·요청 발생 여부를 확인하고, 사진이나 키를 로그에 남기지 않는다.

## SEC-02 · P2 · 신규 — 외부 파일을 모두 읽은 뒤 검사하며 백업 압축 해제에도 상한이 없다

**기존과의 관계:** 이전 두 보고서의 확정 항목에 없는 신규 입력 경계 결함이다.

**정확한 근거:**

- `app/src/main/java/com/moneyflow/ui/settings/DriveSettingsScreen.kt:103` — `readBytes()`가 끝난 뒤에야 64,000바이트 미만인지 검사한다. 64KB 제한이 실제 메모리 할당을 제한하지 못한다.
- `app/src/main/java/com/moneyflow/ui/settings/BackupViewModel.kt:168` — 선택한 백업 파일을 상한 없이 `readBytes()`로 읽는다.
- `app/src/main/java/com/moneyflow/domain/backup/BackupCrypto.kt:50`, `:54`, `:74` — 암호문 전체를 복호화한 후 gzip을 다시 상한 없이 `readBytes()`로 해제한다.
- `app/src/main/java/com/moneyflow/ui/settings/DriveSettingsScreen.kt:98` 및 `ui/settings/BackupViewModel.kt:207` — 오류 처리는 `Exception` 대상이어서 `OutOfMemoryError`를 정상 실패로 바꾸지 못한다.

**전제·위협:** 공격자가 제공한 파일을 사용자가 연결 키 또는 백업으로 직접 선택하거나, 비정상적으로 큰 정상 파일을 선택해야 한다. 큰 키 파일은 유효한 JSON·키일 필요도 없다. 작은 압축 백업으로 같은 효과를 내려면 올바른 GCM 파일을 만들 수 있는 비밀번호 보유자 또는 사용자가 입력할 비밀번호를 정해 파일과 함께 제공하는 사람이 필요하다. 비밀번호를 모르는 제3자가 기존 암호문을 변조해 인증을 우회할 수 있다고 주장하지 않는다.

**영향:** JSON·키 형식 검사 전, 또는 백업 내용 검증 전에 입력 크기와 압축 팽창량에 비례하는 메모리를 할당한다. 기기의 힙보다 큰 입력에서는 복원 미리보기나 연결 파일 선택만으로 앱 프로세스가 종료될 수 있다. DB 교체 전 경로이므로 이 근거만으로 영구 데이터 손실·인증 우회를 주장하지 않는다. 실제 Android 힙 고갈은 미재현이다.

**수정:** 스트림을 최대 허용 크기 + 1바이트까지만 읽고 초과 즉시 거부한다. 키 가져오기는 현재 의도한 64KB 제한을 읽기 단계에 적용한다. 백업에는 암호문 크기, 압축 해제된 JSON 크기, 주요 배열 항목 수 각각의 한도를 둔다. gzip 출력은 바이트를 누적하면서 한도를 검사하며 중단한다. 메타데이터의 파일 크기는 보조 검사로만 사용한다.

**검증:** 길이를 알 수 없는 ContentProvider 스트림과 64KB를 넘는 키 파일이 한도 근처에서 읽기를 중단하는지 확인한다. 작은 유효 GCM 파일 안에 큰 반복 JSON/gzip을 넣어 압축 해제 한도에서 정상 오류가 발생하는지 검사한다. 모든 거부 경로에서 기존 DB와 설정이 유지되어야 한다. 정상 최대 지원 크기의 백업도 성공해야 한다.

## 검토 범위와 남은 확인

Keystore AES-GCM 저장, PIN 해시와 실패 제한, PIN/기기 인증 전환, Manifest의 export·권한, WebView 접근 설정·외부 intent, Drive 키 입력과 토큰 발급, AI 공급자 전환, 백업 인증·파일 읽기 경계를 읽었다. SMS receiver에는 `BROADCAST_SMS`, 알림 서비스에는 `BIND_NOTIFICATION_LISTENER_SERVICE`가 선언되어 있다. WebView는 파일·content 접근과 혼합 콘텐츠를 차단하며, 외부 intent의 component·selector를 제거한다. 이 설정을 읽었다는 사실을 전체 취약점 부재나 인증 우회 방어의 동적 검증으로 해석하면 안 된다.

이전 코드 리뷰가 남긴 API 24/25의 PBKDF2-HMAC-SHA256 지원, 실제 Keystore 손상·복구, OEM 인증 생명주기는 여전히 기기 검증이 필요하다. 일반 앱 PIN이 Keystore 키 사용 자체에 묶여 있지 않다는 이유만으로 루팅·앱 프로세스 장악을 전제로 하는 우회를 확정 결함으로 추가하지 않았다. 실제 비밀값은 출력하거나 보고서에 기록하지 않았다.

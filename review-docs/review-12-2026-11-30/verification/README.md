# 검증 자료와 재현 범위

## 1. 소스 증명

`source-manifest.json`은 검토 커밋의 파일 목록·SHA-256과 검토용 사본을 대조한 기록이다. GitHub 커밋은 `3efef2f1281b76c63013e743b278b67e956758ba`다. 검토용 사본에 `.git`이 없다는 개별 보고서의 한계를 총괄 검토에서 보완했다.

## 2. 원본 Kotlin 파서의 별도 JVM 검사

필요 도구: JDK 21, Kotlin compiler 2.2.21과 그 의존성을 포함한 Gradle 9.3.1 배포본의 `lib/`. 원본 파서 3개는 수정하지 않는다. `CardType.kt`, `BillTypes.kt`는 이 검사에서 사용하지 않는 관련 참조 타입만 제공한다. Room·Android UI·잔액 저장을 대체하거나 테스트한 것은 아니다.

```bash
python3 run-parser-probe.py \
  --source /path/to/sedan \
  --compiler-lib /path/to/gradle-9.3.1/lib
```

대상 커밋에서 실행한 결과는 `parser-probe-output.txt`다. 세 검사를 실제 실행했고 1 PASS, 2 FAIL, 종료 코드 1이다. 첫 두 FAIL은 보고한 동작 오류의 재현이며 ‘기대 실패로 처리해 통과’한 테스트가 아니다. 대조군은 별도 입금·출금 열이다. 앱의 공식 단위 테스트 건수에 이 셋을 더하지 않는다.

## 3. Android 공식 테스트 시도

프록시를 Java가 사용하는 설정으로 전달한 임시 Gradle 사용자 디렉터리에서 실행했다. 네트워크·TLS 검증을 해제하지 않았다. 실제 프록시 설정 파일과 캐시는 배포 자료에 넣지 않는다.

```bash
ANDROID_USER_HOME=/tmp/moneyflow-android-user \
GRADLE_USER_HOME=/tmp/moneyflow-review-gradle \
bash gradlew :app:testBasicDebugUnitTest :app:testFullDebugUnitTest \
  --console=plain --max-workers=2 --no-configuration-cache
```

Gradle·AGP 초기화 후 `Could not determine the dependencies of task ':app:testBasicDebugUnitTest'` 및 `SDK location not found`로 종료 코드 1. 단위 테스트는 시작하지 않았다. SDK 설치 뒤 해당 검사를 재개해야 한다. APK·기기 테스트·스크린샷을 통과했다고 해석할 결과는 없다.

## 4. 개별 보고서의 소규모 검증

02·06은 합성 데이터와 원본 DAO SQL 또는 선택 규칙의 제한된 실험을 명시한다. 12는 별도 임시 Git 저장소의 untracked 스키마 검사 및 실제 시안 생성 명령 실패를 명시한다. 10은 불투명 색 조합의 대비 계산을 명시한다. 각 검증은 해당 목적만 증명하며 전체 Android 런타임·실제 서버의 동작을 증명하지 않는다.

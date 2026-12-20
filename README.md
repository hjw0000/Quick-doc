# 문서 빠른검색 (DocQuickSearch)

스마트폰에 저장된 **PDF · HWP · HWPX · XLSX · XLS · PPTX** 6종 문서를 실시간으로 찾아주는 오프라인 전용 안드로이드 앱입니다.

## 주요 기능

- 6종 문서(PDF, HWP, HWPX, XLSX, XLS, PPTX) 파일명 실시간 검색
- 한글 초성 검색 지원 (예: `ㅂㄱㅅ` → `보고서`)
- 폴더명 검색, 확장자별 필터 칩
- 정렬 및 새로고침, 내장 저장소 전체 스캔
- 100% 오프라인 동작 — `INTERNET` 권한을 의도적으로 포함하지 않음 (외부 전송 없음)
- 읽기 전용 — 파일 수정/삭제 기능 없음

## 요구 사항

- Android 8.0 (API 26) 이상
- 파일 접근 권한 (모든 파일 접근 / 저장소 읽기)

## 빌드 방법 (GitHub Actions)

이 저장소는 푸시할 때마다 `.github/workflows/build-apk.yml` 워크플로우로 Debug APK를 자동 빌드합니다.

1. GitHub **Actions** 탭 → **Build Android APK** 워크플로우 실행 확인
2. 실행 결과 화면 하단 **Artifacts**에서 `DocQuickSearch-v1.0-APK` 다운로드
3. 압축을 풀면 나오는 `DocQuickSearch-v1.0.apk`를 Android 기기에 설치
4. 또는 **Releases** 탭에서 최신 `DocQuickSearch-v1.0.apk`를 바로 받을 수 있습니다.

### 로컬 빌드

- JDK 17, Gradle 8.7, Android SDK (compileSdk 34)
- AGP 8.5.2 / Kotlin 1.9.24

```bash
gradle assembleDebug
# 결과물: app/build/outputs/apk/debug/app-debug.apk
```

## 프로젝트 구조

```
.github/workflows/build-apk.yml   GitHub Actions APK 빌드 워크플로우
app/
  build.gradle.kts
  src/main/
    AndroidManifest.xml
    java/com/local/docquicksearch/
      MainActivity.kt      검색·필터·목록 UI
      DocumentScanner.kt   저장소 문서 스캔
      DocItem.kt           문서 항목 모델
      DocAdapter.kt        RecyclerView 어댑터
      KoreanChosung.kt     한글 초성 검색 처리
    res/                   레이아웃·리소스
build.gradle.kts
settings.gradle.kts
gradle.properties
```

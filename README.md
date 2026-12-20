# 문서 빠른검색 (DocQuickSearch)

스마트폰에 저장된 **PDF · HWP · HWPX · XLSX · XLS · PPTX** 6종 문서를 파일명·초성으로 즉시 찾아주는 **100% 오프라인 안드로이드 앱**

### ⚡ 인터넷 권한 0% · 광고 0% · HWPX 포함 문서 6종 초성 검색

[![APK 원클릭 다운로드](https://img.shields.io/badge/%E2%AC%87%20APK%20%EB%8B%A4%EC%9A%B4%EB%A1%9C%EB%93%9C-v1.0-16A34A?style=for-the-badge&logo=android&logoColor=white)](https://github.com/hjw0000/Quick-doc/releases/download/v1.0/DocQuickSearch-v1.0.apk)
[![GitHub Release v1.0](https://img.shields.io/badge/Release-v1.0-2563EB?style=for-the-badge&logo=github&logoColor=white)](https://github.com/hjw0000/Quick-doc/releases/tag/v1.0)

![인터넷 권한 0%](https://img.shields.io/badge/%EC%9D%B8%ED%84%B0%EB%84%B7%20%EA%B6%8C%ED%95%9C-0%25-047857?style=for-the-badge&logo=internetarchive&logoColor=white)
![광고 0%](https://img.shields.io/badge/%EA%B4%91%EA%B3%A0-0%25-DC2626?style=for-the-badge)
![문서 6종 초성 검색](https://img.shields.io/badge/%EB%AC%B8%EC%84%9C%206%EC%A2%85-%EC%B4%88%EC%84%B1%20%EA%B2%80%EC%83%89-2563EB?style=for-the-badge)

> **⬇ 원클릭 다운로드** — [DocQuickSearch-v1.0.apk (5.4 MB)](https://github.com/hjw0000/Quick-doc/releases/download/v1.0/DocQuickSearch-v1.0.apk)  
> **릴리스 페이지** — https://github.com/hjw0000/Quick-doc/releases/tag/v1.0

---

## 📱 실행 화면 미리보기

| 기본 문서 목록 | 초성 검색 (`ㅂㄱㅅ`) |
| :---: | :---: |
| <img src="docs/screenshot-main.png" width="300" alt="기본 문서 목록 화면"> | <img src="docs/screenshot-chosung.png" width="300" alt="초성 검색 화면"> |
| PDF·HWP·HWPX·XLSX·XLS·PPTX 6종 문서를 최신순으로 표시 | 검색창에 `ㅂㄱㅅ`을 입력하면 '보고서'가 들어간 문서만 초성 매칭으로 필터링 |

---

## ✨ 주요 기능

- **6종 문서 실시간 검색** — PDF · HWP · HWPX · XLSX · XLS · PPTX
- **한글 초성 검색** — `ㅂㄱㅅ` 입력 시 `보고서` 매칭 (자모만 입력한 검색어는 초성 추출 결과와 비교)
- **폴더명 검색** — 파일명에 없어도 저장 경로로 찾기
- **확장자 필터 칩** — 전체 / PDF / HWP·HWPX / 엑셀 / PPT
- **정렬 · 새로고침** — 최신순 · 이름순 · 용량순, 아래로 당겨 새로고침
- **내장 저장소 전체 스캔** — 앱을 열면 자동 스캔, 15초가 지난 뒤 돌아오면 자동 재스캔
- **문서 카드** — 확장자 배지, 파일명, 저장 경로, 크기, 수정일 표시
- **길게 누르기** — 다른 앱으로 열기(앱 선택) · 공유 · 저장 경로 복사
- **읽기 전용** — 파일 수정·삭제 기능 없음

---

## 📄 지원 형식 6종

| 구분 | 확장자 | 필터 칩 | 카드 배지 |
| --- | --- | --- | --- |
| PDF | `.pdf` | PDF | `PDF` · 빨강 `#DC2626` |
| 한글 | `.hwp` · `.hwpx` | HWP·HWPX | `HWP` / `HWPX` · 파랑 `#2563EB` |
| 엑셀 | `.xlsx` · `.xls` | 엑셀 | `XLSX` / `XLS` · 초록 `#16A34A` |
| 파워포인트 | `.pptx` | PPT | `PPTX` · 주황 `#EA580C` |

---

## 📲 설치 방법 (Releases 원클릭)

1. 위 **APK 다운로드** 배지를 누르거나 [Releases v1.0](https://github.com/hjw0000/Quick-doc/releases/tag/v1.0) 페이지에서 `DocQuickSearch-v1.0.apk` (5.4 MB)를 내려받습니다.
   - 직접 링크: `https://github.com/hjw0000/Quick-doc/releases/download/v1.0/DocQuickSearch-v1.0.apk`
2. 받은 APK를 열어 설치합니다. 기기에 따라 *출처를 알 수 없는 앱 설치* 허용이 필요할 수 있습니다.
3. 첫 실행 시 **모든 파일 접근 권한**(Android 12 이하: 저장소 읽기)을 허용하면 저장소의 문서를 스캔해 목록을 보여줍니다.

- **요구 사항:** Android 8.0 (API 26) 이상
- **패키지명:** `com.local.docquicksearch` · **버전:** `1.0`

---

## 🔒 보안 안내

- **인터넷 권한 없음** — `AndroidManifest.xml`에 `INTERNET` 권한을 의도적으로 넣지 않았습니다. 앱은 네트워크에 연결할 수 없어 파일이 외부로 전송되지 않습니다.
- **광고 · 분석 도구 없음** — 광고·추적·사용 통계 라이브러리를 포함하지 않습니다.
- **권한은 문서 검색 용도만** — `MANAGE_EXTERNAL_STORAGE`와 (Android 12 이하) `READ_EXTERNAL_STORAGE`는 저장소의 문서를 찾아 목록을 보여줄 때만 사용합니다.
- **파일을 바꾸지 않음** — 수정·삭제·이동 기능이 없고, 다른 앱으로 열 때도 읽기 전용 URI(`FileProvider`)로 전달합니다.
- **백업 비활성** — `android:allowBackup="false"`로 앱 데이터가 기기 밖으로 백업되지 않습니다.
- 앱 화면 상단에 **🔒 오프라인 전용** 표시가 항상 보입니다.

---

## 🛠 개발자용: 빌드 및 프로젝트 구조

- **GitHub Actions** — `main` 브랜치에 푸시하면 `.github/workflows/build-apk.yml`이 Debug APK를 자동 빌드합니다. (Actions 탭 → Artifacts `DocQuickSearch-v1.0-APK`)
- **로컬 빌드** — JDK 17, Gradle 8.7, Android SDK (compileSdk 34), AGP 8.5.2 / Kotlin 1.9.24

```bash
gradle assembleDebug
# 결과물: app/build/outputs/apk/debug/app-debug.apk
```

```
.github/workflows/build-apk.yml   GitHub Actions APK 빌드 워크플로우
app/src/main/
  AndroidManifest.xml             권한·액티비티 선언 (INTERNET 권한 없음)
  java/com/local/docquicksearch/
    MainActivity.kt               검색·필터·정렬·목록 UI
    DocumentScanner.kt            저장소 문서 스캔
    DocItem.kt                    문서 항목 모델
    DocAdapter.kt                 RecyclerView 어댑터
    KoreanChosung.kt              한글 초성 검색 처리
  res/                            레이아웃·색상·문자열 리소스
docs/
  screenshot-main.png             실행 화면: 기본 문서 목록
  screenshot-chosung.png          실행 화면: 초성 검색
```

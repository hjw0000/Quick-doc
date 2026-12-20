# 문서 빠른검색 (DocQuickSearch v2.0)

스마트폰에 저장된 **PDF · HWP · HWPX · 워드 · 엑셀 · PPT 등 문서와 이미지**를 파일명·초성으로 즉시 찾아주는 **100% 오프라인 안드로이드 앱**

### ⚡ 인터넷 권한 0% · 광고 0% · 문서 18종 + 이미지 8종 초성 검색

[![APK 원클릭 다운로드](https://img.shields.io/badge/%E2%AC%87%20APK%20%EB%8B%A4%EC%9A%B4%EB%A1%9C%EB%93%9C-v2.0-16A34A?style=for-the-badge&logo=android&logoColor=white)](https://github.com/hjw0000/Quick-doc/releases/download/v2.0/DocQuickSearch-v2.0.apk)
[![GitHub Release v2.0](https://img.shields.io/badge/Release-v2.0-2563EB?style=for-the-badge&logo=github&logoColor=white)](https://github.com/hjw0000/Quick-doc/releases/tag/v2.0)

![인터넷 권한 0%](https://img.shields.io/badge/%EC%9D%B8%ED%84%B0%EB%84%B7%20%EA%B6%8C%ED%95%9C-0%25-047857?style=for-the-badge&logo=internetarchive&logoColor=white)
![광고 0%](https://img.shields.io/badge/%EA%B4%91%EA%B3%A0-0%25-DC2626?style=for-the-badge)
![문서·이미지 초성 검색](https://img.shields.io/badge/%EB%AC%B8%EC%84%9C%2018%EC%A2%85%2B%EC%9D%B4%EB%AF%B8%EC%A7%80-%EC%B4%88%EC%84%B1%20%EA%B2%80%EC%83%89-2563EB?style=for-the-badge)

> **⬇ 원클릭 다운로드** — [DocQuickSearch-v2.0.apk (5.4 MB)](https://github.com/hjw0000/Quick-doc/releases/download/v2.0/DocQuickSearch-v2.0.apk)  
> **릴리스 페이지** — https://github.com/hjw0000/Quick-doc/releases/tag/v2.0

---

## 📱 실행 화면 미리보기

| 문서 검색 모드 | 초성 검색 (`ㅂㄱㅅ`) | 이미지 검색 모드 |
| :---: | :---: | :---: |
| <img src="docs/screenshot-main.png" width="260" alt="문서 검색 모드 화면"> | <img src="docs/screenshot-chosung.png" width="260" alt="초성 검색 화면"> | <img src="docs/screenshot-image.png" width="260" alt="이미지 검색 모드 화면"> |
| 상단 `📄 문서 검색` 모드에서 확장자 배지와 함께 문서를 최신순으로 표시 | 검색창에 `ㅂㄱㅅ`을 입력하면 '보고서'가 들어간 문서만 초성 매칭으로 필터링 | `🖼️ 이미지 검색` 모드로 전환하면 썸네일 미리보기와 함께 이미지만 검색 |

---

## ✨ v2.0 주요 기능

### 📄 문서 검색 모드 (`📄 문서 검색`)
- **PDF** — `.pdf`
- **한글** — `.hwp`, `.hwpx`
- **워드·문서** — `.doc`, `.docx`, `.rtf`, `.odt`, `.gdoc` (기기에 저장된 로컬 파일)
- **엑셀·시트** — `.xlsx`, `.xls`, `.xlsm`, `.csv`, `.ods`, `.gsheet` (기기에 저장된 로컬 파일)
- **PPT** — `.pptx`, `.ppt`, `.odp`, `.gslides`

### 🖼️ 이미지 검색 모드 (`🖼️ 이미지 검색`)
- 상단 모드 토글로 전환하면 `JPG`, `JPEG`, `PNG`, `WEBP`, `HEIC`, `HEIF`, `GIF`, `BMP` 이미지만 별도로 스캔
- 검색 결과 왼쪽에 **실제 이미지 썸네일 미리보기** 표시 (메모리 캐시 적용, 메타데이터에 확장자·크기·수정일 표시)

### 공통 기능
- **실시간 검색 + 한글 초성 검색** — `ㅂㄱㅅ` 입력 시 `보고서` 매칭 (자모만 입력한 검색어는 초성 추출 결과와 비교), 띄어쓰기 다중 키워드(`2027 예산`), 폴더명 검색(`KakaoTalk`, `Download`)
- **확장자 필터 칩** — 문서: 전체 / PDF / HWP·HWPX / 워드·문서 / 엑셀·시트 / PPT · 이미지: 전체 이미지 / JPG / PNG / WEBP·HEIC·GIF
- **정렬 · 새로고침** — 최신순 · 이름순 · 용량순, 아래로 당겨 새로고침, 모드별 스캔 결과를 따로 유지
- **내장 저장소 전체 스캔** — 앱을 열면 자동 스캔, 15초가 지난 뒤 돌아오면 자동 재스캔
- **파일 카드** — 확장자 배지(또는 이미지 썸네일), 파일명, 저장 경로, 크기, 수정일 표시
- **길게 누르기** — 다른 앱으로 열기(앱 선택) · 공유 · 저장 경로 복사
- **읽기 전용** — 파일 수정·삭제 기능 없음

---

## 📄 지원 형식

### 문서 검색 모드 (18종)

| 구분 | 확장자 | 필터 칩 | 카드 배지 |
| --- | --- | --- | --- |
| PDF | `.pdf` | PDF | `PDF` · 빨강 `#DC2626` |
| 한글 | `.hwp` · `.hwpx` | HWP·HWPX | `HWP` / `HWPX` · 파랑 `#2563EB` |
| 워드·문서 | `.doc` · `.docx` · `.rtf` · `.odt` · `.gdoc` | 워드·문서 | `DOC` / `DOCX` / … · 하늘 `#0369A1` |
| 엑셀·시트 | `.xlsx` · `.xls` · `.xlsm` · `.csv` · `.ods` · `.gsheet` | 엑셀·시트 | `XLSX` / `XLS` / … · 초록 `#16A34A` |
| 파워포인트 | `.pptx` · `.ppt` · `.odp` · `.gslides` | PPT | `PPTX` / `PPT` / … · 주황 `#EA580C` |

### 이미지 검색 모드 (8종)

| 구분 | 확장자 | 필터 칩 | 카드 표시 |
| --- | --- | --- | --- |
| JPG | `.jpg` · `.jpeg` | JPG | 52dp 썸네일 미리보기 |
| PNG | `.png` | PNG | 52dp 썸네일 미리보기 |
| 기타 이미지 | `.webp` · `.heic` · `.heif` · `.gif` · `.bmp` | WEBP·HEIC·GIF | 52dp 썸네일 미리보기 |

---

## 📲 설치 방법 (Releases 원클릭)

1. 위 **APK 다운로드** 배지를 누르거나 [Releases v2.0](https://github.com/hjw0000/Quick-doc/releases/tag/v2.0) 페이지에서 `DocQuickSearch-v2.0.apk` (5.4 MB)를 내려받습니다.
   - 직접 링크: `https://github.com/hjw0000/Quick-doc/releases/download/v2.0/DocQuickSearch-v2.0.apk`
   - 이전 버전: [v1.0 릴리스](https://github.com/hjw0000/Quick-doc/releases/tag/v1.0)
2. 받은 APK를 열어 설치합니다. 기기에 따라 *출처를 알 수 없는 앱 설치* 허용이 필요할 수 있습니다.
3. 첫 실행 시 **모든 파일 접근 권한**(Android 12 이하: 저장소 읽기)을 허용하면 저장소의 문서를 스캔해 목록을 보여줍니다.

- **요구 사항:** Android 8.0 (API 26) 이상
- **패키지명:** `com.local.docquicksearch` · **버전:** `2.0` (versionCode 2)

---

## 🔒 보안 안내

- **인터넷 권한 없음** — `AndroidManifest.xml`에 `INTERNET` 권한을 의도적으로 넣지 않았습니다. 앱은 네트워크에 연결할 수 없어 파일이 외부로 전송되지 않습니다.
- **광고 · 분석 도구 없음** — 광고·추적·사용 통계 라이브러리를 포함하지 않습니다.
- **권한은 문서·이미지 검색 용도만** — `MANAGE_EXTERNAL_STORAGE`와 (Android 12 이하) `READ_EXTERNAL_STORAGE`는 저장소의 문서와 이미지를 찾아 목록을 보여줄 때만 사용합니다.
- **파일을 바꾸지 않음** — 수정·삭제·이동 기능이 없고, 다른 앱으로 열 때도 읽기 전용 URI(`FileProvider`)로 전달합니다.
- **백업 비활성** — `android:allowBackup="false"`로 앱 데이터가 기기 밖으로 백업되지 않습니다.
- 앱 화면 상단에 **🔒 오프라인 전용** 표시가 항상 보입니다.

---

## 🛠 개발자용: 빌드 및 프로젝트 구조

- **GitHub Actions** — `main` 브랜치에 푸시하면 `.github/workflows/build-apk.yml`이 Debug APK를 자동 빌드하고 `v2.0` 릴리스에 게시합니다. (Actions 탭 → Artifacts `DocQuickSearch-v2.0-APK`)
- **로컬 빌드** — JDK 17, Gradle 8.7, Android SDK (compileSdk 34), AGP 8.5.2 / Kotlin 1.9.24

```bash
gradle assembleDebug
# 결과물: app/build/outputs/apk/debug/app-debug.apk
```

```
.github/workflows/build-apk.yml   GitHub Actions APK 빌드·릴리스 워크플로우
app/src/main/
  AndroidManifest.xml             권한·액티비티 선언 (INTERNET 권한 없음)
  java/com/local/docquicksearch/
    MainActivity.kt               모드 전환·검색·필터·정렬·목록 UI
    DocumentScanner.kt            저장소 문서·이미지 스캔
    ThumbnailLoader.kt            이미지 썸네일 디코딩·메모리 캐시
    DocItem.kt                    문서·이미지 항목 모델, 검색 모드/분류
    DocAdapter.kt                 RecyclerView 어댑터 (배지 / 썸네일)
    KoreanChosung.kt              한글 초성 검색 처리
  res/                            레이아웃·색상·문자열 리소스
docs/
  screenshot-main.png             실행 화면: 문서 검색 모드
  screenshot-chosung.png          실행 화면: 초성 검색
  screenshot-image.png            실행 화면: 이미지 검색 모드 (썸네일)
```

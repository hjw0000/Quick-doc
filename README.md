# 문서 빠른검색 (DocQuickSearch v4.0)

스마트폰에 저장된 **PDF · HWP · HWPX · 워드 · 엑셀 · PPT 등 문서와 이미지**를 파일명·초성으로 즉시 찾고, **필요할 때만 켜는 100% 오프라인 본문 검색**과 **`.hwpx` 내장 뷰어**까지 한 앱으로 해결하는 안드로이드 앱

### ⚡ 인터넷 권한 0% · 광고 0% · 선택형(Opt-in) 오프라인 본문 검색 · 구형 HWP 본문 파서 내장 · HWPX 내장 뷰어

[![APK 원클릭 다운로드](https://img.shields.io/badge/%E2%AC%87%20APK%20%EB%8B%A4%EC%9A%B4%EB%A1%9C%EB%93%9C-v4.0-16A34A?style=for-the-badge&logo=android&logoColor=white)](https://github.com/hjw0000/Quick-doc/releases/download/v4.0/DocQuickSearch-v4.0.apk)
[![GitHub Release v4.0](https://img.shields.io/badge/Release-v4.0-2563EB?style=for-the-badge&logo=github&logoColor=white)](https://github.com/hjw0000/Quick-doc/releases/tag/v4.0)

![인터넷 권한 0%](https://img.shields.io/badge/%EC%9D%B8%ED%84%B0%EB%84%B7%20%EA%B6%8C%ED%95%9C-0%25-047857?style=for-the-badge&logo=internetarchive&logoColor=white)
![광고 0%](https://img.shields.io/badge/%EA%B4%91%EA%B3%A0-0%25-DC2626?style=for-the-badge)
![HWPX 내장 뷰어](https://img.shields.io/badge/HWPX-%EB%82%B4%EC%9E%A5%20%EC%98%A4%ED%94%84%EB%9D%BC%EC%9D%B8%20%EB%B7%B0%EC%96%B4-7C3AED?style=for-the-badge)
![오프라인 본문 검색](https://img.shields.io/badge/%EB%B3%B8%EB%AC%B8%20%EA%B2%80%EC%83%89-Opt--in%20FTS4%2BLIKE-2563EB?style=for-the-badge)

> **⬇ 원클릭 다운로드** — [DocQuickSearch-v4.0.apk (약 14.2 MB)](https://github.com/hjw0000/Quick-doc/releases/download/v4.0/DocQuickSearch-v4.0.apk)  
> **릴리스 페이지** — https://github.com/hjw0000/Quick-doc/releases/tag/v4.0

---

## 📱 실행 화면 미리보기

| 문서 검색 모드 | 초성 검색 (`ㅂㄱㅅ`) | 본문 포함 검색 (v4.0) | 이미지 검색 모드 | HWPX 내장 뷰어 |
| :---: | :---: | :---: | :---: | :---: |
| <img src="docs/screenshot-main.png" width="200" alt="문서 검색 모드 화면"> | <img src="docs/screenshot-chosung.png" width="200" alt="초성 검색 화면"> | <img src="docs/screenshot-body.png" width="200" alt="본문 포함 검색 화면"> | <img src="docs/screenshot-image.png" width="200" alt="이미지 검색 모드 화면"> | <img src="docs/screenshot-viewer.png" width="200" alt="HWPX 내장 뷰어 화면"> |
| 상단 `📄 문서 검색` 모드에서 확장자 배지와 함께 문서를 최신순으로 표시. 검색창 아래에 **`본문 포함 OFF`** 토글과 **`색인 관리`** 버튼(기본 OFF = 파일명 검색만) | 검색창에 `ㅂㄱㅅ`을 입력하면 '보고서'가 들어간 문서만 초성 매칭으로 필터링 | **`본문 포함 ON`**일 때 파일명·초성뿐 아니라 문서 본문에서도 검색 — 결과 카드에 **앞 30자 ~ 뒤 50자 스니펫 + 검색어 노랗게 강조** (`[HWP 미리보기]`는 구형 HWP `PrvText` 폴백) | `🖼️ 이미지 검색` 모드로 전환하면 썸네일 미리보기와 함께 이미지만 검색 (본문 바는 문서 모드에서만 표시) | `.hwpx`를 터치하면 외부 앱 없이 앱 안에서 A4 서식 그대로 열림 — 화면맞춤·100%·확대/축소, 인쇄/PDF, 다른 앱 |

---

## ✨ v4.0 주요 업데이트

### 🔎 선택형(Opt-in) 오프라인 본문 검색
- **기본값 OFF:** 앱을 처음 켜면 기존처럼 파일명·초성 검색만 작동하며 **본문 DB 파일을 아예 생성하지 않습니다.**
- 사용자가 **`본문 포함 OFF`** 토글을 직접 눌러 색인을 시작할 때만 기기 내부 앱 전용 SQLite DB(`doc_body_index.db`)에 텍스트를 저장합니다.
- **SQLite FTS4 + `LIKE` 하이브리드 검색:** Android 8.0+ 전 기종 호환, 한국어 2글자 핵심어(`예산`, `안전`, `감사`) 및 조사·복합어(`무임수송` ↔ `무임수송에`)까지 누락 없이 검색하며, 카드 하단에 **앞 30자 ~ 뒤 50자 미리보기 스니펫 + 검색어 강조 표시**를 제공합니다.
- **검색 상태 표시:** 본문 검색 중에는 상태줄에 `검색 N건 (본문 M건) / 전체 문서 …`처럼 파일명 매칭과 본문 매칭을 구분해 표시합니다.
- **실시간 입력 대응:** 본문 검색은 180ms 디바운스 후 실행되고, 새 입력이 들어오면 이전 검색은 취소됩니다.

### 📄 포맷별 본문 추출 지원
- **구형 `.hwp` (5.0 바이너리):** 외부 라이브러리 없이 순수 Kotlin **CFB/OLE2 + `BodyText/SectionN`** 경량 파서로 본문·표 텍스트를 직접 추출하고, 실패 시 `PrvText` 미리보기 폴백(`[HWP 미리보기]` 배지 표시)을 제공합니다. *(암호·배포용·DRM 문서 및 HWP 3.0은 안전 건너뜀)*
- **신형 `.hwpx` · 오피스·개방형 (`docx`, `xlsx`, `xlsm`, `pptx`, `odt`, `ods`, `odp`):** JDK `ZipFile` + Android `XmlPullParser` 기반 스트리밍 추출 (공유 문자열·시트 셀·슬라이드·노트 포함)
- **`.csv`:** UTF-8 우선, 실패 시 CP949(EUC-KR) 자동 폴백
- **`.pdf`:** `PDFBox-Android` (Apache 2.0) 탑재. **1~2쪽 사전 점검**으로 텍스트가 없는 스캔본은 빠르게 건너뛰며, 암호·손상 PDF는 안전하게 스킵합니다. *(색인 시작 시 PDF 포함/제외 선택 가능)*
- **파일명 전용 유지:** `.doc`, `.xls`, `.ppt`, `.rtf`, `.gdoc`, `.gsheet`, `.gslides` (기존처럼 파일명·초성 검색만)

### 🛡️ 가벼움 · 배터리 · 보안 안전장치
- **상시 백그라운드 감시 0%:** 사용자가 `색인 관리 → 증분 업데이트`를 눌렀을 때만 단일 워커(`Dispatchers.IO.limitedParallelism(1)`)로 실행하며, 색인 중에는 화면 상단에 **진행률 바 + 현재 파일명 + `중단` 버튼**이 표시됩니다.
- **증분 색인 + 고아 레코드 정리:** 경로·크기·수정일시가 동일한 파일은 건너뛰고, 디스크에서 삭제·이동되거나 제외 폴더로 지정된 파일은 DB에서 자동 삭제
- **과부하 방어 임계치:** 파일당 **15 MB** / 최대 **50,000자** / 단일 스트림 압축 해제 **8 MB** 제한, 누적 DB 150 MB 안내 알림
- **보안·프라이버시 투명성:** `INTERNET` 권한 미포함, `allowBackup="false"`, **`제외 폴더 설정`(보안·개인·비밀·인사 등 키워드)**, **`색인 DB 즉시 삭제`** 버튼, 색인 상태 통계(성공/HWP 미리보기/스캔본/암호·배포용/용량 초과/DB 크기) 제공

### 📖 기존 핵심 기능 (v3.1 그대로 유지)
- **100% 오프라인 HWPX 내장 뷰어 (v5.1 엔진):** `.hwpx` 터치 시 외부 앱 없이 A4 서식 그대로 즉시 열람, 화면맞춤·확대/축소·인쇄/PDF 저장, 다른 앱으로 열기 (`android:exported="false"`, 앱 내부 전용)
- **문서 18종 + 이미지 8종(썸네일 미리보기) 분리 검색**
- **한글 초성(`ㅂㄱㅅ`), 다중 키워드, 폴더명 검색, 최신순/이름순/용량순 정렬, 길게 눌러 외부 앱 열기·공유·경로 복사**

---

## 📄 지원 형식

### 문서 검색 모드 (18종)

| 구분 | 확장자 | 필터 칩 | 카드 배지 | 기본 터치 동작 | v4.0 본문 색인 |
| --- | --- | --- | --- | --- | --- |
| PDF | `.pdf` | PDF | `PDF` · 빨강 `#DC2626` | 외부 앱으로 열기 | 선택 포함 (1~2쪽 스캔 사전 점검, PDFBox-Android) |
| 한글 | `.hwp` | HWP·HWPX | `HWP` · 파랑 `#2563EB` | 외부 앱으로 열기 | 지원 (5.0 `BodyText` / `PrvText` 폴백) |
| 한글 (신형) | `.hwpx` | HWP·HWPX | `HWPX` · 파랑 `#2563EB` | **앱 내장 HWPX 뷰어로 바로 열기** | 지원 (`Contents/sectionN.xml`) |
| 워드·문서 | `.doc` · `.docx` · `.rtf` · `.odt` · `.gdoc` | 워드·문서 | `DOC` / `DOCX` / … · 하늘 `#0369A1` | 외부 앱으로 열기 | `.docx`·`.odt` 지원 / `.doc`·`.rtf`·`.gdoc` 파일명만 |
| 엑셀·시트 | `.xlsx` · `.xls` · `.xlsm` · `.csv` · `.ods` · `.gsheet` | 엑셀·시트 | `XLSX` / `XLS` / … · 초록 `#16A34A` | 외부 앱으로 열기 | `.xlsx`·`.xlsm`·`.csv`·`.ods` 지원 / `.xls`·`.gsheet` 파일명만 |
| 파워포인트 | `.pptx` · `.ppt` · `.odp` · `.gslides` | PPT | `PPTX` / `PPT` / … · 주황 `#EA580C` | 외부 앱으로 열기 | `.pptx`·`.odp` 지원 / `.ppt`·`.gslides` 파일명만 |

### 이미지 검색 모드 (8종)

| 구분 | 확장자 | 필터 칩 | 카드 표시 |
| --- | --- | --- | --- |
| JPG | `.jpg` · `.jpeg` | JPG | 52dp 썸네일 미리보기 |
| PNG | `.png` | PNG | 52dp 썸네일 미리보기 |
| 기타 이미지 | `.webp` · `.heic` · `.heif` · `.gif` · `.bmp` | WEBP·HEIC·GIF | 52dp 썸네일 미리보기 |

### 색인에서 자동으로 건너뛰는 문서
- 비밀번호·배포용·DRM이 걸린 문서 (`암호·배포용 건너뜀`)
- 15 MB를 넘는 파일 (`15MB 초과 건너뜀`)
- 이미지로만 된 스캔 PDF, 텍스트가 없는 문서 (`텍스트 없음(스캔)`)
- 제외 폴더 키워드(`보안`, `개인`, `비밀`, `인사` 등 사용자 설정)가 경로에 포함된 문서

---

## 📲 설치 방법 (Releases 원클릭)

1. 위 **APK 다운로드** 배지를 누르거나 [Releases v4.0](https://github.com/hjw0000/Quick-doc/releases/tag/v4.0) 페이지에서 `DocQuickSearch-v4.0.apk` (약 14.2 MB)를 내려받습니다. 기존 앱 위에 덮어쓰기 설치합니다.
   - 직접 링크: `https://github.com/hjw0000/Quick-doc/releases/download/v4.0/DocQuickSearch-v4.0.apk`
   - 이전 버전: [v3.1 릴리스](https://github.com/hjw0000/Quick-doc/releases/tag/v3.1) · [v2.0 릴리스](https://github.com/hjw0000/Quick-doc/releases/tag/v2.0) · [v1.0 릴리스](https://github.com/hjw0000/Quick-doc/releases/tag/v1.0)
2. 받은 APK를 열어 설치합니다. 기기에 따라 *출처를 알 수 없는 앱 설치* 허용이 필요할 수 있습니다. (Play 프로텍트 안내 시 `세부정보 더보기 → 무시하고 설치` 또는 `앱 검사`)
3. 첫 실행 시 **모든 파일 접근 권한**(Android 12 이하: 저장소 읽기)을 허용하면 저장소의 문서를 스캔해 목록을 보여줍니다.
4. 평소처럼 파일명·초성 검색을 쓰다가, 본문 내용으로 찾고 싶을 때만 상단 **`본문 포함 OFF`** 버튼을 눌러 색인을 시작하세요. (PDF 포함 / PDF 제외 빠르게 선택)

- **요구 사항:** Android 8.0 (API 26) 이상
- **패키지명:** `com.local.docquicksearch` · **버전:** `4.0` (versionCode 6)

---

## ⚠️ 주의 및 한계 안내

- 구버전 `.hwp` 열람(보기)은 기존처럼 외부 앱으로 연결되며, 암호·DRM이 걸린 문서나 이미지로만 된 스캔 PDF는 본문 색인에서 제외됩니다.
- 본문 색인 DB는 기기 내부 앱 전용 공간에 저장되므로, 기관 보안 지침에 따라 비공개 문서가 포함된 폴더는 **`제외 폴더 설정`**에 등록하거나 사용 후 **`색인 DB 즉시 삭제`** 기능을 활용해 주세요. (`색인 DB 즉시 삭제`는 원본 문서를 전혀 건드리지 않습니다.)
- 색인은 사용자가 실행할 때만 동작합니다. 새로 추가·수정된 파일은 `색인 관리 → 증분 업데이트 실행`으로 반영됩니다.

---

## 🔒 보안 안내

- **인터넷 권한 없음** — `AndroidManifest.xml`에 `INTERNET` 권한을 의도적으로 넣지 않았고, PDFBox-Android를 포함한 어떤 라이브러리에도 `INTERNET` 권한이 없습니다. 앱은 네트워크에 연결할 수 없어 파일·본문이 외부로 전송되지 않습니다.
- **본문 색인은 100% 로컬** — SQLite DB(`doc_body_index.db`)는 앱 전용 내부 저장소에만 있고, `allowBackup="false"`로 백업·클라우드 전송도 되지 않습니다. 언제든 `색인 관리 → 색인 DB 즉시 삭제`로 바로 지울 수 있습니다.
- **광고 · 분석 도구 없음** — 광고·추적·사용 통계 라이브러리를 포함하지 않습니다.
- **HWPX 뷰어도 100% 오프라인** — 뷰어 HTML·JS 엔진(v5.1)을 앱 `assets/`에 내장했고 외부 CDN·폰트·스크립트를 불러오지 않습니다. HWPX 파일은 앱 내부 WebView에서만 열리며(`HwpxViewerActivity`, `exported="false"`), WebView의 DOM 저장소는 꺼져 있습니다.
- **권한은 문서·이미지 검색 용도만** — `MANAGE_EXTERNAL_STORAGE`와 (Android 12 이하) `READ_EXTERNAL_STORAGE`는 저장소의 문서와 이미지를 찾아 목록으로 보여줄 때만 사용합니다.
- **원본 파일을 바꾸지 않음** — 수정·삭제·이동 기능이 없고, 다른 앱으로 열거나 공유할 때도 읽기 전용 URI(`FileProvider`)로 전달합니다. 본문 색인은 읽기만 합니다.
- 앱 화면 상단에 **🔒 오프라인 전용** 표시가 항상 보입니다.

---

## 🛠 개발자용: 빌드 및 프로젝트 구조

- **GitHub Actions** — `main` 브랜치에 푸시하면 `.github/workflows/build-apk.yml`이 Debug APK를 자동 빌드하고 `v4.0` 릴리스에 게시합니다. (Actions 탭 → Artifacts `DocQuickSearch-v4.0-APK`)
- **로컬 빌드** — JDK 17, Gradle 8.7, Android SDK (compileSdk 34), AGP 8.5.2 / Kotlin 1.9.24
- **의존성** — androidx core-ktx 1.13.1 · appcompat 1.7.0 · material 1.12.0 · recyclerview 1.3.2 · swiperefreshlayout 1.1.0 · kotlinx-coroutines-android 1.8.1 · **pdfbox-android 2.0.27.0 (Apache 2.0, 오프라인 PDF 텍스트 추출; BouncyCastle 등 전이 의존성 포함)**

```bash
gradle assembleDebug
# 결과물: app/build/outputs/apk/debug/app-debug.apk
```

```
.github/workflows/build-apk.yml   GitHub Actions APK 빌드·릴리스 워크플로우
app/src/main/
  AndroidManifest.xml             권한·액티비티 선언 (INTERNET 권한 없음, HwpxViewerActivity 포함)
  assets/hwpx_viewer.html         HWPX 오프라인 뷰어 엔진 v5.1 (단일 HTML, 외부 리소스 없음)
  java/com/local/docquicksearch/
    MainActivity.kt               모드 전환·검색·필터·정렬·목록 UI, 본문 검색 토글·색인 관리 다이얼로그·진행률 배너
    IndexManager.kt               (v4.0) Opt-in 증분 본문 색인 매니저 (단일 워커, 고아 정리, 통계·용량 경고)
    SearchIndexDb.kt              (v4.0) 로컬 SQLite FTS4 + LIKE 하이브리드 색인 DB, 스니펫 생성
    TextExtractor.kt              (v4.0) 색인 대상 확장자·상태 enum·추출 진입점·상한/정규화·BoundedInputStream
    Hwp5TextExtractor.kt          (v4.0) 순수 Kotlin CFB(OLE2) + HWP 5.0 BodyText 파서, PrvText 폴백
    OfficeXmlTextExtractor.kt     (v4.0) HWPX·DOCX·XLSX/XLSM·PPTX·ODT/ODS/ODP·CSV(UTF-8/CP949) 스트리밍 추출
    PdfTextExtractor.kt           (v4.0) PDFBox-Android 기반 PDF 텍스트 추출 (스캔본 사전 점검)
    HwpxViewerActivity.kt         HWPX 내장 뷰어 화면 (WebView+ZIP 브리지, 인쇄/PDF, 다른 앱)
    DocumentScanner.kt            저장소 문서·이미지 스캔
    ThumbnailLoader.kt            이미지 썸네일 디코딩·메모리 캐시
    DocItem.kt                    문서·이미지 항목 모델 (본문 스니펫·매칭 상태 필드 포함), 검색 모드/분류
    DocAdapter.kt                 RecyclerView 어댑터 (배지 / 썸네일, 본문 스니펫 + 검색어 하이라이트)
    KoreanChosung.kt              한글 초성 검색 처리
  res/                            레이아웃(activity_main·activity_hwpx_viewer·item_document)·색상·문자열·drawable
docs/
  screenshot-main.png             실행 화면: 문서 검색 모드 (v4.0 본문 포함 바)
  screenshot-chosung.png          실행 화면: 초성 검색
  screenshot-body.png             (v4.0) 실행 화면: 본문 포함 ON 검색 + 스니펫/하이라이트
  screenshot-image.png            실행 화면: 이미지 검색 모드 (썸네일)
  screenshot-viewer.png           실행 화면: HWPX 내장 뷰어
```

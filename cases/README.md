# 현장 시공 사례 (cases) — 공정별 우수·시정 사례 자료실

시방앱(`sicgong.html`)의 각 공정 카드 하단 **현장 시공 사례** 섹션에서 바로 펼쳐 보는 사진 대조 사례 모음입니다.
파일은 이 `cases/` 폴더 아래에 공정별로 두고, 목록·분류는 저장소 루트의 `cases.json`에 등록합니다.

- 사례가 1건 이상인 공정: `✅ 우수 시공 (N)` / `⚠️ 시정·주의 (N)` 필터 칩 + 사례 카드가 표시됩니다.
- 사례가 0건인 공정: `현장 시공 사례 · 아직 등록된 사례가 없습니다 (우수 0 / 시정·주의 0)` 한 줄만 표시됩니다.
- 사례 카드를 누르면 기존 시방앱 뷰어(워터마크·캡처 방지 포함)로 PDF·사진이 바로 열립니다.

---

## 1. 폴더·파일명 규칙

```
cases/{processId}/YYYYMMDD_{processId}_{good|caution}_{키워드}.pdf
```

| 부분 | 규칙 | 예 |
|---|---|---|
| `{processId}` | `processes.json`의 공정 `id`와 **정확히** 같아야 합니다 (아래 표의 소문자·대문자 구분 포함) | `frame`, `waterproof`, `Concrete` |
| `YYYYMMDD` | 촬영·등록 기준 8자리 날짜 | `20261223` |
| `good\|caution` | `good` = 우수 시공, `caution` = 시정·주의 | `good` |
| `{키워드}` | 영문 소문자·숫자·하이픈만. 한글·공백·현장명·인명 금지 | `rafter-anchor`, `window-flashing` |

- PDF를 기본으로 하며, 사진 단독 자료는 `.jpg` / `.png` / `.webp`도 됩니다.
- 예: `cases/frame/20261223_frame_good_rafter-anchor.pdf`
- 예: `cases/waterproof/20261223_waterproof_caution_parapet-seal.jpg`
- 예: `cases/exterior/20261223_exterior_good_vent-gap.pdf`

## 2. 용량·품질 권장

- **압축 PDF**로 올립니다. 사진은 긴 변 1600px 내외 · 150dpi JPEG(품질 80) 기준, PDF 1건당 **2MB 이하** 권장.
  (`github_upload.html`의 PDF 자동 압축과 같은 기준입니다.)
- 1쪽 = 항목 1건 권장. 위에는 우수/시정을 대조할 수 있는 사진 2장(좌우 또는 상하), 아래에는 지적 내용과 기준 한 줄.
- 판독에 필요한 부분은 확대해도 읽히도록 유지하고, 전체 페이지 스캔은 피합니다.
- 같은 사례의 사진 여러 장은 한 PDF로 묶습니다 (파일 1개 = 사례 1건).

## 3. 개인정보·현장명 제외 (필수)

아래 내용은 **사진·PDF·파일명·제목·요약 어디에도** 넣지 않습니다.

- 건축주 성명·연락처·주소(지번, 동·호수)·현장명
- 소장 실명·연락처, 업체 상호(표시가 꼭 필요한 경우 가림 처리)
- 차량 번호판, 계약·결제 정보, 얼굴이 식별되는 사람
- 캡처 방지 UI·워터마크·브라우저 화면이 찍힌 상태의 이미지

제목·요약은 일반 공정 용어와 익명 표현만 씁니다. (예: `창호 주위 방수 실링 누락`)

## 4. `cases.json` 스키마 (저장소 루트)

```json
{
  "version": 1,
  "updatedAt": "2026-12-23",
  "items": [
    {
      "id": "case_20261223_frame_good_01",
      "processId": "frame",
      "type": "good",
      "title": "서까래 앵커 시공 예시",
      "summary": "앵커 간격과 결합부 체결 상태를 한눈에 확인",
      "date": "2026-12-23",
      "structure": "목조·중목",
      "file": "cases/frame/20261223_frame_good_01.pdf",
      "kind": "pdf"
    }
  ]
}
```

| 필드 | 필수 | 설명 |
|---|---|---|
| `id` | 필수 | 고유 ID. `case_YYYYMMDD_{processId}_{good\|caution}_{NN}` 형식 권장 |
| `processId` | 필수 | `processes.json`의 공정 `id`와 1:1 매칭 (아래 표) |
| `type` | 필수 | `"good"`(우수 시공) 또는 `"caution"`(시정·주의) |
| `title` | 필수 | 사례 제목 (짧게) |
| `summary` | 권장 | 핵심 포인트 한 줄 |
| `date` | 필수 | `YYYY-MM-DD` (카드에는 이 날짜가 표시되며 최신순 정렬) |
| `structure` | 선택 | `공통` / `RC` / `철골` / `목조·중목` / `조적·석재` — 생략하면 구조 구분 없음 |
| `file` | 필수 | 저장소 루트 기준 상대 경로. `cases/{processId}/...` (앞의 `/` 없이) |
| `kind` | 필수 | `"pdf"` 또는 `"image"` (사진은 카드에 썸네일 표시) |

- `items`가 `[]`이면 앱은 모든 공정에 0건 안내 한 줄만 표시합니다. **가짜·임시 사례는 넣지 않습니다.**
- `processId`가 `processes.json`에 없는 항목은 표시되지 않습니다.
- 항목 키 순서·들여쓰기는 위 예시처럼 맞춰 주세요.

## 5. 등록 절차

1. 파일을 `cases/{processId}/` 폴더에 위 파일명 규칙으로 추가합니다.
2. `cases.json`의 `items` 배열에 항목을 추가하고 `updatedAt`을 그날 날짜로 고칩니다.
3. `main` 브랜치에 커밋·푸시합니다.
4. GitHub Pages 반영 후 `https://wisestar823.github.io/-/sicgong.html`의 해당 공정 카드 하단
   **현장 시공 사례** 섹션에 카드가 나타납니다. (브라우저 캐시가 남으면 새로고침)

## 6. 미리보기·확인 포인트 (관리자용)

- 공정 카드마다: 필터 칩 `✅ 우수 시공 (N)` / `⚠️ 시정·주의 (N)` → 같은 칩을 다시 누르면 전체(우수+시정) 보기로 돌아갑니다.
- 카드에는 상태 배지(초록=우수, 주황=시정·주의) · 제목 · 한 줄 요약 · 등록일 · 구조 태그가 표시됩니다.
- 카드를 누르면 기존 뷰어로 열립니다 (PDF는 인앱 PDF.js 뷰어, 사진은 워터마크 뷰어).
- 파일이 404이면 뷰어에 "불러올 수 없습니다"가 표시됩니다. 경로·파일명 대소문자를 확인하세요.
- 로컬 확인: 저장소 루트에서 `python3 -m http.server 8000` 실행 후 `http://localhost:8000/sicgong.html` (권한 있는 기기 ID 필요).

## 7. 공정 `processId` 36개 (`processes.json` 기준)

| # | processId | 공정명 |
|---|---|---|
| 1 | `education` | 📚 소장 교육자료 |
| 2 | `site` | 🏢 현장 관리 |
| 3 | `safetycard` | 🦺 안전 관리 |
| 4 | `safe` | 🌡️ 온열질환 예방 가이드 |
| 5 | `rain` | 🌧️ 우천시 관리 |
| 6 | `winter` | ❄️ 동절기 관리 |
| 7 | `protection` | 🛡️ 보양 관리 |
| 8 | `material` | 📦 자재·폐기물 관리 |
| 9 | `penalty` | ⚠️ 패널티 기준 |
| 10 | `quality` | ✅ 품질시험계획 |
| 11 | `railroad` | 🚆 철도인접지역 검토 |
| 12 | `disabled` | ♿ 장애인 설치기준 매뉴얼 |
| 13 | `design` | 📐 도면 검토 |
| 14 | `civil` | ⛏️ 토목 공사 |
| 15 | `foundation` | 🧱 기초 공사 |
| 16 | `frame` | 🪵 목조 공사 (경량목) |
| 17 | `heavy_timber` | 🏗️ 중목·공학목재 공사 |
| 18 | `Concrete` | 🏢 RC(철근콘크리트) 공사 |
| 19 | `Steel` | 🔩 철골 공사 |
| 20 | `Brick` | 🏛️ 조적·석재 공사 |
| 21 | `roof` | 🏡 지붕 공사 |
| 22 | `exterior` | 🏠 외장 공사 |
| 23 | `metal` | 🔧 금속 공사 |
| 24 | `window` | 🪟 창호 공사 |
| 25 | `insulation` | 🌡️ 단열 공사 |
| 26 | `thermal` | 📊 열관류율 |
| 27 | `waterproof` | 💧 방수·타일 |
| 28 | `electric` | ⚡ 전기·통신·소방 |
| 29 | `hvac` | 🔥 난방 설비·방통 |
| 30 | `interior` | 🛋️ 내장 공사 |
| 31 | `painting` | 🎨 도장·도배·필름 |
| 32 | `furniture` | 🪑 가구 공사 |
| 33 | `cleanup` | 🧹 준공 청소 |
| 34 | `Inspection` | 📋 준공관련검토사항 |
| 35 | `certs` | 📜 자재 인증서·성적서 |
| 36 | `ending` | 🏁 엔딩 |

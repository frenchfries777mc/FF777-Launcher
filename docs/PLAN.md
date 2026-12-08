# FF777 Client — 기획서 v0.3

> 범위: **A. Fabric 모드 기반 클라이언트** + **B. 전용 런처**
> 상태: 구현 중 (M0~M7 완료, M4 실계정 확인은 Microsoft 승인 대기)
> 최종 수정: 2026-12-07 · M7(1.20.4·1.16.5·1.8.9 멀티 버전) 반영 · M6(통계·PvP·브릿징 모듈, 모듈 설정 화면, 서버 규칙 프리셋) 반영 · M5(콘텐츠 브라우저·성능 프리셋·크래시 도우미) 반영 · v0.2 → v0.3: 1차 지원 버전 확정, 소스 공개(MIT), 남은 결정 사항 확정

---

## 0. 확정된 결정 사항

| 항목 | 결정 | 이 문서에 반영된 위치 |
|---|---|---|
| 이름 | **FF777 Client** (mod id `ff777client`, 패키지 `dev.ff777`) | 전체 |
| 디자인 | **하양(주색) + 파랑(보조색) + 금색(포인트)** | §3 |
| 지원 버전 | **모두 지원**(런처) · 모드 1차 버전 **26.3 · 1.20.4 · 1.16.5 · 1.8.9** | §2 |
| 대상 OS | **Windows, Linux** (macOS 제외) | §7 |
| 배포 | **공개 배포 · 소스 공개(MIT)** · 초기 베타는 코드 서명 없음 | §7 |
| 런처 UI | **① Java + Swing + FlatLaf** | §6 |
| 기능 우선순위 | ① 최적화 → ② 그래픽(Iris + 셰이더) → ③ 기능(HUD 위젯·통계, PvP 보조, 브릿징 보조) → ④ 쉽고 간편함 | §4, §5 |
| 기본 구성 모드 | **Sodium + Lithium + Iris 기본 ON**, 나머지는 성능 프리셋에서 선택 | §4.1 |
| 브릿징 가장자리 표시 | **보류** (구현하지 않음, 추후 재검토) | §4.3 |
| MS 로그인 | 승인 신청 가이드 작성 → `docs/MS_AUTH_GUIDE.md` | §7 |

---

## 1. 목표와 비목표

### 목표
1. **최적화**: 설치만 해도 바닐라보다 FPS가 크게 오르는 상태. Sodium 계열을 버전에 맞춰 자동으로 구성합니다.
2. **그래픽**: Iris와 셰이더를 클릭 한 번으로 설치하고 바로 켤 수 있게 합니다.
3. **기능**: 원하는 정보(좌표, 통계 등)를 골라 화면에 배치하는 HUD 위젯 시스템과, 공정한 범위 안의 PvP·브릿징 보조 기능을 제공합니다.
4. **쉽고 간편함**: 로그인 → 버전 선택 → 실행. 자바, 모드, 셰이더 설치를 사용자가 신경 쓸 필요가 없게 합니다.

### 비목표: 공정성 원칙
**"화면에 이미 있는 정보를 보기 좋게 보여주는 것"은 OK, "조작을 자동화하거나 게임 규칙을 바꾸는 것"은 NO.**

공개 배포 클라이언트가 이 원칙을 지키지 않으면 사용자가 서버에서 차단되고, 클라이언트 자체가 블랙리스트에 오릅니다. 그래서 아래 기능은 **어떤 형태로도 넣지 않습니다.**

| 분류 | 제외 기능 (예시) |
|---|---|
| PvP | 킬오라, 에임 어시스트, 리치 연장, 오토클릭커, 넉백 감소(Velocity), 히트 딜레이 제거, 자동 무기/토템 교체 |
| 브릿징 | 스캐폴드, 자동 설치, 자동 웅크리기(Eagle/SafeWalk), Fast Place, 자동 점프 브릿지 |
| 기타 | X-ray, ESP/벽 너머 플레이어 표시, 플라이, 노폴 |

그 밖의 비목표:
- 렌더링 엔진을 직접 만들지 않습니다. 최적화는 검증된 모드(Sodium 등)를 **설치 시점에 Modrinth에서 받아서** 씁니다.
- Minecraft 코드나 에셋, 서드파티 모드나 셰이더를 **우리 배포물에 포함하지 않습니다**(EULA와 각 라이선스).

---

## 2. 버전 지원 전략: "모두 지원"을 현실적으로

### 2.1 조사 결과 (2026-12-06 실측)

| 항목 | 지원 범위 |
|---|---|
| Mojang 정식 릴리스 | **103개** (1.0 ~ 26.3) |
| Fabric (공식) | 1.14 ~ 26.3, 48개 |
| Legacy Fabric | 1.3.1 ~ 1.13.2, 36개 (**1.8.9 포함**, Legacy Fabric API 있음) |
| **Sodium** | **1.16.3+** (1.8.9 없음) |
| **Iris** | **1.16.5+** (1.8.9 없음) |
| Lithium | 1.16.2+ |
| Mojang Java 런타임 | jre-legacy(8), alpha(16), beta/gamma(17), delta(21), epsilon(25) → 모든 버전 자동 대응 가능 |

### 2.2 결론
**런처는 모든 버전을 지원할 수 있지만, FF777 모드의 전체 기능은 모든 버전에 줄 수 없습니다.**

- 버전마다 게임 내부 코드가 달라서 모드는 버전별로 따로 만들고 테스트해야 합니다. 103개 버전 전부는 유지보수가 불가능합니다.
- 최적화(Sodium)와 셰이더(Iris)는 **1.16.5 미만에는 존재하지 않습니다.**

그래서 다음과 같이 계층을 나눕니다.

| 계층 | 대상 버전 | 런처 실행 | FF777 모드 | 최적화 | 셰이더 |
|---|---|---|---|---|---|
| **Tier 1** (1차 지원) | **26.3**(최신) · **1.20.4** · **1.16.5** | ✅ | ✅ 전체 기능 | ✅ Sodium·Lithium | ✅ Iris |
| **Tier PvP** (1차 지원) | **1.8.9** (Legacy Fabric) | ✅ | ✅ HUD·PvP 기능 | ⚠️ 제한적 (§4.1) | ❌ |
| **Tier 2** (추후 확장) | 1.21.11 · 1.20.1 · 1.19.4 · 1.18.2 등 수요에 따라 | ✅ | 추후 | ✅ | ✅ |
| **Tier 3** (실행만) | 그 외 모든 버전 (1.0 ~) | ✅ 바닐라 / Fabric / Legacy Fabric | ❌ | ❌ | ❌ |

※ "1.16"은 **1.16.5**로 확정했습니다. 1.16 라인에서 Sodium·Iris·Lithium이 모두 지원되는 유일한 패치입니다(Iris 최소 1.16.5).

- **최신 버전 추종**: 새 정식 버전(예: 26.4)이 나오면 Tier 1의 "최신" 자리를 교체합니다. 직전 버전은 Tier 2로 내립니다.
- **1차 4개 버전 구현 순서**: 26.3 → 1.20.4 → 1.16.5 → 1.8.9 (§9 마일스톤).
- **빌드 도구 차이**: 26.x는 비난독화라 Loom `net.fabricmc.fabric-loom`(리매핑 없음)을 쓰고, 1.20.4·1.16.5는 난독화 버전이라 리매핑하는 `fabric-loom` + Mojang 공식 매핑을 씁니다. 1.8.9는 Legacy Fabric 툴체인 + Java 8입니다. → 버전마다 하위 프로젝트를 둡니다.

### 2.3 멀티 버전 기술 구조
- **`core` 모듈** (Minecraft 의존성 없음, **Java 8 바이트코드**): 모듈 모델, 설정, HUD 레이아웃 계산, 테마 색상, 설정 저장, 통계 계산. 1.8.9(Java 8)부터 26.x까지 공유합니다.
- **`mod-modern`** (26.3 · 1.20.4 · 1.16.5): 버전별 하위 프로젝트 + 공유 코드. 지원 버전이 늘어나면 **Stonecutter**(멀티 버전 전처리기) 도입을 검토합니다. 버전별 차이는 얇은 어댑터 계층(그리기, 입력, 화면)에 가둡니다.
  - 구버전도 **Mojang 공식 매핑**으로 빌드해서 26.x(비난독화)와 이름 차이를 최소화합니다.
- **`mod-legacy`** (1.8.9): Legacy Fabric 별도 서브프로젝트입니다. `core`를 공유합니다.
- **CI 빌드 매트릭스**: 지원 버전마다 빌드하고 Xvfb에서 실행 스모크 테스트를 돌립니다.

---

## 3. 디자인 시스템

### 3.1 색상 토큰

| 토큰 | 역할 | 값 (초안) | 사용처 |
|---|---|---|---|
| `white-0` | **주색**: 배경 | `#FFFFFF` | 런처 메인 배경, 인게임 HUD 텍스트 |
| `white-1` | 보조 배경 | `#F4F7FB` | 카드, 사이드바, 입력창 |
| `line` | 구분선 | `#E2E8F0` | 테두리 |
| `ink` | 본문 텍스트 | `#0F172A` | 흰 배경 위 텍스트 |
| `ink-muted` | 보조 텍스트 | `#64748B` | 설명, 캡션 |
| `blue-500` | **보조색**: 기본 동작 | `#2563EB` | 링크, 선택 상태, 토글 ON, 진행 바 |
| `blue-700` | 보조색 진하게 | `#1D4ED8` | hover/pressed |
| `blue-900` | 남색 | `#0B1B3F` | 인게임 HUD 패널 배경(반투명) |
| `gold-500` | **포인트** | `#E0A100` | **PLAY 버튼**, 로고 "777", 중요 수치 강조 |
| `gold-300` | 포인트 밝게 | `#FFD25A` | hover, HUD 하이라이트 |
| `danger` / `success` | 상태 | `#DC2626` / `#16A34A` | 오류, 완료 |

**대비(접근성) 규칙**
- 금색은 흰 배경 위 **글자색으로 쓰지 않습니다**. 대비가 약 2:1이라 읽기 어렵습니다. 금색은 **면(버튼 채움)·아이콘·테두리**에만 쓰고, 금색 면 위 글자는 `ink`(대비 약 9:1)로 씁니다.
- 파랑 `#2563EB`는 흰 배경 위 텍스트로 대비 약 5.2:1이라 사용 가능합니다(WCAG AA 충족).
- 인게임 HUD는 게임 화면이 밝을 수도 있으므로 **흰 글자 + 반투명 남색 패널**을 기본으로 합니다. 강조 수치는 `gold-300`, 활성 표시는 `blue-500`입니다.

### 3.2 그 밖의 요소
- **로고**: "FF" 흰색/남색 + "777" 금색 워드마크.
- **폰트**(런처): **Pretendard** (OFL 라이선스, 한글과 영문 모두 지원, 번들 가능). 인게임은 Minecraft 기본 폰트를 씁니다.
- **런처 테마**: 라이트 테마가 기본(하양 주색)입니다. 다크 테마는 P2입니다.
- **인게임 메뉴**: 같은 토큰을 씁니다. 카드형 모듈 목록, 파란 토글, 금색 선택 강조입니다.
- 디자인 시안: M3(런처 GUI) 전에 런처와 인게임 메뉴 목업을 먼저 만들어 확인받습니다.

---

## 4. A. 클라이언트 (FF777 모드 + 자동 구성 모드 세트)

### 4.1 ① 최적화 (1순위)
**원칙: 직접 만들지 않고, 검증된 모드를 버전에 맞게 자동 조합합니다.** 런처가 설치 시점에 Modrinth에서 받습니다.

| 모드 | 효과 | 지원 버전 | 라이선스 |
|---|---|---|---|
| **Sodium** | 렌더링 대폭 향상 (FPS 2~5배) | 1.16.3+ | Polyform Shield (재배포 제한 → **Modrinth에서 직접 받음**) |
| **Lithium** | 게임 로직(틱) 최적화 | 1.16.2+ | LGPL-3.0 |
| FerriteCore | 메모리 사용량 감소 | 확인 예정 | MIT |
| EntityCulling | 보이지 않는 엔티티 렌더링 생략 | 1.8.9 포함 | 커스텀 (확인 필요) |
| ImmediatelyFast / ModernFix | 추가 렌더링, 로딩 최적화 | 버전별 확인 | 확인 필요 |

- **성능 프리셋**: 저사양 / 균형 / 고사양. Sodium 설정, 렌더 거리, 파티클 등을 한 번에 적용합니다.
- **호환성 매트릭스**: 모드마다 "어느 버전에 어느 모드 버전" 표를 런처가 Modrinth API로 자동 결정합니다. 검증된 조합은 고정해서(pin) 갑작스러운 깨짐을 막습니다.
- **1.8.9 (Tier PvP)**: Sodium이 없습니다. EntityCulling 등 1.8.9용 경량 최적화와 FF777 자체 최적화(예: 메뉴 FPS 제한)를 조사해야 합니다. **OptiFine은 라이선스상 번들·자동 다운로드가 불가**합니다. 사용자가 직접 받도록 안내만 할 수 있습니다.

### 4.2 ② 그래픽 (2순위)
- **Iris** 자동 설치 (1.16.5+, Sodium과 함께 동작).
- **셰이더 브라우저**(런처): Modrinth 셰이더 카테고리(**1,144개**)에서 검색하고 미리보기를 본 뒤 클릭 한 번으로 `shaderpacks/`에 설치합니다.
  - 추천 목록: Complementary Reimagined/Unbound, BSL, Photon 등 다운로드 상위권입니다.
  - 셰이더는 **대부분 재배포 금지 라이선스**라서 우리가 미러링하지 않고 항상 Modrinth에서 받습니다.
- **셰이더 성능 등급 표시**(가벼움/보통/무거움)와 PC 사양에 맞춘 추천.
- **리소스팩 브라우저**: 셰이더와 같은 방식입니다(P1).
- 인게임: FF777 메뉴에서 셰이더 ON/OFF와 Iris 설정 바로가기를 제공합니다.

### 4.3 ③ 기능 (3순위)

#### (a) HUD 위젯 시스템: "골라서 화면에 표시"
- 위젯 **카탈로그**에서 켜고 끄고, **HUD 편집기**에서 드래그로 배치합니다(스냅, 정렬 가이드, 크기 조절).
  - 2026-12-08 편집기 개선(사용자 요청 "HUD 배치 편하고 쉽게"): 드래그 시작 때 다른 위젯을 현재 자리에 고정(자동 배치 재정렬로 튀지 않음), 화면 가장자리·중앙선·다른 위젯 가장자리/중심/바로 옆(간격 2)에 4px 이내면 붙는 자석 정렬과 금색 안내선(`widget/SnapGuides`, 테스트 5개), 겹침 빨간 테두리, 마우스 올리면 이름표, 위젯 우클릭 메뉴(설정·숨기기), 편집기 안 위젯 목록(켜기/끄기, 스크롤), 되돌리기(최대 50단계, 위치·켜짐 상태). 고정된 위젯이 있을 때 새로 켠 위젯은 겹치지 않게 화면 가운데에 놓음.
  - 2026-12-08 위젯 크기 조절(사용자 요청 "크기 조절도 해줘"): 편집기에서 위젯 위 마우스 휠로 50~200%(10% 단위). `HudWidget.scale`(1이 아닐 때만 `scale`로 저장), `renderAt`이 `Canvas.pushTransform/popTransform`으로 그림(26.3 Matrix3x2fStack, 1.20.4 PoseStack, 1.16.5 RenderSystem, 1.8.9 GlStateManager). 배치 계산은 확대된 크기 사용. 같은 위젯 휠 연속 1.5초 이내는 되돌리기 한 단계, 우클릭 "크기 100%로", 초기화는 크기도 되돌림, 이름표에 "· NN%". 테스트 4개(`WidgetScaleTest`). 4개 버전 게임 안 확인.
- 위젯마다 설정: 색상(테마 토큰 기본), 배경 ON/OFF, 크기, 표시 형식.
- **레이아웃 프리셋**: PvP / 건축 / 생존 / 최소. 내보내기·가져오기(공유 코드)도 지원합니다.

| 분류 | 위젯 | 우선순위 |
|---|---|---|
| 기본 정보 | FPS, 좌표(XYZ + 방향), 핑, 시계, 바이옴, 서버 주소 | P0 |
| 입력 | 키스트로크(WASD·스페이스·마우스), CPS | P0 |
| 장비 | 갑옷·손 아이템 내구도, 화살·블록 개수 | P0 |
| 효과 | 포션 효과·남은 시간 | P1 |
| **통계** | 세션 플레이 시간, 이동 거리, 설치·파괴 블록 수, 최고·평균 속도, 사망 수 | P1 |
| 기타 | 나침반 바, 속도계, 메모리 사용량, TPS 추정 | P2 |

#### (b) PvP 보조 (공정성 원칙 안에서)

| 기능 | 설명 | 우선순위 |
|---|---|---|
| 콤보 카운터 | 연속 타격 수 | P1 |
| 리치 표시 | 마지막 타격 거리 **표시만** (연장 아님) | P1 |
| 히트 표시 | 타격 시 크로스헤어·색상 피드백 | P1 |
| 크로스헤어 편집기 | 모양·색·크기 커스텀 | P1 |
| 히트박스 표시 | 바닐라 F3+B 기능을 메뉴에서 토글 | P1 |
| 낮은 불꽃·방패 시야 | 화면을 가리는 효과 축소 (시각 옵션) | P2 |
| 쿨다운·토템·내구도 경고 | 공격 쿨다운 표시, 장비 위험 알림 | P1 |
| 줌 | 확대 (스크롤로 배율 조절) | P0 |
| 1.7 애니메이션 | 1.8.9 전용, 시각 효과만 | Tier PvP |

#### (c) 브릿징 보조 (공정성 원칙 안에서)

| 기능 | 설명 | 우선순위 |
|---|---|---|
| 블록 카운터 | 손·인벤토리의 남은 블록 수, 부족 경고 | P1 |
| BPS(초당 블록) 속도계 | 브릿징 속도 측정, 개인 기록 | P1 |
| 블록 외곽선 커스텀 | 바라보는 블록의 외곽선 색·두께 | P1 |
| 연습 통계 | 세션별 브릿징 거리, 속도, 실패(낙하) 기록 | P2 |
| ⚠️ 가장자리 표시 | 블록 끝에 다가갈 때 시각 경고 | **보류**: 자동 웅크리기와 기능상 가까워 서버에 따라 금지일 수 있음. 넣더라도 기본 OFF + 서버 정책 적용 |

#### (d) 서버 정책 존중 장치
- **서버별 기능 제한 목록**: 주요 서버(예: Hypixel)의 허용 모드 규칙 프리셋. 해당 서버에 접속하면 문제 소지가 있는 모듈을 자동으로 끕니다.
- 장기적으로는 서버가 FF777에 "이 기능은 끄라"고 알려줄 수 있는 **플러그인 채널 API**를 제공합니다(Lunar 방식, P2).

### 4.4 모드 내부 구조 (요약)
- 모듈 시스템(`Module` → `HudModule`), `ModuleManager`가 Fabric HUD 요소 하나로 일괄 렌더링합니다.
- 설정은 `config/ff777client.json`(Gson)에 저장합니다. 깨진 파일은 백업한 뒤 기본값으로 되돌립니다.
- 위치는 상대 좌표 `(relX, relY) ∈ [0,1]`로 저장해서 해상도나 GUI 배율이 바뀌어도 유지됩니다.
- 믹스인은 최소화합니다(`@Inject` 위주, 꼭 필요한 곳만 MixinExtras `@WrapOperation`·`@ModifyArgs`, `@Overwrite` 금지). Sodium, Iris와 함께 구동해서 호환성을 테스트합니다.
- 26.3 기준으로 확인한 API는 부록 A에 있습니다.

---

## 5. B. 런처

### 5.1 ④ 쉽고 간편함 (핵심 UX)
**목표: 처음 실행부터 게임 접속까지 클릭 3번** (로그인 → 버전 선택 → PLAY).

1. **자동 Java**: Mojang 런타임(8/16/17/21/25)을 버전에 맞춰 자동으로 받습니다. 사용자는 Java를 설치하지 않아도 됩니다.
2. **원클릭 구성**: 버전을 고르면 Fabric, FF777 모드, 최적화 세트, Iris가 자동으로 설치됩니다(Tier에 따라 다름).
3. **Modrinth 통합 브라우저**: 모드, 셰이더, 리소스팩을 검색하고 설치합니다. 의존성 자동 설치, 버전 호환 필터, 업데이트 알림을 지원합니다.
4. **인스턴스(프로필)**: "PvP 1.8.9", "최신 + 셰이더"처럼 버전, 모드 세트, 설정을 묶습니다. 저장 데이터는 분리합니다.
5. **크래시 도우미**: 크래시 로그를 분석해서 "어떤 모드가 원인인지"를 쉬운 말로 알려주고 해결책(해당 모드 끄기 등)을 버튼으로 제공합니다.
6. **가져오기**: 공식 런처의 `.minecraft`(월드, 리소스팩, 설정)를 가져옵니다(P1).
7. **자동 업데이트**: 런처, FF777 모드, 구성 모드 세트를 자동으로 갱신합니다.
8. **한국어/영어 UI**.

### 5.2 기능 목록 (우선순위)

| 우선순위 | 기능 |
|---|---|
| P0 | 설치 파이프라인: 버전 매니페스트 → 라이브러리(OS 규칙, natives), 에셋, client.jar, **SHA-1 검증**, 병렬 다운로드, 이어받기 |
| P0 | 자동 Java 런타임 (Mojang java-runtime 매니페스트) |
| P0 | 로더 통합: Fabric meta / **Legacy Fabric meta** 프로필 병합 |
| P0 | Modrinth 연동: 버전에 맞는 모드 해석, 의존성, 고정(pin)된 검증 조합 |
| P0 | 실행: `arguments` 규칙/치환, 구버전 `minecraftArguments` 형식, 메모리 자동 추천, 실시간 로그 |
| P0 | Microsoft 로그인 (디바이스 코드 → Xbox Live → XSTS → Minecraft 토큰 → 소유권 확인) |
| P0 | 토큰 보안 저장 (Windows DPAPI / Linux 키링(Secret Service), 없으면 본인 전용 파일) |
| P1 | 인스턴스 관리, 다중 계정, 셰이더·리소스팩 브라우저, 크래시 도우미, 가져오기 |
| P1 | 런처 자체 업데이트 (서명된 매니페스트) |
| P2 | 뉴스·패치노트, 다크 테마, 스킨 미리보기 |
| 개발용 | 오프라인 계정 (릴리스 빌드에서는 숨김) |

### 5.3 데이터 위치
```
Windows: %APPDATA%\FF777Launcher\     Linux: ~/.local/share/ff777-launcher/
├── runtime/          Java 런타임 (버전별)
├── libraries/ assets/ versions/     (인스턴스 간 공유 캐시)
└── instances/<이름>/  (mods/, shaderpacks/, resourcepacks/, config/, saves/ …)
```

---

## 6. 전체 아키텍처

```
ff777-client/                       (Gradle 멀티 프로젝트)
├── core/            공유 로직 · Java 8 바이트코드 · Minecraft 의존성 없음
│                    (모듈/설정 모델, 레이아웃, 테마 토큰, 통계 계산)
├── mod-modern/      Fabric 26.3 · 1.20.4 · 1.16.5 (버전별 하위 프로젝트, 공통 코드는 core + 공유 소스셋)
├── mod-legacy/      Legacy Fabric 1.8.9
├── launcher-core/   설치·인증·Modrinth·실행 로직 (Java 25, UI 무관 → 테스트 가능)
├── launcher-app/    Swing + FlatLaf UI (디자인 토큰 적용)
├── docs/
└── .github/workflows/   빌드 매트릭스, 릴리스
```
※ 실제 저장소는 버전별 모드를 `mod/<버전>` 하위 프로젝트로 둡니다: `mod/v26_3`, `mod/v1_20_4`, `mod/v1_16_5`, `mod/v1_8_9`(M7). 공유 코드는 `core` 하나이고, 버전별 프로젝트는 어댑터(그리기·입력·화면·게임 정보)와 믹스인만 가집니다(부록 H).

**흐름**
```
[런처] ─ MS 인증 ─→ Xbox/XSTS ─→ Minecraft 서비스(토큰, 프로필)
   ├─ Mojang 메타 → client.jar, 라이브러리, 에셋, Java 런타임
   ├─ Fabric / Legacy Fabric 메타 → 로더 프로필 병합
   ├─ Modrinth → Fabric API, Sodium, Lithium, Iris, (사용자가 고른) 셰이더·모드
   ├─ FF777 모드 jar (런처에 포함 또는 업데이트 서버에서 받음)
   └─ 실행 → 로그 수집 → (크래시 시) 크래시 도우미
```
FF777 모드는 런처 없이도 동작합니다(Prism, 공식 런처 등에서도 사용 가능).

---

## 7. 공개 배포: 법·정책·보안·운영

| 항목 | 내용 | 필요한 조치 |
|---|---|---|
| **MS 로그인 승인** | Azure 앱 등록(클라이언트 ID)과 별도로, **Minecraft API 사용 승인 신청**이 필요합니다. 승인 전에는 공개 사용자 로그인이 불가능합니다. | 🔴 **사용자가 직접 신청 (리드타임 있음, 지금 시작 권장)** → `docs/MS_AUTH_GUIDE.md` |
| **Windows 코드 서명** | **초기 공개 베타는 서명 없이 배포**하고 정식 출시 전에 도입합니다. 서명하지 않은 exe는 SmartScreen 경고와 백신 오탐이 잦습니다. 런처는 다운로드와 프로세스 실행을 해서 오탐 위험이 더 큽니다. | OV 인증서 또는 Azure Trusted Signing (비용 발생) |
| 설치 파일 | Windows: `jpackage` → MSI/EXE (Java 내장) · Linux: **AppImage** + `.deb` (+ `.rpm` 선택) | M8 |
| 업데이트 배포 | GitHub Releases + **서명된 업데이트 매니페스트**(Ed25519) | M8 |
| EULA | Minecraft 코드·에셋 재배포 금지 → 항상 Mojang 서버에서 받습니다 | 설계에 반영됨 |
| 서드파티 라이선스 | Sodium(Polyform Shield), 셰이더(대부분 재배포 금지) → **번들 금지, Modrinth에서 직접 받기**. OptiFine은 자동 다운로드 불가 | 설계에 반영됨 |
| 브랜드 | 이름에 "Minecraft"를 쓰지 않음 ✓. Mojang 브랜드·사용 가이드라인(수익화 포함)을 준수 | 유료 코스메틱 등을 할 경우 재검토 |
| 개인정보 | 계정 토큰을 다루므로 **개인정보처리방침** 필요. 크래시 리포트 전송은 옵트인 | ✅ `PRIVACY.md` 작성(2026-12-07). 기능이 바뀌면 함께 고침 |
| 소스 공개 | **MIT 라이선스로 공개** (확정). 서드파티 모드·셰이더는 포함하지 않으므로 라이선스 충돌 없음 | `LICENSE` |
| 토큰 보안 | OS 키체인 저장, 로그 마스킹 | P0 |
| 공급망 | 모든 다운로드 해시 검증, HTTPS 전용 | P0 |

---

## 8. 테스트 전략

| 계층 | 방법 |
|---|---|
| core / launcher-core | 단위 테스트: 규칙 평가, 인자 치환, 프로필 병합, Modrinth 해석, 해시 검증, 레이아웃 계산 |
| 설치 통합 | 버전 표본(26.3 / 1.20.1 / 1.8.9 / 1.7.10 / 1.0)으로 실제 설치 파이프라인을 헤드리스로 실행 |
| 모드 E2E | **Xvfb + Mesa**에서 실제 게임 실행 → 월드 진입 → **HUD 스크린샷 자동 캡처** |
| 호환성 | Sodium + Iris + Lithium + 셰이더 1종을 함께 구동 |
| 런처 GUI | Xvfb에서 스크린샷으로 디자인 확인 |
| 실기기 | Windows 실기기 최종 확인 (사용자) |

---

## 9. 마일스톤

사용자 우선순위(최적화·그래픽 > 기능 > 간편함)를 반영했습니다. 최적화와 그래픽은 **런처의 자동 구성**으로 실현되므로 런처 코어를 일찍 시작합니다.

| 단계 | 내용 | 완료 기준 |
|---|---|---|
| **M0** ✅ | 저장소와 빌드 골격, 환경 확인, 이름 변경 | `./gradlew build` 통과 (**완료**) |
| **M1** ✅ | `core` + 26.3 모드 핵심: 모듈 시스템, 설정, 인게임 메뉴(디자인 토큰), HUD 편집기, P0 위젯, 줌 | Xvfb 게임 화면에 HUD가 보이는 스크린샷 (**완료**: 로컬 서버 접속 상태에서 HUD·메뉴·편집기·저장 확인, core 테스트 12개 통과) |
| **M2** ✅ | `launcher-core` CLI: 모든 버전 바닐라 설치·실행, 자동 Java, Fabric/Legacy Fabric, **Modrinth로 Sodium·Lithium·Iris 자동 구성**, 오프라인 실행 | CLI로 26.3 + FF777 + Sodium + Iris 실행 스크린샷, 1.8.9·1.0 바닐라 실행 (**완료**: 26.3 서버 접속·HUD 확인, 1.20.4·1.16.5 Fabric, 1.8.9 Legacy Fabric·바닐라, 1.0 바닐라 메인 메뉴 확인, 단위 테스트 21개) |
| **M3** ✅ | 디자인 시안 → `launcher-app` GUI: 홈(PLAY), 버전·인스턴스, 진행률, 로그, 설정 | GUI 스크린샷, GUI로 설치·실행 (**완료**: GUI로 1.20.4 인스턴스 생성·실행, 진행률·실시간 로그·비정상 종료 안내 확인, 한국어/영어 화면) |
| **M4** 🟡 | Microsoft 로그인 + 토큰 보안 저장 | 실계정 로그인 (승인 받은 뒤, 사용자 기기) (**구현 완료, 실계정 확인은 승인 대기**: 실제 Microsoft 디바이스 코드 발급, 가짜 서비스로 전체 흐름·오류 처리 테스트 11개, GNOME 키링 저장·삭제 확인, GUI 로그인·계정 전환·로그아웃·재로그인 안내) |
| **M5** ✅ | 셰이더·리소스팩·모드 브라우저, 성능 프리셋, 크래시 도우미 | GUI로 검색·미리보기·설치·업데이트·삭제, 프리셋 적용, 실제 크래시에서 원인 안내와 해결 버튼 (**완료**: Modrinth 실검색·설치(의존성·Iris 자동), 해시로 업데이트 확인, 26.3 게임에 저사양 프리셋 적용 후 메인 메뉴 확인, 1.20.4에 26.3용 Sodium을 넣어 낸 실제 크래시 → 도우미가 "Sodium은 다른 Minecraft 버전용" 안내 → "모드 업데이트 확인" → 업데이트 → 정상 실행까지 GUI로 확인, 코어 테스트 69개) |
| **M6** ✅ | P1 기능: 통계 위젯, PvP·브릿징 보조, 서버 정책 프리셋 | 인게임에서 각 기능 동작 확인 (**완료**: 로컬 서버에서 돼지를 때려 콤보 4·리치 2.17 m·적중 색 확인, Speed II 질주 7.86 b/s(바닐라 계산값과 일치)·재시작 후 기록 유지, 설치 1/파괴 2가 인벤토리 변화와 일치, 내구도 경고·토템 알림(남은 2개), 메뉴에서 히트박스 켜기, 크로스헤어 설정 화면에서 바꾼 값이 미리보기와 설정 파일에 즉시 반영, 사용자 규칙 서버에 접속하자 "리치 표시 꺼짐" 알림과 메뉴의 "이 서버에서 꺼짐" 표시, 코어 테스트 32개) |
| **M7** ✅ | 1차 멀티 버전: **1.20.4 → 1.16.5 → 1.8.9** (어댑터 계층 구현, 버전별 Xvfb 스모크 테스트) | 4개 버전 모두 HUD 스크린샷 + 런처로 실행 (**완료**: 1.20.4는 로컬 서버에서 콤보 4·내구도·효과·히트박스·크로스헤어·금색 블록 테두리, 1.16.5는 싱글플레이에서 리치 2.00 m·콤보·파괴·메뉴, 1.8.9는 싱글플레이에서 콤보 3·리치 1.99 m·설치/파괴 1/1·효과·메뉴 스크롤·조작 설정의 "FF777 메뉴 열기" 키 확인. 런처 CLI로 26.3·1.20.4(Sodium·Iris·Lithium 포함)·1.16.5·1.8.9(Legacy Fabric) 인스턴스를 설치·실행해 모두 HUD 확인, GUI 새 인스턴스에서 1.8.9를 고르면 Legacy Fabric + FF777 모드만 설치됨을 확인, 코어 테스트 33개) |
| **M8** | 공개 배포 준비: 설치 파일(MSI/AppImage/deb), 코드 서명, 자동 업데이트, 개인정보처리방침 → **공개 베타** | |

병렬로 할 일: **MS 로그인 승인 신청(사용자)**은 지금 시작하는 것을 권장합니다.

---

## 10. 리스크

| 리스크 | 영향 | 대응 |
|---|---|---|
| 지원 버전 증가에 따른 유지보수 부담 | 업데이트마다 작업량 폭증 | 계층화, `core` 분리, Stonecutter, CI 매트릭스, 저사용 버전 정리 정책 |
| MC 업데이트(26.4 RC 단계)로 API 변경 | 빌드 깨짐 | 믹스인 최소화, 어댑터 계층에 버전 차이 격리 |
| MS 승인 지연 | 공개 로그인 불가 | 조기 신청, 개발 중에는 오프라인 모드 |
| 백신 오탐 / SmartScreen | 신뢰 하락, 설치 이탈 | 코드 서명, 소스 공개, 주요 백신사에 오탐 신고 |
| 서드파티 모드의 라이선스·버전 변경 | 자동 구성 실패 | 검증 조합 고정(pin), 실패 시 대체 조합 |
| 1.8.9 최적화 공백 | PvP 유저 만족도 | 1.8.9용 경량 최적화 조사, 자체 최적화 |
| 서버 정책 위반 오해 | 사용자 차단, 평판 | 공정성 원칙, 서버별 제한 프리셋, 위험 기능 기본 OFF |
| 소프트웨어 렌더링 테스트의 한계 | 셰이더 등 실제 GPU 동작 차이 | Windows 실기기 최종 확인 |

---

## 11. 결정 기록

| # | 항목 | 결정 (2026-12-06) |
|---|---|---|
| 1 | 1차 지원 버전 | 26.3 · 1.20.4 · 1.16.5 · 1.8.9 |
| 2 | 소스 공개 | 공개, MIT |
| 3 | 코드 서명 | 초기 베타는 서명 없이, 정식 출시 전에 도입 |
| 4 | MS 로그인 승인 | 가이드 작성 (`docs/MS_AUTH_GUIDE.md`), 신청은 사용자 본인 |
| 5 | 기본 구성 모드 | Sodium + Lithium + Iris 기본 ON |
| 6 | 브릿징 가장자리 표시 | 보류 |

### 아직 열려 있는 것
- 소스를 올릴 GitHub 저장소
- 런처 업데이트 배포처: GitHub Releases로 충분한지 (공개 베타 전 결정)

---

## 부록 A. 26.3 API 확인 결과 (M1 구현 근거)

| 용도 | 26.3 API |
|---|---|
| HUD 그리기 | `GuiGraphicsExtractor` (구 `GuiGraphics`), `extractRenderState(...)`. 글자색은 ARGB(알파 포함) |
| HUD 요소 등록 | Fabric `HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, …)` |
| 키 매핑 | `KeyMapping(String, int, KeyMapping.Category)` + `KeyMappingHelper.registerKeyMapping` |
| 키 카테고리 | `KeyMapping.Category.register(Identifier)` → 번역 키 `key.category.<ns>.<path>` |
| 화면 열기 | `mc.gui.setScreen(screen)` / `mc.gui.screen()` |
| F1(HUD 숨김) | `mc.gui.hud.isHidden()` |
| FOV(줌 연결 지점) | `Camera.calculateFov(float)` (private, `Camera.update`에서 매 프레임 호출) |
| 마우스 입력(CPS, 줌 스크롤) | `MouseHandler.onButton(long, MouseButtonInfo, int)`, `onScroll(long, double, double)` |
| 화면 마우스 이벤트 | `mouseClicked(MouseButtonEvent, boolean)`, `mouseDragged(MouseButtonEvent, double, double)`, `mouseReleased(MouseButtonEvent)` |
| 버튼 | `Button.builder(Component, OnPress).bounds(x, y, w, h).build()`, `Tooltip.create(Component)` |
| 빌드 | MC 26.3, Java 25, Loader 0.20.1, Fabric API 0.169.0+26.3, Loom 1.19-SNAPSHOT, Gradle 9.8.2, 믹스인 `JAVA_25` |
| 마우스 버튼 번호 | 26.x는 SDL 번호(왼쪽 1, 가운데 2, 오른쪽 3). 어댑터 `Buttons.toCore`에서 core 규칙(0 왼쪽, 1 오른쪽, 2 가운데)으로 변환 |

## 부록 B. 헤드리스 게임 테스트 메모 (M1에서 확인)

- Xvfb `:99` + Mesa llvmpipe. SDL3가 sRGB 프레임버퍼를 요구해 GLX가 실패하므로 `SDL_VIDEO_FORCE_EGL=1` 필요. 그 밖에 `XDG_RUNTIME_DIR`, `LIBGL_ALWAYS_SOFTWARE=1`.
- 로컬 서버: `./gradlew :mod:v26_3:runServer` (eula는 사용자 동의 후 설정, `online-mode=false`, RCON 사용). 26.x 기본값인 화이트리스트를 `whitelist off`로 해제.
- 클라이언트: `./gradlew :mod:v26_3:runClient -PquickJoin=127.0.0.1:25565`. 첫 실행 시 접근성 안내 화면에서 '계속'을 눌러야 접속 진행.
- 소리 장치·Realms 관련 오류는 컨테이너 환경 탓이며 무시해도 됩니다.

## 부록 C. 런처 코어 구현 메모 (M2에서 확인)

- 데이터 폴더: Linux `~/.local/share/ff777-launcher`, Windows `%APPDATA%\FF777Launcher` (`FF777_HOME`으로 변경). 게임 파일·라이브러리·에셋·Java는 인스턴스끼리 공유, 인스턴스마다 `instances/<이름>/minecraft` 게임 폴더.
- 버전 상속: 로더 프로필(자식)이 같은 `group:artifact[:classifier]`를 가진 바닐라(부모) 항목을 대체합니다(Legacy Fabric의 LWJGL 교체). **한 파일 안의 같은 이름은 지우면 안 됩니다**: 1.13~1.18은 같은 LWJGL 이름을 클래스패스용과 네이티브용으로 두 번 씁니다.
- 26.x는 `arguments.default-user-jvm`(메모리·GC 기본값)과 `os.versionRange` 규칙을 씁니다. Java가 Windows 버전을 빌드 번호 없이 "10.0"으로 알려 주므로 최신 빌드로 간주합니다.
- 로그: Mojang log4j 설정(1.7~1.18의 Log4Shell 차단 포함)을 적용하고, XML 로그를 읽기 쉬운 줄로 바꿉니다.
- Modrinth: 정식(release) 우선, 없으면 베타, 그다음 알파. 필수 의존성 자동 설치. 모든 다운로드는 SHA-1/SHA-512 검증, 원격 데이터의 경로는 폴더 밖으로 나가지 못하게 검사(zip slip 방지).
- 오프라인 계정은 `FF777_DEV=1`일 때만 허용(릴리스 빌드 차단). 1.16.4 이상은 정식 로그인 없이 멀티플레이 버튼이 비활성화되는데, 게임의 정상 동작입니다.
- Linux에서 LWJGL 2 버전(1.12.2 이하)은 `xrandr` 도구가 없으면 시작 직후 멈춥니다. 런처가 실행 전에 경고합니다.

## 부록 D. 런처 GUI 구현 메모 (M3)

- `launcher-app` 모듈: Swing + FlatLaf 3.8(FlatLightLaf, 강조색 `#2563EB`). 컴포넌트는 직접 그려서 흰색(주)·파랑(보조)·금색(포인트) 디자인을 OS와 관계없이 똑같이 보여 줍니다. Linux에서는 FlatLaf 창 테두리를 씁니다.
- 글꼴: Pretendard 1.3.9(Regular/SemiBold/Bold, OFL 1.1). npm 레지스트리의 공개 패키지를 받아 SHA-512로 검증한 뒤 포함했습니다. 로그 화면만 고정폭 글꼴을 씁니다.
- 언어: `lang/ko.properties`, `lang/en.properties`. 시스템 언어를 따르고 설정에서 바꿀 수 있습니다(다시 시작 후 적용). 엔진이 보내는 영어 진행 메시지는 `StageText`가 번역합니다. 두 언어의 키가 같은지 테스트로 확인합니다.
- 작업은 백그라운드 스레드 하나에서 차례로 실행하고, 화면 갱신은 Swing 스레드에서만 합니다. 게임 출력은 120ms마다 모아서 로그 화면에 붙입니다(최대 5000줄).
- FF777 모드 jar는 빌드할 때 런처에 함께 넣고(`bundleMods`), 지원 버전의 Fabric 인스턴스를 만들면 자동으로 설치합니다.
- 설정 파일: `<데이터 폴더>/launcher-settings.json` (언어, 선택한 인스턴스, 메모리, 게임 중 런처 동작, 개발용 오프라인 이름).
- 포커스 테두리는 키보드로 이동할 때만 보입니다(마우스 사용자에게는 숨김). 버튼 상태는 ButtonModel 기준이라 모달 창이 열려도 눌린 모양으로 남지 않습니다.
- 정식(릴리스) 빌드에서는 Microsoft 로그인 전까지 플레이 버튼이 잠겨 있습니다. 오프라인 이름 실행은 `FF777_DEV=1`에서만 됩니다.

## 부록 E. Microsoft 로그인 구현 메모 (M4)

- 흐름: 디바이스 코드(`/consumers/oauth2/v2.0/devicecode`, 범위 `XboxLive.signin offline_access`) → Xbox Live 사용자 토큰(`RpsTicket: d=<토큰>`) → XSTS(`rp://api.minecraftservices.com/`) → `login_with_xbox` → `/minecraft/profile`. 프로필이 있어야 Java Edition 소유(또는 Game Pass)로 봅니다.
- 공개 클라이언트: 클라이언트 ID만 쓰고 시크릿은 없습니다. 개발 중에는 `FF777_MS_CLIENT_ID`로 바꿀 수 있습니다.
- 저장: `accounts.json`에는 이름·UUID·스킨 주소·저장 위치만 둡니다. Microsoft 갱신 토큰은 비밀 저장소에만 넣습니다.
  - Windows: DPAPI(사용자 계정에 묶인 암호화, 런처 전용 엔트로피 추가). 계획의 Credential Manager 대신 고른 이유: 크기 제한(2.5KB)이 없고 같은 보호 수준입니다.
  - Linux: `secret-tool`(libsecret)로 GNOME 키링·KWallet 등 Secret Service에 저장. 토큰은 명령줄이 아니라 표준 입력으로 넘깁니다.
  - 키링이 없으면 `secrets/` 폴더(700)의 파일(600)에 저장하고, 화면에 "파일에 저장됨"으로 표시합니다.
- Minecraft 토큰(24시간)은 메모리에만 두고, 실행 때마다 남은 시간이 10분 미만이면 갱신 토큰으로 새로 받습니다. Microsoft가 갱신 토큰을 바꿔 주면 새 것을 저장합니다.
- 토큰이 새지 않게: 실행 명령 로그와 게임 출력(1.7 이하는 세션 ID를 출력함)에서 토큰을 `<hidden>`으로 바꿉니다. 오류 메시지에는 오류 코드(예: AADSTS 번호)만 남깁니다.
- 오류 안내: 승인 전(403), Xbox 프로필 없음(XErr 2148916233), 지역 제한(…235), **한국 성인 인증(…236/237)**, 미성년자 가족 그룹(…238), 미보유(프로필 404), 요청 과다(429), 저장된 로그인 만료(`invalid_grant`).
- 스킨 얼굴: 프로필의 스킨을 `textures.minecraft.net`에서만 받아 캐시하고, 얼굴(8×8)과 모자 층을 겹쳐 그립니다.
- 브라우저 열기는 Microsoft·Xbox·Minecraft 주소만 허용합니다.

## 부록 F. 콘텐츠·프리셋·크래시 도우미 구현 메모 (M5)

- **Modrinth 브라우저** (`mods/ContentManager`, `ModrinthClient`): 검색 API에 `project_type`·`versions`·`categories`(로더) 조건을 걸어 인스턴스에 맞는 것만 보여 줍니다. 셰이더는 `iris` 로더(없으면 `optifine`), 리소스팩은 `minecraft`로 찾습니다. 파일은 항상 Modrinth CDN에서 받고 SHA-512로 검증하며, 런처가 따로 올려 두지 않습니다. User-Agent는 `FF777-Launcher/<버전>`(연락처 없음).
  - 설치: 프로젝트의 맞는 버전 + 필수 의존성(이미 있는 파일은 건너뜀). 셰이더를 넣으면 Iris가 없을 때 함께 설치합니다.
  - 직접 넣은 파일도 `POST /version_files`(해시)로 알아보고, 업데이트는 `POST /version_files/update`로 찾습니다. 정식(release) 버전 사용자는 베타로 올리지 않습니다. 업데이트·재설치 때 같은 프로젝트의 옛 파일은 모두 지우고(손으로 바꾼 파일 포함), 꺼 둔 모드는 계속 꺼 둡니다.
  - 켜고 끄기: 모드는 `.disabled` 이름 바꾸기, 셰이더는 `iris.properties`의 `shaderPack`(한 번에 하나), 리소스팩은 `options.txt`의 `resourcePacks`(1.13+는 `file/` 접두사).
  - 이미지: Modrinth 아이콘·갤러리의 85% 이상이 WebP라 TwelveMonkeys ImageIO(BSD-3)로 읽습니다. `cdn.modrinth.com`의 https 주소만 받고, `cache/modrinth-images`에 디스크 캐시 + 메모리 LRU(160장).
  - 링크: 브라우저로 여는 주소는 `modrinth.com`과 그래픽 드라이버 페이지(`nvidia.com`, `amd.com`, `intel.com`)만 허용합니다.
- **셰이더 성능 등급** (`ShaderGrade`): Modrinth 태그 `potato`·`low`·`medium`·`high`·`screenshot`을 가벼운 것~무거운 것 범위로 읽고, PC가 감당할 수 있는 최고 등급(`SystemInfo.maxShaderGrade`)과 비교해 "이 PC에 적합/무거움"을 표시합니다.
- **PC 판정** (`perf/SystemInfo`): 그래픽카드는 최근 게임 로그의 `OpenGL Renderer`/`GL info` 줄을 먼저 보고(실제로 게임이 쓴 GPU), 없으면 Windows CIM·macOS `system_profiler`·Linux `lspci`로 찾습니다. 모델 번호로 등급을 나눕니다(RTX xx50·RX x500급은 보급형, llvmpipe 등은 그래픽 가속 없음).
- **성능 프리셋** (`perf/PerformancePreset`, `PresetApplier`): 저사양(시야 6·시뮬 5·입자 최소·빠르게·생물군계 혼합 0) / 균형(10·8·줄임·화려하게·1) / 고사양(16·12·전부·화려하게·2). `options.txt`의 해당 줄만 바꾸고 나머지(키 설정 등)는 줄 단위로 그대로 둡니다.
  - 버전별 형식: `ao`는 1.19 전 정수·이후 불리언, `graphicsMode`(1.16+)·`fancyGraphics`(그 전), `simulationDistance`(1.18+). 26.x는 `graphicsPreset`이 이름표일 뿐이라 세부 값을 쓰고 `"custom"`으로 둡니다.
  - 설정 파일이 없으면 게임 jar의 `version.json`에서 데이터 버전을 읽어 `version:` 줄과 함께 새로 만듭니다(그래야 게임이 옛 형식으로 오해하지 않음).
  - Sodium 설정은 이미 있는 키만 바꿉니다. 저사양을 고르면 켜 둔 셰이더를 끕니다(알림으로 알려 줌).
  - 새 인스턴스는 처음 설치할 때 이 PC에 맞는 프리셋으로 시작합니다(설정 파일이 없을 때만).
- **크래시 도우미** (`crash/CrashAnalyzer`): 게임이 0이 아닌 코드로 끝나면(사용자가 멈춘 경우 제외) 런처가 받아 둔 게임 출력, `logs/latest.log`, 실행 이후의 `crash-reports/`, `hs_err_pid*.log`를 읽습니다.
  - 규칙 순서: 중복 jar → Fabric 의존성/충돌 줄(`requires … which is missing`, `is incompatible with`) → Java 클래스 버전 → 믹스인 실패(오류 뒤 60줄 안에서 모드 찾기) → 메모리 부족 → 그래픽 드라이버(GL 오류, 드라이버 DLL, 종료 코드) → 셰이더 → 손상된 네이티브 파일 → 스택에서 모드 패키지·믹스인 핸들러 이름 → 모름(크래시 리포트 Description).
  - 근본 원인 우선: 다른 Minecraft/Java 버전용 jar가 있으면 그것만 보여 주고, 그 때문에 생긴 충돌 줄과 그 jar 안에 든 라이브러리 줄은 숨깁니다(실제 26.3용 Sodium을 1.20.4에 넣었을 때 5줄 → 1개).
  - 해결 버튼: 모드 끄기, 필요한 모드 설치(`fabric-*` 모듈은 Fabric API로), 모드 업데이트 확인, 메모리 늘리기(PC 메모리 − 2.5GB 이하), 셰이더 끄기, 다시 설치, 드라이버 페이지(제조사를 GPU 줄이나 DLL로 알 때만), 저사양 프리셋.
- **CLI**: `search`, `add`, `content [--updates]`, `preset`, `crash`, `sysinfo`.

## 부록 G. P1 기능 구현 메모 (M6)

- **모듈 설정** (`module/setting`): `BoolSetting`·`IntSetting`(슬라이더)·`ChoiceSetting`(이름으로 저장)·`ColorSetting`(팔레트, 파일에는 `#AARRGGBB`). 값은 항상 유효하게 고칩니다(범위 밖 숫자는 잘라 내고, 모르는 선택지·깨진 색은 기본값). 설정 파일의 모듈 항목 아래 `"settings"`에 저장하며, 한 항목이 깨져도 나머지는 그대로 읽습니다.
  - 설정 화면(`ui/ModuleSettingsScreen`): 메뉴 카드의 설정 아이콘 또는 우클릭으로 엽니다. 다른 설정에 따라 숨는 항목(`visibleWhen`), 크로스헤어 실시간 미리보기(하늘·풀밭 배경, 1.5초마다 적중 색 시연), 서버 규칙 모듈은 현재 상태 줄(`InfoProvider`).
  - 번역 키: `module.<모듈>.<설정>`, 없으면 `setting.<설정>`, 선택지는 `module.<모듈>.<설정>.<값>`.
- **활성 상태**: `Module.isEnabled()`는 사용자의 선택(저장됨), `isActive()`는 켜짐이면서 서버 규칙으로 정지되지 않은 상태입니다. `onEnable/onDisable`은 활성 상태 변화를 따릅니다. HUD 배치·렌더링·줌은 모두 `isActive()`를 봅니다.
- **틱과 이벤트**: 어댑터가 `END_CLIENT_TICK`마다 `FF777Core.onTick()`을 부르고(세션 → 서버 규칙 → 모듈 순), 믹스인이 관찰만 합니다(취소·변경 없음).
  - 공격: `MultiPlayerGameMode.attack` HEAD. 거리는 눈 위치에서 대상 히트박스의 가장 가까운 점까지(`AABB.distanceToSqr(eye)`), 게임이 거리를 재는 방식과 같습니다.
  - 적중 확인: 공격한 대상의 `hurtTime`이 1초 안에 올라가면 적중(서버가 모두에게 보내는 피격 애니메이션). 확인되지 않은 공격은 콤보·리치에 넣지 않습니다. 콤보는 내가 맞거나(`hurtTime` 상승) 3초 동안 적중이 없으면 끝납니다.
  - 블록 설치: `BlockItem.place` RETURN(클라이언트 측 예측 설치, 성공일 때만). 상자 열기 같은 우클릭은 세지 않습니다. 파괴: `destroyBlock` RETURN true.
  - 토템: `ClientPacketListener.handleEntityEvent` 안의 `LocalPlayer.displayItemActivation` 호출 지점(바닐라가 토템 애니메이션을 띄우는 순간). 남은 개수는 인벤토리 갱신 패킷을 기다려 3틱 뒤에 셉니다.
- **속도** (`session/MotionTracker`): 틱마다 위치 차이(수평)로 계산, 최근 10틱(0.5초) 평균을 표시합니다. 틱당 2.5블록(초당 50) 넘는 이동은 순간이동으로 보고 버립니다. 기록은 창 전체가 일반 이동(비행·겉날개·탈것·관전·피격 넉백 없음)일 때만 인정합니다. 개인 기록은 설정 파일에 저장하고, 손으로 넣은 50 이상의 값은 무시합니다.
- **크로스헤어**: `Hud.extractCrosshair` 안의 첫 `blitSprite`(15×15 크로스헤어 이미지)만 `@WrapOperation`으로 바꿉니다. 언제 그릴지(1인칭, 관전 규칙, F3 3D 크로스헤어)와 바닐라 공격 표시기는 게임이 그대로 결정합니다. 모양은 사각형 목록으로 만들어 테두리 → 본체 순으로 그리며, 원은 줄 단위로 합쳐 사각형 수를 줄이고 반지름을 14로 제한합니다.
- **블록 테두리**: `LevelRenderer.submitBlockOutline`의 두 번째 `submitHitOutline` 호출 인자(색, 선 두께)를 `@ModifyArgs`로 바꿉니다. 고대비(접근성) 테두리는 건드리지 않습니다. 두께 1~6단계 = 바닐라 두께 ×1.0~×3.5.
- **포션 효과**: `Hud.getMobEffectSprite`로 아이콘을 그리고, 위젯이 켜져 있고 "기본 효과 아이콘 숨기기"가 켜져 있으면 Fabric `replaceElement(MOB_EFFECTS)`로 바닐라 아이콘을 생략합니다(인벤토리 화면의 효과 표시는 그대로). 마지막 10초는 깜빡입니다.
- **히트박스**: `DebugScreenEntries.ENTITY_HITBOXES`를 `toggleStatus`로 바꿉니다(F3+B와 같은 동작). 모듈이 켜지고 꺼지는 순간에만 바꾸므로 손으로 누른 F3+B와 다투지 않습니다.
  - 주의: 26.3의 `DebugScreenOverlay.showDebugScreen()`은 F3 화면이 꺼져 있어도 고정된 디버그 항목(히트박스 등)이 있으면 true입니다. FF777 HUD는 `debugEntries.isOverlayVisible()`(실제 F3 화면)일 때만 숨깁니다.
- **HUD 배치**: 앵커 `TOP_RIGHT`(효과), `BELOW_CROSSHAIR`(쿨다운·경고·블록 카운터, 화면 중앙 +22px부터 아래로)를 추가했습니다. 왼쪽 위 스택이 화면 아래로 넘치면 오른쪽에 새 열을 엽니다(427×240에서 위젯 14개를 모두 켜도 겹치지 않음을 테스트로 확인).
- **서버 규칙** (`policy`): 주소를 소문자·포트 제거·끝 점 제거로 정리하고, 규칙 호스트와 같거나 그 하위 도메인이면 적용합니다(`notexample.net`은 `example.net`에 걸리지 않음). 기본 규칙은 `/ff777core/policy/presets.json`(Hypixel: 리치 표시만 끔), 사용자 규칙은 설정 파일 `modules.serverpolicy.rules`. 점이 없는 호스트(`localhost` 등)는 규칙으로 받지 않습니다. 규칙은 모듈을 **정지**할 뿐 저장된 선택은 바꾸지 않으며, 규칙 모듈 자신은 정지할 수 없습니다. 적용되면 화면 위쪽에 "<규칙> 규칙(FF777 기본값/사용자 규칙): <모듈> 꺼짐" 알림을 6초 동안 띄웁니다. 기본 규칙은 서버의 공식 입장이 아니라고 화면과 문서에 밝힙니다.
- **테스트용 실행**: 서버 `server.properties`에 RCON(`enable-rcon`, 포트 25575)을 켜고 작은 Python RCON 클라이언트로 아이템·효과·소환 명령을 보냈습니다. 규칙 확인은 `/etc/hosts`에 `127.0.0.1 ff777.localtest`를 넣고 `-PquickJoin=ff777.localtest:25565`로 접속했습니다. 26.3 개발 서버는 처음에 화이트리스트가 켜져 있어 `whitelist off`가 필요했습니다.

## 부록 H. 멀티 버전 구현 메모 (M7)

- **구조**: `core`(Java 8 바이트코드)는 그대로 공유하고, 버전마다 `mod/v<버전>`에 얇은 어댑터만 둡니다: `FF777Client`(키·틱·HUD 콜백 연결), `McGameView`(`GameView` 구현: 플레이어·장비·효과·키 상태), `McCanvas`(그리기), `CoreScreen`·`McScreenHost`(메뉴 화면), 1.20.4·1.16.5는 두꺼운 테두리용 `OutlineRenderTypes`도 있습니다. 믹스인은 26.3과 같은 지점을 버전별 이름으로 다시 겨눕니다. 기능 코드는 버전마다 복사하지 않습니다.
- **Loom**: 모두 Loom 1.19-SNAPSHOT. 26.3은 비난독화라 `net.fabricmc.fabric-loom`(리맵 없음), 그 밖은 `net.fabricmc.fabric-loom-remap`을 씁니다. 두 플러그인이 한 빌드에 함께 있어도 문제없었습니다.
  - 1.20.4·1.16.5: `loom.officialMojangMappings()`. 리맵된 jar에는 refmap이 없고, tiny-remapper가 믹스인 문자열을 intermediary 이름으로 바꿔 줌을 jar에서 확인했습니다.
  - 1.8.9: `loom.intermediaryUrl`을 Legacy Fabric 저장소(`maven.legacyfabric.net/.../intermediary-%1$s-v2.jar`)로 바꾸고 매핑은 `net.legacyfabric:yarn:1.8.9+build.604:v2`. legacy-looming 플러그인과 Legacy Fabric API는 쓰지 않습니다(키 등록·번역·틱·HUD도 믹스인으로 직접 처리). 그래서 1.8.9 모드는 로더만 있으면 됩니다.
  - 루트 `build.gradle`에서 Maven Central이 `net.fabricmc`·`net.legacyfabric` 그룹을 찾지 않도록 막았습니다(Central의 429 응답으로 빌드가 멈추던 문제).
- **Java 버전**: 1.20.4는 Java 17, 1.16.5·1.8.9는 Java 8 소스(`var`·패턴 매칭·`switch` 식 금지). 개발 실행은 모두 JDK 25에서 문제없었습니다. 런처는 버전 JSON대로 Mojang Java를 받습니다.
- **버전별 차이**
  - 1.20.4: `GuiGraphics`, `KeyMapping` + Fabric API. 크로스헤어는 `Gui.renderCrosshair`의 첫 `blitSprite`, 블록 테두리는 `renderHitOutline` 호출에 넣는 `VertexConsumer`를 두께별 `RenderType.lines`로 바꾸고 `renderShape` 색 인자를 바꿉니다.
  - 1.16.5: `PoseStack` + `GuiComponent`, 아이콘은 `Gui.blit(PoseStack, 6 int)`의 첫 호출. 옛 Fabric API의 모드 id는 `fabric`이라 의존성도 `"fabric"`. FPS는 접근자 믹스인으로 읽습니다.
  - 1.8.9: 고정 파이프라인(`GlStateManager`, `GL11`), LWJGL 2 입력(`Mouse`·`Keyboard`). 키는 `GameOptions.load` HEAD에서 `allKeys`에 넣고, 키 이름 번역은 `TranslationStorage.load` TAIL에서 넣습니다. 블록 테두리는 `drawBlockOutline` 안의 `GlStateManager.color`·`glLineWidth` 인자를 바꿉니다. 클릭은 `MinecraftClient.tick` 안의 `KeyBinding.setKeyPressed`와 `Screen.handleMouse`에서 셉니다.
  - 1.8.9에는 공격 쿨다운·왼손·토템이 없습니다. `GameView.hasAttackCooldown()`(기본 true)을 추가해 1.8.9에서는 쿨다운 막대를 편집 화면에서도 숨깁니다(테스트 추가).
- **런처**: `InstallRequest.fabricOnlyMods` → `loaderOnlyMods`로 바꾸고, Fabric뿐 아니라 Legacy Fabric 인스턴스에도 번들 FF777 모드를 넣습니다. Legacy Fabric이면 기본 모드 목록에서 Fabric API를 뺍니다. `launcher-app`은 네 버전 jar(리맵 프로젝트는 `remapJar` 결과)를 모두 번들하고, 새 인스턴스 대화상자는 Fabric 이전 버전(출시일이 18w43b, 2018-10-24보다 이른 버전)에서 "자동" 로더를 고르면 최적화 모드 체크박스를 끕니다.
- **헤드리스 테스트 메모**
  - 1.16.5·1.8.9 개발 실행은 `quickPlay` 대신 `--server`·`--port` 인자를 씁니다.
  - 1.16.5는 개발용 오프라인 토큰으로 authlib 권한 확인이 실패해 멀티플레이가 꺼집니다("멀티플레이가 꺼져 있습니다"). 실제 계정에서는 해당 없음. 싱글플레이(치트 허용, 평지)에서 채팅 명령으로 확인했습니다.
  - 1.8.9 개발 서버는 RCON 처리 중 `AbstractMethodError`로 꺼집니다(개발용 병합 jar의 매핑 문제로 보이며 실제 서버와 무관). 마찬가지로 싱글플레이에서 확인했습니다.
  - 크리에이티브 모드는 갑옷 거치대를 한 번에 부수므로 서바이벌 + NoAI 철 골렘을 과녁으로 썼습니다. 독 효과로 내가 피해를 입으면 콤보가 끝나는 것도 의도대로 동작했습니다.

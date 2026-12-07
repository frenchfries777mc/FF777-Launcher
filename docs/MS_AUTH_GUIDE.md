# Microsoft 로그인 승인 신청 가이드 (FF777 Launcher)

> 대상: 프로젝트 소유자 (신청은 **본인 Microsoft 계정**으로 직접 해야 합니다)
> 작성: 2026-12-06 · 수정: 개인 계정 디렉터리 생성 단계(0단계) 추가
> 표기: ✅ = 이 문서를 쓰면서 직접 확인함 · ⚠️ = 알려진 절차이지만 직접 확인하지 못함 (신청 전에 공식 문서로 확인하세요)

---

## 진행 상황 (2026-12-07)

| 단계 | 상태 |
|---|---|
| 0단계: Azure 디렉터리 생성 | ✅ 완료 |
| 1단계: 앱 등록 (`Frenchfries777`, 개인 계정만) | ✅ 완료 · 클라이언트 ID `ba3afbe3-9ce3-47dc-b88f-55628caa14ac` |
| 2단계: 공용 클라이언트 흐름 허용 | ✅ 완료 · 디바이스 코드 발급 테스트 통과 |
| 3단계: Minecraft 승인 신청 | ⏳ 신청서 제출 완료(2026-12-06) · 결과 대기 (연락처는 Azure 로그인 계정의 이메일) |
| 4단계: 프로젝트 반영 | ✅ `launcher-core/src/main/resources/dev/ff777/launcher/auth.properties` |
| 런처 로그인 구현 (M4) | ✅ 승인 여부 확인: 런처에서 로그인했을 때 "승인을 기다리는 중" 안내가 나오면 아직 승인 전입니다 |

---

## 0. 왜 필요한가

FF777 런처가 "Microsoft 계정으로 로그인"을 하려면 두 가지가 필요합니다.

1. **Azure(Microsoft Entra) 앱 등록**: 런처를 식별하는 **클라이언트 ID**를 발급받습니다. 누구나 바로 할 수 있습니다.
2. **Minecraft 서비스 사용 승인**: 새로 등록한 앱이 Minecraft 서버(`api.minecraftservices.com`)에서 토큰을 받으려면 **Mojang/Microsoft의 별도 승인**이 필요합니다.

승인 전에는 Microsoft 로그인과 Xbox 인증까지는 되지만, **마지막 단계(Minecraft 토큰 발급)에서 거부**됩니다.
⚠️ 거부 메시지는 `Invalid app registration, see https://aka.ms/AppRegInfo` 형태로 알려져 있습니다.
✅ `https://aka.ms/AppRegInfo`는 Minecraft 고객센터 문서(help.minecraft.net, 문서 번호 16254801392141)로 연결됩니다. 이 문서가 공식 안내입니다. 작성 시점에는 이 환경에서 문서 본문을 불러오지 못했으니, **신청 전에 한 번 읽어보세요.**

**심사 기간은 공식 공지가 없습니다. 바로 신청해 두는 것을 권장합니다.** 승인을 기다리는 동안 개발은 오프라인(개발용) 모드로 계속 진행합니다.

---

## 1. 준비물

| 항목 | 설명 |
|---|---|
| Microsoft 계정 | 앱을 등록할 계정 (Minecraft를 소유한 계정일 필요는 없음) |
| Azure / Entra 접근 | ✅ Microsoft 문서 기준으로 "활성 구독이 있는 Azure 계정"이 필요합니다. 무료 계정으로 만들 수 있습니다 (앱 등록 자체는 비용 없음) |
| 공개 페이지 | 신청서에 적을 프로젝트 소개 링크 → **GitHub 저장소** (소스 공개 결정에 따라 준비) |
| 연락처 이메일 | 심사 결과와 문의를 받을 주소 |
| (권장) 개인정보처리방침 URL | 계정 토큰을 다루므로 공개 전에 필요합니다. README의 한 섹션으로 시작해도 됩니다 |

---

## 2. 0단계 (개인 계정이면 필수): Azure 디렉터리 만들기

**개인 Microsoft 계정(outlook.com, hotmail.com, live.com, gmail로 만든 MS 계정 등)은 디렉터리(테넌트)가 없어서 바로 앱을 등록할 수 없습니다.**
이 상태로 entra.microsoft.com에 들어가면 다음 오류가 납니다(실제 사례).

> 선택한 사용자 계정이 테넌트 'Microsoft Services'에 없어 이 테넌트의 애플리케이션 '74658136-…'에 액세스할 수 없습니다. 이 계정은 테넌트의 외부 사용자로 먼저 추가되어야 합니다.

**해결: 무료 Azure 계정을 만들면 본인 소유의 디렉터리("Default Directory" 또는 "기본 디렉터리")가 자동으로 생깁니다.**

1. **https://azure.microsoft.com/free** 에서 **같은 Microsoft 계정**으로 "무료로 시작"을 누릅니다.
2. 본인 확인(휴대폰 인증, 카드 등록)을 합니다. ⚠️ 카드는 본인 확인용이며, **앱 등록 자체는 비용이 들지 않습니다.** 유료 서비스를 직접 켜지 않는 한 청구되지 않습니다. 가입 화면의 최신 조건은 직접 확인하세요.
3. 가입이 끝나면 **https://portal.azure.com** 으로 로그인합니다. entra.microsoft.com보다 포털 쪽이 개인 계정에서 디렉터리를 잘 잡습니다.
4. 오른쪽 위 계정 메뉴 아래에 표시된 디렉터리가 **본인 디렉터리(Default Directory)**인지 확인합니다.
   - 아니라면 ⚙️ 설정 → **디렉터리 + 구독**에서 전환합니다.
5. 이제 아래 1단계를 진행합니다. 포털 상단 검색창에 **"앱 등록"(App registrations)**을 검색하면 바로 갈 수 있습니다.

> 회사·학교 계정(조직 계정)이 있다면 그 조직 디렉터리에서도 등록할 수 있습니다. 다만 **공개 프로젝트 앱이 회사 디렉터리에 묶이게 되므로 권장하지 않습니다.** 개인 디렉터리를 만드세요.

---

## 3. 1단계: 앱 등록

✅ 절차는 Microsoft 공식 빠른 시작 문서(2026-12-05 갱신본)를 기준으로 했습니다.

1. **https://portal.azure.com** (또는 디렉터리가 생긴 뒤의 entra.microsoft.com)에 로그인하고, **본인 디렉터리가 선택되어 있는지** 확인합니다. 디렉터리를 직접 만든 계정이면 필요한 권한이 이미 있습니다.
2. **앱 등록(App registrations) → 새 등록(New registration)** 으로 갑니다. Entra 관리 센터에서는 Entra ID → App registrations입니다.
3. 입력합니다.
   - **Name**: `FF777 Launcher`. 로그인 동의 화면에 사용자에게 표시되는 이름이고, 나중에 바꿀 수 있습니다.
   - **Supported account types**: **`Personal accounts only`** 를 고릅니다.
     - Minecraft 계정은 개인 Microsoft 계정(Xbox/Live/Hotmail)이기 때문입니다.
     - 런처는 개인 계정 전용 엔드포인트(`/consumers`)를 씁니다.
     - 대안: `Any Entra ID Tenant + Personal Microsoft accounts`도 동작하지만 필요 이상으로 넓습니다.
   - **Redirect URI**: **비워 둡니다.** 런처는 "디바이스 코드" 방식(화면에 나온 코드를 브라우저에 입력)으로 로그인하므로 필요 없습니다.
4. **Register** 를 누릅니다.
5. **Overview** 화면에서 두 값을 메모합니다.
   - **Application (client) ID** → 런처에 들어갈 값이자 신청서에 필요한 값
   - **Directory (tenant) ID** → 신청서에 필요할 수 있음

---

## 4. 2단계: 인증 설정

1. 등록한 앱 → **Authentication** 메뉴로 갑니다. 화면 개편으로 위치가 다를 수 있습니다(⚠️ "Settings" 탭 등).
2. **Allow public client flows** 를 **Yes** 로 바꾸고 저장합니다.
   - 이게 꺼져 있으면 디바이스 코드 로그인이 실패합니다(아래 오류표의 `AADSTS7000218`).
3. **Client secret(비밀 키)은 만들지 마세요.**
   - 데스크톱 앱은 비밀을 숨길 수 없습니다. 배포한 런처에서 누구나 꺼낼 수 있기 때문입니다.
   - 클라이언트 ID만 쓰는 "공개 클라이언트"가 올바른 방식입니다.
4. **API permissions**: 따로 추가할 필요가 없습니다. 런처가 로그인할 때 `XboxLive.signin offline_access` 범위를 요청합니다. 기본으로 있는 `User.Read`는 그대로 둬도 됩니다.

---

## 5. 3단계: Minecraft 서비스 사용 승인 신청

✅ 신청서 링크: **https://aka.ms/mce-reviewappid** → Microsoft Forms 신청서로 연결됩니다(연결 확인함).

⚠️ 신청서 항목은 직접 확인하지 못했습니다. 알려진 바로는 다음 정보를 요구합니다. 미리 준비해 두면 빠릅니다.

| 항목 | 넣을 값 |
|---|---|
| Application (client) ID | 1단계에서 메모한 값 |
| Tenant ID | 1단계에서 메모한 값 |
| 앱/제품 이름 | `FF777 Launcher` |
| 용도 설명 | 아래 예시 문구 |
| 웹사이트 / 저장소 | `https://github.com/frenchfries777mc/FF777-Launcher` |
| 연락처 | 연락처 이메일 |

**용도 설명 예시 (영어, 필요에 맞게 수정)**

> FF777 Launcher is an open-source (MIT) desktop launcher for Minecraft: Java Edition, for Windows and Linux.
> It signs players in with their own Microsoft account (device code flow, scope `XboxLive.signin offline_access`)
> to obtain a Minecraft access token, verify game ownership and launch the official game files downloaded from Mojang's servers.
> It also installs Fabric and optional mods (e.g. Sodium, Iris) from Modrinth.
> The launcher does not support playing without a purchased account in release builds, does not redistribute Minecraft files,
> and stores refresh tokens only locally in the operating system's credential store.
> Source code: https://github.com/frenchfries777mc/FF777-Launcher

**주의사항**
- **다른 런처의 클라이언트 ID를 빌려 쓰지 마세요.** 해당 앱의 이용 조건을 어기는 것이고, 그 앱이 차단되면 FF777도 같이 막힙니다.
- 신청서에 적은 설명과 실제 동작이 일치해야 합니다.
  - 릴리스 빌드에는 **정품 없이 플레이하는 기능(오프라인 계정)을 넣지 않습니다.** 개발용 오프라인 모드는 개발 빌드에서만 보이도록 설계했습니다(PLAN §5.2).
  - Minecraft 파일을 재배포하지 않습니다.
- 결과 통보 방식과 기간은 ⚠️ 공식 안내를 따르세요. 연락처 메일함(스팸함 포함)을 확인하세요.

---

## 6. 4단계: 클라이언트 ID를 프로젝트에 넣기

- **클라이언트 ID는 비밀이 아닙니다.** 공개 저장소에 올라가도 괜찮고, 채팅으로 알려주셔도 됩니다.
  - 공개 클라이언트라서 ID만으로는 로그인한 사람의 계정 외에 아무것도 할 수 없습니다.
- 런처에서는 설정 파일 한 곳(예정: `launcher-core`의 `auth.properties`)에 넣습니다. 개발 중에는 환경변수 `FF777_MS_CLIENT_ID`로 덮어쓸 수 있게 만듭니다.
- **절대 공유하면 안 되는 것**: 계정 비밀번호, 액세스·리프레시 토큰, (만들었다면) 클라이언트 시크릿.

---

## 7. 승인 후 테스트와 오류 대응

런처의 로그인 흐름은 다음과 같습니다.
```
Microsoft 디바이스 코드 로그인 (/consumers)
  → Xbox Live 사용자 인증      (user.auth.xboxlive.com)
  → XSTS 토큰                   (xsts.auth.xboxlive.com, RelyingParty: rp://api.minecraftservices.com/)
  → Minecraft 토큰              (api.minecraftservices.com/authentication/login_with_xbox)
  → 소유권 확인 + 프로필         (/entitlements/mcstore, /minecraft/profile)
```
✅ 이 환경에서 각 서버가 응답하는 것을 확인했습니다. 실제 로그인 테스트는 승인 후 **본인 기기**에서 합니다.

| 단계 | 증상 / 코드 | 원인 | 해결 |
|---|---|---|---|
| 앱 등록 전 (포털 로그인) | "테넌트 'Microsoft Services'에 없어… 액세스할 수 없습니다" (AADSTS50020 계열) | 개인 계정에 디렉터리가 없음 | **0단계** (무료 Azure 계정으로 디렉터리 생성) |
| MS 로그인 | `AADSTS7000218` (client_secret 요구) | public client flows 꺼짐 | 2단계 2번 |
| MS 로그인 | `AADSTS700016` / `AADSTS700038` | 클라이언트 ID 오류, 계정 유형 불일치 | ID 확인, 계정 유형 "Personal" 확인 |
| XSTS | `XErr 2148916233` | Xbox 프로필이 없는 계정 | xbox.com에 한 번 로그인해 프로필 생성 |
| XSTS | `XErr 2148916235` | Xbox Live를 쓸 수 없는 국가 | — |
| XSTS | `XErr 2148916236` / `2148916237` | **한국 계정 성인 인증 필요** | Xbox 사이트에서 성인 인증 진행 (**한국 사용자에게 자주 생김** → 런처에서 안내 화면 제공 예정) |
| XSTS | `XErr 2148916238` | 미성년자 계정 (가족 그룹 필요) | 보호자가 Microsoft 가족 그룹에 추가 |
| Minecraft 토큰 | 403 `Invalid app registration` | **승인 전**이거나 승인 대기 중 | 승인 완료까지 대기 |
| 소유권 확인 | 소유 항목이 비어 있음 | 게임 미구매 (또는 Game Pass 계정, 첫 실행 전) | 공식 런처로 한 번 실행하거나 구매 확인 |

⚠️ XSTS 오류 코드의 의미는 커뮤니티 문서로 널리 알려진 값입니다. 런처 구현 시 실제 응답으로 다시 확인합니다.

---

## 8. 체크리스트

- [ ] (개인 계정) 무료 Azure 계정으로 본인 디렉터리 생성
- [ ] portal.azure.com에서 본인 디렉터리 선택 후 앱 등록 (`Personal accounts only`, Redirect URI 없음)
- [ ] Application (client) ID, Tenant ID 메모
- [ ] Allow public client flows = **Yes**
- [ ] 클라이언트 시크릿 **만들지 않음**
- [ ] GitHub 저장소 공개 (신청서에 링크)
- [ ] https://aka.ms/mce-reviewappid 신청서 제출
- [ ] 클라이언트 ID를 개발 쪽에 전달 (비밀 아님)
- [ ] 승인 메일 확인 → 본인 기기에서 실제 로그인 테스트

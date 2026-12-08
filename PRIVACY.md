# FF777 Privacy Notice

**English** · [한국어](#한국어)

Effective: 2026-12-07 · Applies to the FF777 Launcher and the FF777 mod (Minecraft 26.3, 1.20.4, 1.16.5, 1.8.9).

FF777 is an open-source project ([MIT](LICENSE)). Everything below can be checked in the source code. This notice
describes what the software does; it is not legal advice.

## In short

- FF777 has **no servers of its own**. Nothing is sent to the FF777 developers.
- No analytics, telemetry, ads or tracking. No account of ours to create.
- The launcher **never sees your Microsoft password**: you sign in on Microsoft's own page.
- What the launcher stores stays on your computer. You can delete it at any time.

## What is stored on your computer

| Data | Where | Why |
|---|---|---|
| Microsoft **refresh token** | Windows: encrypted for your Windows account (DPAPI). Linux: your desktop keyring (GNOME Keyring / KWallet via `secret-tool`); if there is none, a file only your user can read (the launcher tells you when this happens) | To keep you signed in |
| Account list (`accounts.json`): Minecraft name, UUID, skin URL, when it was added and last used | Launcher data folder | To show and pick accounts |
| Skin images | Launcher data folder (`cache/skins`) | To show your avatar |
| Instances, settings, downloaded game files, mods, logs, crash reports | Launcher data folder | To install and run the game |
| FF777 mod settings and personal speed record | `config/ff777client.json` in the instance | To keep your HUD and module settings |

Minecraft access tokens are kept in memory only and are never written to disk. Tokens are hidden in the launcher's
logs and in the launch command it shows.

The data folder is `%APPDATA%\FF777Launcher` on Windows and `~/.local/share/ff777-launcher` on Linux (or `FF777_HOME`
if you set it).

## Who the launcher talks to

The launcher only connects to the services it needs. Each of them receives your IP address and the launcher's
User-Agent `FF777-Launcher/<version>` (no name, e-mail or device id), as with any web request.

| Service | When | What is sent |
|---|---|---|
| Microsoft (`login.microsoftonline.com`), Xbox Live (`user.auth.xboxlive.com`, `xsts.auth.xboxlive.com`), Minecraft services (`api.minecraftservices.com`) | Signing in, refreshing the sign-in, checking game ownership and profile | FF777's public app id and your tokens. Your password goes only to Microsoft, in your browser |
| Mojang (`piston-meta.mojang.com`, `launchermeta.mojang.com`, `libraries.minecraft.net`, `resources.download.minecraft.net`, and the download addresses those lists give) | Installing Minecraft and Java, loading skins from Mojang's texture server | Which files to download |
| Fabric (`meta.fabricmc.net`) and Legacy Fabric (`meta.legacyfabric.net`) and their library servers | Installing a mod loader | Minecraft and loader version |
| Modrinth (`api.modrinth.com` and its file and image servers) | Installing default mods, searching and installing content, checking for updates | Search terms, Minecraft version and loader; for update checks (also when started from the crash helper), and when exporting a modpack, the SHA-512 hashes of the instance's content files (not the files) |
| GitHub (`api.github.com`, `github.com` and its download server) | Checking for a new launcher version (can be turned off in Settings) and downloading it when you choose to | Nothing besides the request itself |
| The download addresses listed in a `.mrpack` you import (only `cdn.modrinth.com`, `github.com`, `raw.githubusercontent.com`, `gitlab.com`, over HTTPS) | Importing a modpack | Which files to download |

The launcher opens your web browser only for a small, fixed list of sites (for example the Microsoft sign-in page,
Modrinth project pages and graphics driver pages).

To suggest a performance preset, the launcher reads your graphics card name from the game log or from your system
(`lspci` on Linux). This stays on your computer.

## The FF777 mod

The FF777 mod makes **no network connections**. It reads what the game already shows you (for example the server
address for server rule presets) and keeps its settings in the instance folder.

## Minecraft itself and other mods

Minecraft is Mojang's software and follows the [Microsoft Privacy Statement](https://privacy.microsoft.com/privacystatement).
Servers you join, and mods, shaders and resource packs you install from Modrinth, have their own rules. FF777 does not
control them.

## Deleting your data

- Remove an account in the launcher to delete its refresh token and its entry.
- Delete the launcher data folder to remove everything else.
- To revoke the launcher's access to your Microsoft account, use [account.microsoft.com](https://account.microsoft.com)
  (Privacy → apps and services).

## Changes and contact

Changes to this notice are made in this file, so its history is public. Questions: open an issue at
<https://github.com/frenchfries777mc/FF777-Launcher/issues>. Please do not post tokens or personal information there.

---

## 한국어

시행일: 2026-12-07 · FF777 런처와 FF777 모드(Minecraft 26.3, 1.20.4, 1.16.5, 1.8.9)에 적용됩니다.

FF777은 오픈 소스([MIT](LICENSE))이며 아래 내용은 모두 소스 코드에서 확인할 수 있습니다. 이 문서는 소프트웨어가 하는 일을
설명하는 것이며 법률 자문이 아닙니다.

### 요약

- FF777은 **자체 서버가 없습니다**. FF777 개발자에게 전송되는 정보는 없습니다.
- 사용 통계·텔레메트리·광고·추적이 없고, 따로 가입할 계정도 없습니다.
- 런처는 **Microsoft 비밀번호를 보지 않습니다**. 로그인은 Microsoft의 페이지에서 합니다.
- 런처가 저장하는 것은 내 컴퓨터에만 있고, 언제든지 지울 수 있습니다.

### 내 컴퓨터에 저장하는 것

| 정보 | 위치 | 이유 |
|---|---|---|
| Microsoft **갱신 토큰** | Windows: 사용자 계정 암호화(DPAPI). Linux: 데스크톱 키링(GNOME 키링·KWallet, `secret-tool`), 키링이 없으면 본인만 읽을 수 있는 파일(이 경우 화면에 알림) | 로그인 유지 |
| 계정 목록(`accounts.json`): Minecraft 이름, UUID, 스킨 주소, 추가·마지막 사용 시각 | 런처 데이터 폴더 | 계정 표시·선택 |
| 스킨 이미지 | 런처 데이터 폴더(`cache/skins`) | 프로필 사진 표시 |
| 인스턴스, 설정, 게임 파일, 모드, 로그, 크래시 리포트 | 런처 데이터 폴더 | 게임 설치·실행 |
| FF777 모드 설정과 개인 속도 기록 | 인스턴스의 `config/ff777client.json` | HUD·모듈 설정 유지 |

Minecraft 접속 토큰은 메모리에만 두고 디스크에 쓰지 않습니다. 런처 로그와 실행 명령 표시에서도 토큰은 가려집니다.
데이터 폴더는 Windows `%APPDATA%\FF777Launcher`, Linux `~/.local/share/ff777-launcher`입니다(`FF777_HOME`을 정하면 그 폴더).

### 런처가 접속하는 곳

필요한 서비스에만 접속합니다. 일반적인 웹 요청과 마찬가지로 각 서비스는 내 IP 주소와 User-Agent
`FF777-Launcher/<버전>`(이름·이메일·기기 ID 없음)을 받습니다.

| 서비스 | 언제 | 보내는 것 |
|---|---|---|
| Microsoft, Xbox Live, Minecraft 서비스 | 로그인, 로그인 갱신, 게임 소유·프로필 확인 | FF777의 공개 앱 ID와 토큰. 비밀번호는 브라우저에서 Microsoft에만 입력 |
| Mojang | Minecraft·Java 설치, Mojang 텍스처 서버의 스킨 | 받을 파일 |
| Fabric·Legacy Fabric | 모드 로더 설치 | Minecraft·로더 버전 |
| Modrinth | 기본 모드 설치, 콘텐츠 검색·설치, 업데이트 확인 | 검색어, Minecraft 버전, 로더. 업데이트 확인(크래시 도우미에서 시작한 경우 포함) 때와 모드팩 내보내기 때는 인스턴스 콘텐츠 파일의 SHA-512 해시(파일 자체는 아님) |
| GitHub | 새 런처 버전 확인(설정에서 끌 수 있음), 내가 선택했을 때 내려받기 | 요청 외에는 없음 |
| 가져온 `.mrpack`에 적힌 다운로드 주소(HTTPS의 `cdn.modrinth.com`, `github.com`, `raw.githubusercontent.com`, `gitlab.com`만) | 모드팩 가져오기 | 받을 파일 |

웹 브라우저는 정해진 몇몇 사이트(Microsoft 로그인 페이지, Modrinth 프로젝트 페이지, 그래픽 드라이버 페이지 등)만 엽니다.
성능 프리셋을 추천하려고 게임 로그나 시스템(Linux는 `lspci`)에서 그래픽카드 이름을 읽지만, 이 정보는 컴퓨터 밖으로 나가지 않습니다.

### FF777 모드

FF777 모드는 **네트워크에 접속하지 않습니다**. 게임이 이미 보여 주는 정보(예: 서버 규칙 프리셋에 쓰는 서버 주소)만 읽고,
설정은 인스턴스 폴더에 저장합니다.

### Minecraft와 다른 모드

Minecraft는 Mojang의 소프트웨어이며 [Microsoft 개인정보처리방침](https://privacy.microsoft.com/ko-kr/privacystatement)을
따릅니다. 접속하는 서버와 Modrinth에서 설치한 모드·셰이더·리소스팩에는 각자의 규칙이 있으며 FF777이 관리하지 않습니다.

### 정보 지우기

- 런처에서 계정을 제거하면 갱신 토큰과 계정 항목이 지워집니다.
- 런처 데이터 폴더를 지우면 나머지도 모두 지워집니다.
- Microsoft 계정에 준 런처 권한은 [account.microsoft.com](https://account.microsoft.com)(개인 정보 → 앱 및 서비스)에서 취소할 수 있습니다.

### 변경과 문의

이 문서의 변경은 이 파일에서 하므로 기록이 공개됩니다. 문의는
<https://github.com/frenchfries777mc/FF777-Launcher/issues>에 남겨 주세요. 토큰이나 개인 정보는 올리지 마세요.

# FF777 Client

**English** · [한국어](#한국어)

A Minecraft client made of two parts:

- **FF777 mod**: a Fabric mod with a customizable HUD (FPS, coordinates, keystrokes, CPS, …), zoom and fair-play PvP/bridging helpers.
- **FF777 Launcher**: a one-click launcher that installs the right Java, Minecraft, Fabric, the FF777 mod and performance/graphics mods (Sodium, Lithium, Iris) for you.

> Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.

## Status

Early development. See [`docs/PLAN.md`](docs/PLAN.md) for the roadmap.

| Minecraft | FF777 mod | Sodium / Lithium | Iris |
|---|---|---|---|
| 26.3 | ✅ first version | ✅ | ✅ |
| 1.20.4 | planned | ✅ | ✅ |
| 1.16.5 | planned | ✅ | ✅ |
| 1.8.9 (Legacy Fabric) | planned | ❌ | ❌ |
| any other version | launcher only | – | – |

## Fair play

FF777 only *displays* information the player already has. It never automates input or changes game rules:
no kill aura, aim assist, reach, auto-clicker, scaffold, auto-sneak, X-ray or similar.

## Building

Requires JDK 25.

```bash
./gradlew build
```

## Launcher

![FF777 Launcher](docs/images/launcher-home.png)

```bash
./gradlew :launcher-app:installDist
launcher-app/build/install/ff777-launcher/bin/ff777-launcher
```

The window has four pages: **Home** (big PLAY button for the selected instance), **Instances** (create, select,
reinstall, delete), **Logs** (install and game output) and **Settings** (language, memory, data folder). Creating an
instance installs Minecraft, the matching Java runtime from Mojang, Fabric (or Legacy Fabric for 1.3.1 - 1.13.2) and,
on Fabric, Sodium, Lithium, Iris and Fabric API from Modrinth, plus the FF777 mod where it exists for that version.
Every download is checked against its published hash. Data lives in `~/.local/share/ff777-launcher` (Linux) or
`%APPDATA%\FF777Launcher` (Windows); set `FF777_HOME` to use another folder. The UI is in Korean and English.

Playing requires a Microsoft account that owns Minecraft: Java Edition. Sign-in uses Microsoft's device code page
(`microsoft.com/link`), so the launcher never sees your password. Only a Microsoft refresh token is kept, encrypted for
your Windows user (DPAPI) or in the Linux desktop keyring (GNOME Keyring, KWallet via `secret-tool`); without a keyring
it falls back to a file only you can read, and the launcher says so. Minecraft tokens are never written to disk.
Development builds (`FF777_DEV=1`) can also launch with an offline name, for testing only.

> Microsoft has to approve new launchers for Minecraft services. Until FF777 Launcher is approved, signing in stops at
> the Minecraft step with a message saying so.

The same engine also works from the command line:

```bash
./gradlew :launcher-core:installDist
launcher-core/build/install/ff777/bin/ff777 versions
launcher-core/build/install/ff777/bin/ff777 install my263 --version 26.3
launcher-core/build/install/ff777/bin/ff777 list
launcher-core/build/install/ff777/bin/ff777 login
launcher-core/build/install/ff777/bin/ff777 launch my263
```

## License

[MIT](LICENSE). FF777 does not bundle Minecraft, Sodium, Iris, shader packs or other third-party content;
the launcher downloads them from their official sources (Mojang, Fabric, Modrinth) under their own licenses.
The launcher includes the [Pretendard](https://github.com/orioncactus/pretendard) font under the SIL Open Font License 1.1.

---

## 한국어

FF777 Client는 두 부분으로 구성됩니다.

- **FF777 모드**: HUD(FPS, 좌표, 키스트로크, CPS 등) 커스터마이즈, 줌, 공정한 범위의 PvP·브릿징 보조 기능을 제공하는 Fabric 모드
- **FF777 런처**: Java, Minecraft, Fabric, FF777 모드, 최적화·그래픽 모드(Sodium, Lithium, Iris)를 버전에 맞게 자동으로 설치하고 실행하는 런처

공식 Minecraft 제품이 아니며 Mojang 또는 Microsoft와 관련이 없습니다. 기획은 [`docs/PLAN.md`](docs/PLAN.md)를 참고하세요.

### 런처

```bash
./gradlew :launcher-app:installDist
launcher-app/build/install/ff777-launcher/bin/ff777-launcher
```

화면은 **홈**(선택한 인스턴스의 큰 PLAY 버튼), **인스턴스**(만들기·선택·다시 설치·삭제), **로그**(설치·게임 기록),
**설정**(언어, 메모리, 저장 위치) 네 페이지입니다. 인스턴스를 만들면 Minecraft, 버전에 맞는 Java(Mojang 제공),
Fabric(1.3.1~1.13.2는 Legacy Fabric), 그리고 Fabric이면 Modrinth에서 Sodium·Lithium·Iris·Fabric API와,
해당 버전용이 있으면 FF777 모드까지 설치합니다. 모든 파일은 공개된 해시값으로 검증합니다. 화면은 한국어와 영어를 지원합니다.

게임을 하려면 Minecraft: Java Edition을 가진 Microsoft 계정으로 로그인해야 합니다. 로그인은 Microsoft의 코드 입력 페이지
(`microsoft.com/link`)에서 하므로 런처는 비밀번호를 보지 않습니다. 저장하는 것은 Microsoft 갱신 토큰뿐이며, Windows는 사용자
계정 암호화(DPAPI), Linux는 데스크톱 키링(GNOME 키링·KWallet, `secret-tool`)에 넣습니다. 키링이 없으면 본인만 읽을 수 있는 파일에
저장하고 화면에 알려 줍니다. Minecraft 토큰은 디스크에 저장하지 않습니다.
개발 빌드(`FF777_DEV=1`)에서는 테스트용 오프라인 이름 실행도 됩니다.

> 새 런처는 Microsoft의 Minecraft 사용 승인이 필요합니다. 승인 전에는 로그인이 Minecraft 단계에서 멈추고 그 이유를 안내합니다.

같은 엔진을 명령줄로도 쓸 수 있습니다.

```bash
./gradlew :launcher-core:installDist
launcher-core/build/install/ff777/bin/ff777 install my263 --version 26.3
```

런처에는 [Pretendard](https://github.com/orioncactus/pretendard) 글꼴(SIL Open Font License 1.1)이 포함되어 있습니다.

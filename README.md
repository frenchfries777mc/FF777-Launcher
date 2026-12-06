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

## Launcher (command line preview)

The graphical launcher comes later; its engine already works from the command line:

```bash
./gradlew :launcher-core:installDist
launcher-core/build/install/ff777/bin/ff777 versions
launcher-core/build/install/ff777/bin/ff777 install my263 --version 26.3
launcher-core/build/install/ff777/bin/ff777 list
```

`install` downloads Minecraft, the matching Java runtime from Mojang, Fabric (or Legacy Fabric for 1.3.1 - 1.13.2)
and, on Fabric, Sodium, Lithium, Iris and Fabric API from Modrinth. Every download is checked against its published
hash. Data lives in `~/.local/share/ff777-launcher` (Linux) or `%APPDATA%\FF777Launcher` (Windows); set `FF777_HOME`
to use another folder.

Playing requires a Microsoft account that owns Minecraft; sign-in arrives in a later milestone. Development builds can
launch with an offline name (`FF777_DEV=1 ff777 launch my263 --offline Steve`) for testing only.

## License

[MIT](LICENSE). FF777 does not bundle Minecraft, Sodium, Iris, shader packs or other third-party content;
the launcher downloads them from their official sources (Mojang, Fabric, Modrinth) under their own licenses.

---

## 한국어

FF777 Client는 두 부분으로 구성됩니다.

- **FF777 모드**: HUD(FPS, 좌표, 키스트로크, CPS 등) 커스터마이즈, 줌, 공정한 범위의 PvP·브릿징 보조 기능을 제공하는 Fabric 모드
- **FF777 런처**: Java, Minecraft, Fabric, FF777 모드, 최적화·그래픽 모드(Sodium, Lithium, Iris)를 버전에 맞게 자동으로 설치하고 실행하는 런처

공식 Minecraft 제품이 아니며 Mojang 또는 Microsoft와 관련이 없습니다. 기획은 [`docs/PLAN.md`](docs/PLAN.md)를 참고하세요.

### 런처 (명령줄 미리보기)

그래픽 런처는 다음 단계에서 나옵니다. 설치·실행 엔진은 지금 명령줄로 쓸 수 있습니다.

```bash
./gradlew :launcher-core:installDist
launcher-core/build/install/ff777/bin/ff777 install my263 --version 26.3
```

`install`은 Minecraft, 버전에 맞는 Java(Mojang 제공), Fabric(1.3.1~1.13.2는 Legacy Fabric), 그리고 Fabric이면
Modrinth에서 Sodium·Lithium·Iris·Fabric API까지 받아 설치합니다. 모든 파일은 공개된 해시값으로 검증합니다.
게임을 하려면 Minecraft를 가진 Microsoft 계정이 필요하며, 로그인은 이후 단계에서 추가됩니다.
오프라인 이름 실행(`FF777_DEV=1 … --offline 이름`)은 개발 빌드의 테스트 전용입니다.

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
| 26.3 | in progress | ✅ | ✅ |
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

## License

[MIT](LICENSE). FF777 does not bundle Minecraft, Sodium, Iris, shader packs or other third-party content;
the launcher downloads them from their official sources (Mojang, Fabric, Modrinth) under their own licenses.

---

## 한국어

FF777 Client는 두 부분으로 구성됩니다.

- **FF777 모드**: HUD(FPS, 좌표, 키스트로크, CPS 등) 커스터마이즈, 줌, 공정한 범위의 PvP·브릿징 보조 기능을 제공하는 Fabric 모드
- **FF777 런처**: Java, Minecraft, Fabric, FF777 모드, 최적화·그래픽 모드(Sodium, Lithium, Iris)를 버전에 맞게 자동으로 설치하고 실행하는 런처

공식 Minecraft 제품이 아니며 Mojang 또는 Microsoft와 관련이 없습니다. 기획은 [`docs/PLAN.md`](docs/PLAN.md)를 참고하세요.

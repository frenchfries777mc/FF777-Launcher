# FF777 Client

**English** · [한국어](#한국어)

A Minecraft client made of two parts:

- **FF777 mod**: a Fabric mod with a customizable HUD (FPS, coordinates, keystrokes, CPS, session stats, effects, …), zoom, free look, a crosshair editor, better chat and fair-play PvP/bridging helpers.
- **FF777 Launcher**: a one-click launcher that installs the right Java, Minecraft, Fabric, the FF777 mod and performance/graphics mods (Sodium, Lithium, Iris) for you.

> Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
>
> Privacy: FF777 has no servers, analytics or tracking. See [PRIVACY.md](PRIVACY.md).

## Status

Early development. See [`docs/PLAN.md`](docs/PLAN.md) for the roadmap.

| Minecraft | FF777 mod | Sodium / Lithium | Iris |
|---|---|---|---|
| 26.3 | ✅ | ✅ | ✅ |
| 1.20.4 | ✅ | ✅ | ✅ |
| 1.16.5 | ✅ | ✅ | ✅ |
| 1.8.9 (Legacy Fabric) | ✅ HUD and PvP modules | ❌ | ❌ |
| any other version | launcher only | – | – |

## Fair play

FF777 only *displays* information the player already has. It never automates input or changes game rules:
no kill aura, aim assist, reach, auto-clicker, scaffold, auto-sneak, X-ray or similar.

## Building

Requires JDK 25.

```bash
./gradlew build
```

## FF777 mod

![In-game HUD](docs/images/mod-hud.png)

Press **Right Shift** in game, or the **FF777** button in the top-left corner of the pause menu (Esc), to open the FF777 menu. Every module has an on/off switch; modules with options show a
settings icon (or right-click the card). **Edit HUD** lets you drag widgets anywhere: the other widgets stay where they
are, and the one you drag snaps to the screen edges, the center lines and the other widgets (gold guide lines; red
outline when it overlaps). Scroll the mouse wheel over a widget to resize it (50–200%). Hover a widget to see its name
and size, right-click it for its settings, **Normal size** or to hide it, use
**Widgets** to show or hide any HUD widget and **Undo** to step back (**Reset** also puts every size back to 100%). Positions are kept relative to the screen, so
they survive resolution and GUI scale changes. In the editor the arrow keys move the selected widget by one pixel
(Shift: ten), each widget can keep its left, center or right edge in place when its text changes width, and the
**Profile** button switches between five layouts (Default, PvP, Building, Recording, Other). **HUD style** sets the theme
(FF777 navy, black, white, gold or your own colors), background opacity, text shadow, rounded corners and a gold border
for every widget at once. **Copy layout code** puts the placement of your widgets on the clipboard as a short code a
friend can paste with **Paste code** (placement only, nothing else from your settings; Ctrl+Z undoes it). Settings are
saved in `config/ff777client.json`.

| Group | Modules |
|---|---|
| HUD | **HUD style**, FPS, ping, CPS, coordinates, keystrokes, armor/durability, **session stats** (play time, distance, blocks placed/broken, top/average speed, deaths), **potion effects** (icon, level, time left; can replace the vanilla icons), **compass** strip, **environment** (light level and biome, as on F3), **death point** (coordinates, distance and direction of your last death), **server info** (address, players, time connected), **memory**, **TPS** (server ticks per second, estimated, with a warning when the server stops answering), **inventory HUD** (the three inventory rows always on screen), **stopwatch** (one key: start, stop, reset), **waypoints** (save where you stand with a key, see distance and direction; kept per server or world) |
| PvP | **crosshair** (cross, T, dot, circle, X; length, gap, thickness, color, outline; color change on a confirmed hit), **combo** counter, **reach display** (distance of your last hit), **attack cooldown** bar, **PvP warnings** (low durability, totem used and totems left), **item cooldowns** (ender pearl, shield, …), **low health** glow, **hitboxes** (vanilla F3+B from the menu), **bow charge and shield** (how far your bow, crossbow or trident is drawn, and whether your shield is up) |
| Utility | zoom, **free look** (hold Left Alt to look around in third person without turning), **toggle sneak** (press sneak once to keep sneaking, again to stop), **speedometer** (blocks per second, session best, personal record), **block counter** (blocks or arrows left, warns when running low), **block outline** (color, opacity, thickness), **better chat** (timestamps, repeated messages folded as (x3), longer history, a **Copy** button that lists recent messages), **tab list ping numbers**, **screenshot helper** (preview right after taking one, image copied to the clipboard), **server rule presets**, **toggle sprint**, **key presets** (save sets of key bindings, switch between them, spot keys bound twice) |
| Visual | **fullbright**, **low fire and shield** (lower the burning overlay and the held shield), **particles** (amount of critical and enchanted hit particles, hide block breaking particles), **scoreboard** (hide it, hide the red numbers, resize), **streamer mode** (hides your own name, coordinates and the server address), **old animations** (1.7/1.8 style first-person hand movement, looks only) |

The same modules and menu run on every supported version, built from one shared `core` with a thin adapter per
version (`mod/v26_3`, `mod/v1_20_4`, `mod/v1_16_5`, `mod/v1_8_9`). Minecraft 1.8.9 has no attack cooldown, off-hand
or totem, so the cooldown bar and totem warnings never appear there.

Free look, toggle sneak and every module added after them (toggle sprint, visual modules, the new widgets) are
**off by default**. Free look moves only the camera: your player's rotation, which is
what the server sees and what you attack with, does not change. Toggle sneak only follows your own presses of the sneak
key and turns itself off when you leave the world or die; it never sneaks for you (no auto-sneak at edges).

![Crosshair settings](docs/images/mod-crosshair.png)

Everything here only *shows* what the game already tells you. A hit counts for the combo, reach display and hit color
only when the target starts its hurt animation, which the server sends to every player; nothing changes how far you
reach or how you attack. Speed records ignore flying, elytra, riding, knockback and teleports, so they compare fairly.

**Server rule presets** turn some modules off while you play on certain servers and bring them back when you leave
(your own choice is never changed). The built-in rules are FF777's own conservative defaults, **not statements by the
servers**, and are kept short on purpose: for now only Hypixel, where the reach display and free look are turned off. You can add your
own rules in the config file:

```json
"serverpolicy": {
  "enabled": true,
  "settings": { "builtin": true },
  "rules": [ { "name": "My server", "hosts": ["play.example.net"], "disable": ["reach", "combo"] } ]
}
```

A host also matches its subdomains. Module ids: `fps`, `ping`, `cps`, `coordinates`, `keystrokes`, `armor`, `stats`,
`effects`, `crosshair`, `combo`, `reach`, `cooldown`, `itemcooldown`, `lowhealth`, `warnings`, `hitboxes`, `zoom`,
`freelook`, `togglesneak`, `speed`, `compass`, `blocks`, `outline`, `environment`, `deathpoint`, `serverinfo`, `memory`,
`chat`, `tabping`, `screenshot`, `hudstyle`, `togglesprint`, `fullbright`, `overlays`, `particles`, `scoreboard`,
`streamer`, `oldanimations`, `tps`, `inventory`, `usebar`, `stopwatch`, `waypoints`, `keypresets`.

![Server rule presets](docs/images/mod-server-rules.png)

## Launcher

![FF777 Launcher](docs/images/launcher-home.png)

```bash
./gradlew :launcher-app:installDist
launcher-app/build/install/ff777-launcher/bin/ff777-launcher
```

Installers with their own Java runtime (Windows `.exe` and `.msi`, Linux `.deb` and AppImage) are built with jpackage;
see [`docs/INSTALLERS.md`](docs/INSTALLERS.md).

The window has eight pages: **Home** (big PLAY button for the selected instance, its play time, and quick join for
favourite servers), **Instances** (create, select, clone, copy settings from another instance, reinstall, delete, world
backups, modpack import and export), **Servers** (favourite servers with live status: players online, ping and MOTD;
join directly with the instance you picked), **Content** (mods, shaders and resource packs), **Screenshots** (gallery of
every instance's screenshots: preview, copy, open, delete), **Statistics** (play time per day or month and per
instance), **Logs** (install and game output, save or share a copy) and **Settings** (language, light or dark theme,
memory, data folder, backups, updates, accounts and skins). Creating an
instance installs Minecraft, the matching Java runtime from Mojang, Fabric (or Legacy Fabric for 1.3.1 - 1.13.2) and,
on Fabric, Sodium, Lithium, Iris and Fabric API from Modrinth, plus the FF777 mod where it exists for that version.
Every download is checked against its published hash. Data lives in `~/.local/share/ff777-launcher` (Linux) or
`%APPDATA%\FF777Launcher` (Windows); set `FF777_HOME` to use another folder. The UI is in Korean and English.

Playing requires a Microsoft account that owns Minecraft: Java Edition. Sign-in uses Microsoft's device code page
(`microsoft.com/link`), so the launcher never sees your password. Only a Microsoft refresh token is kept, encrypted for
your Windows user (DPAPI) or in the Linux desktop keyring (GNOME Keyring, KWallet via `secret-tool`); without a keyring
it falls back to a file only you can read, and the launcher says so. Minecraft tokens are never written to disk.
Development builds (`FF777_DEV=1`) can also launch with an offline name, for testing only.

![Content page](docs/images/launcher-content.png)

**Content** searches [Modrinth](https://modrinth.com) for mods, shader packs and resource packs that fit the instance's
Minecraft version and loader, shows screenshots, and installs a project with everything it needs in one click (a
shader pack brings Iris along). Files always come from Modrinth and are checked against their hashes; nothing is
re-hosted. Installed content can be turned on or off, updated (stable releases stay on stable releases) or removed.
Shader packs show Modrinth's performance tags next to what suits your graphics card.

**Performance presets** (Low, Balanced, High) set render and simulation distance, particles, graphics quality and the
matching Sodium options in one step, leaving key bindings and everything else alone. The launcher reads the graphics
card from the game's own log (or asks the system) and marks the preset that suits the computer; new instances start
with it.

**Modpacks**: an instance can be exported as a Modrinth `.mrpack`. Files Modrinth knows are linked (not copied), the
rest and `config/` go in as overrides, and `options.txt` only if you tick it. Importing checks every path (only mods,
shaders, resource packs, config and similar folders), allows downloads only over HTTPS from Modrinth, GitHub and GitLab,
and checks every file against its hash.

**Play time and backups**: the launcher counts play time and last played per instance. After you play, it backs up the
worlds you changed into `backups/<instance>` as zip files (keeps the newest 5 by default; can be turned off), and
**World backups…** restores one into a new world folder, never over the current one.

**Statistics** draws your play time for the last 7 days, 30 days or 12 months, for all instances or one, with totals,
days played, the average per day played and a ranking of instances. Sessions are kept in `play-log.json` on your
computer for 400 days and never sent anywhere.

**Clone and copy settings**: **Clone…** copies an instance under a new name (worlds only if you tick it), and **Copy
settings…** brings game options and key bindings (`options.txt`, translated between 1.12 and newer key formats), the
FF777 mod settings or the server list over from another instance, part by part. The changed files are kept next to the
new ones as `*.ff777-bak`.

**Skins**: in Settings, each Microsoft account has a **Skin** button that shows the current skin, lets you pick a PNG
(64×64 or 64×32) with the classic or slim model, and uploads it to Minecraft only when you press Apply.

**Sharing logs**: **Save copy** writes the log with account names, your user name and access tokens removed. **Share
link** uploads that same cleaned copy (the last 25,000 lines) to [mclo.gs](https://mclo.gs) after you confirm, and puts
the public link on the clipboard. Nothing is uploaded unless you press it.

**Dark theme**: Settings, Theme, Dark (applies after a restart).

**Updates**: the launcher looks for a new release on GitHub (can be turned off). It installs an update by itself only
when the release is signed with the project's Ed25519 key and the signature checks out; otherwise it only shows a link
to the release page. See [`docs/RELEASING.md`](docs/RELEASING.md).

![Crash helper](docs/images/launcher-crash.png)

When the game stops with an error, the **crash helper** reads the log and crash report and says in plain words what
happened and which mod is to blame (missing or wrong-version mods, mod clashes, mixin failures, out of memory, graphics
drivers, shader packs, broken files), with buttons that fix the usual causes: turn the mod off, install what is
missing, update mods, give more memory, turn shaders off or repair the instance.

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
launcher-core/build/install/ff777/bin/ff777 search complementary --type shader --instance my263
launcher-core/build/install/ff777/bin/ff777 add my263 complementary-reimagined --type shader
launcher-core/build/install/ff777/bin/ff777 content my263 --updates
launcher-core/build/install/ff777/bin/ff777 preset my263 balanced
launcher-core/build/install/ff777/bin/ff777 crash my263
```

## License

[MIT](LICENSE). FF777 does not bundle Minecraft, Sodium, Iris, shader packs or other third-party content;
the launcher downloads them from their official sources (Mojang, Fabric, Modrinth) under their own licenses.
The launcher includes the [Pretendard](https://github.com/orioncactus/pretendard) font under the SIL Open Font License 1.1
and [TwelveMonkeys ImageIO](https://github.com/haraldk/TwelveMonkeys) (WebP images from Modrinth) under the BSD 3-Clause License.

---

## 한국어

FF777 Client는 두 부분으로 구성됩니다.

- **FF777 모드**: HUD(FPS, 좌표, 키스트로크, CPS 등) 커스터마이즈, 줌, 자유 시점, 채팅 개선, 공정한 범위의 PvP·브릿징 보조 기능을 제공하는 Fabric 모드
- **FF777 런처**: Java, Minecraft, Fabric, FF777 모드, 최적화·그래픽 모드(Sodium, Lithium, Iris)를 버전에 맞게 자동으로 설치하고 실행하는 런처

공식 Minecraft 제품이 아니며 Mojang 또는 Microsoft와 관련이 없습니다. FF777에는 자체 서버·사용 통계·추적이 없습니다([개인정보 안내](PRIVACY.md#한국어)). 기획은 [`docs/PLAN.md`](docs/PLAN.md)를 참고하세요.

### 모드

게임에서 **오른쪽 Shift**를 누르거나, Esc를 눌러 나오는 게임 메뉴 왼쪽 위의 **FF777** 버튼을 누르면 FF777 메뉴가 열립니다. 모듈마다 켜고 끄는 스위치가 있고, 설정이 있는 모듈은 설정 아이콘을
누르거나 카드를 우클릭하면 설정 화면이 열립니다. **HUD 편집**에서 위젯을 끌어서 옮길 수 있습니다. 끄는 동안 다른 위젯은 제자리에
있고, 옮기는 위젯은 화면 가장자리·가운데·다른 위젯에 자석처럼 붙습니다(금색 안내선, 겹치면 빨간 테두리). 위젯 위에서
마우스 휠을 굴리면 크기가 바뀝니다(50~200%). 마우스를 올리면 위젯 이름과 크기가 보이고, 우클릭하면 설정, **크기 100%로**,
숨기기를 할 수 있습니다. **위젯** 버튼으로 HUD 위젯을 켜고 끄고, **되돌리기**로 방금 한 일을 취소합니다(**초기화**는 크기도
100%로 되돌립니다). 위치는 화면 비율로 저장되어 해상도나 GUI 크기를 바꿔도 유지됩니다. 편집 화면에서 방향키로 선택한 위젯을
1픽셀씩(Shift는 10픽셀) 옮길 수 있고, 글자 폭이 바뀔 때 왼쪽·가운데·오른쪽 중 어느 쪽을 고정할지 고를 수 있으며, **프로필** 버튼으로
다섯 가지 배치(기본·PvP·건축·녹화·기타)를 바꿔 씁니다. **HUD 스타일**은 모든 위젯의 테마(FF777 남색·검정·흰색·금색·직접 지정),
배경 불투명도, 글자 그림자, 둥근 모서리, 금색 테두리를 한 번에 정합니다. **배치 코드 복사**는 위젯 배치를 짧은 코드로 클립보드에 넣고,
친구는 **코드 붙여넣기**로 같은 배치를 씁니다(배치만 담기며 다른 설정은 들어가지 않습니다. Ctrl+Z로 되돌림). 설정은
`config/ff777client.json`에 저장됩니다.

| 분류 | 모듈 |
|---|---|
| HUD | **HUD 스타일**, FPS, 핑, CPS, 좌표, 키스트로크, 장비 내구도, **세션 통계**(플레이 시간, 이동 거리, 설치·파괴 블록, 최고·평균 속도, 사망), **포션 효과**(아이콘, 레벨, 남은 시간 · 기본 효과 아이콘 대신 표시 가능), **나침반** 띠, **환경**(밝기·바이옴, F3과 같음), **사망 위치**(마지막으로 죽은 곳의 좌표·거리·방향), **서버 정보**(주소, 접속자 수, 접속 시간), **메모리**, **TPS**(서버가 초당 몇 틱으로 도는지 추정, 응답이 멈추면 알림), **인벤토리 HUD**(인벤토리 세 줄을 항상 표시), **스톱워치**(키 하나로 시작·정지·초기화), **웨이포인트**(키로 지금 위치를 저장하고 거리·방향 표시, 서버·월드별 저장) |
| PvP | **크로스헤어**(십자·T자·점·원·X자, 길이·간격·두께·색·테두리, 적중 시 색 변화), **콤보**, **리치 표시**(마지막 적중 거리), **공격 쿨다운** 막대, **PvP 경고**(내구도 부족, 토템 사용·남은 토템), **아이템 쿨다운**(엔더 진주, 방패 등), **체력 부족** 경고, **히트박스**(바닐라 F3+B를 메뉴에서), **활 충전·방패**(내 활·쇠뇌·삼지창 당김 정도와 방패가 올라갔는지) |
| 유틸리티 | 줌, **자유 시점**(왼쪽 Alt를 누른 동안 몸은 그대로 두고 3인칭으로 둘러보기), **토글 웅크리기**(웅크리기 키를 한 번 누르면 고정, 다시 누르면 해제), **속도계**(초당 블록, 세션 최고, 개인 기록), **블록 카운터**(남은 블록·화살, 부족하면 경고), **블록 테두리**(색·불투명도·두께), **채팅 개선**(시간 표시, 반복 메시지 (x3)로 묶기, 더 긴 기록, 최근 메시지를 골라 복사하는 **복사** 버튼), **탭 목록 핑 숫자**, **스크린샷 도우미**(찍은 직후 미리 보기, 클립보드로 복사), **서버 규칙 프리셋**, **토글 달리기**, **키 설정 프리셋**(조작 키 묶음을 저장해 두고 바꿔 쓰기, 겹치는 키 확인) |
| 화면 | **풀브라이트**, **낮은 불·방패**(불꽃 효과와 든 방패를 아래로), **파티클**(크리티컬·마법 부여 타격 파티클 양, 블록 파괴 파티클 숨기기), **스코어보드**(숨기기, 빨간 숫자 숨기기, 크기), **스트리머 모드**(내 닉네임·좌표·서버 주소 가리기), **옛 애니메이션**(1.7/1.8 느낌의 1인칭 손 동작, 보이는 것만 바뀜) |

26.3·1.20.4·1.16.5·1.8.9 모두 같은 모듈과 메뉴를 씁니다. 공통 `core`에 버전별 얇은 어댑터(`mod/v26_3`, `mod/v1_20_4`,
`mod/v1_16_5`, `mod/v1_8_9`)를 붙인 구조입니다. 1.8.9에는 공격 쿨다운·왼손·토템이 없어서 쿨다운 막대와 토템 경고가 나오지 않습니다.

자유 시점, 토글 웅크리기와 그 뒤에 더한 모듈(토글 달리기, 화면 모듈, 새 위젯)은 **기본으로 꺼져 있습니다**. 자유 시점은 카메라만 움직이고, 서버가 보는 시선이자 공격 방향인 플레이어의
회전은 바뀌지 않습니다. 토글 웅크리기는 내가 웅크리기 키를 누를 때만 바뀌고, 월드를 나가거나 죽으면 풀립니다. 대신 웅크려
주지 않습니다(모서리 자동 웅크리기 없음).

모든 기능은 게임이 이미 알려 주는 정보를 *보여 주기만* 합니다. 콤보·리치 표시·적중 색은 서버가 모든 플레이어에게 보내는
피격 애니메이션이 대상에게 시작됐을 때만 적중으로 셉니다. 공격 방식이나 닿는 거리는 전혀 바꾸지 않습니다. 속도 기록은 비행·
겉날개·탈것·넉백·순간이동을 빼고 재므로 공정하게 비교할 수 있습니다.

**서버 규칙 프리셋**은 특정 서버에서 일부 모듈을 잠시 끄고, 서버를 나가면 다시 켭니다(직접 고른 설정은 바뀌지 않습니다).
기본 규칙은 FF777이 정한 보수적인 기본값이며 **서버의 공식 입장이 아닙니다**. 일부러 적게 두었고, 지금은 Hypixel에서 리치 표시와
자유 시점을 끄는 규칙 하나뿐입니다. 설정 파일의 `serverpolicy.rules`에 직접 규칙을 추가할 수 있습니다(위 영어 설명의 예시 참고, 하위 도메인도
함께 적용됩니다).

### 런처

```bash
./gradlew :launcher-app:installDist
launcher-app/build/install/ff777-launcher/bin/ff777-launcher
```

Java가 함께 들어 있는 설치 파일(Windows `.exe`·`.msi`, Linux `.deb`·AppImage)은 jpackage로 만듭니다.
[`docs/INSTALLERS.md`](docs/INSTALLERS.md)를 참고하세요.

화면은 **홈**(선택한 인스턴스의 큰 PLAY 버튼, 플레이 시간, 즐겨찾는 서버 바로 접속), **인스턴스**(만들기·선택·복제·다른
인스턴스에서 설정 가져오기·다시 설치·삭제, 월드 백업, 모드팩 가져오기·내보내기), **서버**(즐겨찾는 서버의 실시간 상태: 접속자 수·핑·
MOTD, 고른 인스턴스로 바로 접속), **콘텐츠**(모드·셰이더·리소스팩), **스크린샷**(모든 인스턴스의 스크린샷 모아 보기: 미리 보기·
복사·열기·삭제), **통계**(날짜·월별, 인스턴스별 플레이 시간), **로그**(설치·게임 기록, 사본 저장·링크 공유), **설정**(언어, 밝은·
어두운 테마, 메모리, 저장 위치, 백업, 업데이트, 계정과 스킨) 여덟 페이지입니다. 인스턴스를 만들면 Minecraft, 버전에 맞는 Java(Mojang 제공),
Fabric(1.3.1~1.13.2는 Legacy Fabric), 그리고 Fabric이면 Modrinth에서 Sodium·Lithium·Iris·Fabric API와,
해당 버전용이 있으면 FF777 모드까지 설치합니다. 모든 파일은 공개된 해시값으로 검증합니다. 화면은 한국어와 영어를 지원합니다.

게임을 하려면 Minecraft: Java Edition을 가진 Microsoft 계정으로 로그인해야 합니다. 로그인은 Microsoft의 코드 입력 페이지
(`microsoft.com/link`)에서 하므로 런처는 비밀번호를 보지 않습니다. 저장하는 것은 Microsoft 갱신 토큰뿐이며, Windows는 사용자
계정 암호화(DPAPI), Linux는 데스크톱 키링(GNOME 키링·KWallet, `secret-tool`)에 넣습니다. 키링이 없으면 본인만 읽을 수 있는 파일에
저장하고 화면에 알려 줍니다. Minecraft 토큰은 디스크에 저장하지 않습니다.
개발 빌드(`FF777_DEV=1`)에서는 테스트용 오프라인 이름 실행도 됩니다.

**콘텐츠** 페이지에서는 [Modrinth](https://modrinth.com)의 모드·셰이더·리소스팩 중 인스턴스의 Minecraft 버전과 로더에 맞는 것만
찾아 스크린샷을 보고, 필요한 것까지 한 번에 설치합니다(셰이더를 넣으면 Iris도 함께). 파일은 언제나 Modrinth에서 받아 해시로
검증하며 따로 올려 두지 않습니다. 설치한 것은 켜고 끄기, 업데이트(정식 버전 사용자는 정식 버전으로만), 지우기가 됩니다.
셰이더에는 Modrinth의 성능 등급과 내 그래픽카드에 맞는지가 함께 표시됩니다.

**성능 프리셋**(저사양·균형·고사양)은 시야·시뮬레이션 거리, 입자, 그래픽 품질과 그에 맞는 Sodium 설정을 한 번에 바꾸고 키 설정 등
나머지는 그대로 둡니다. 그래픽카드는 게임 로그(없으면 시스템 정보)에서 읽어 이 PC에 맞는 프리셋을 추천하고, 새 인스턴스는 그
프리셋으로 시작합니다.

**모드팩**: 인스턴스를 Modrinth `.mrpack`으로 내보낼 수 있습니다. Modrinth에 있는 파일은 복사하지 않고 링크로 넣고, 나머지와
`config/`는 덮어쓰기 파일로 넣으며, `options.txt`는 선택했을 때만 넣습니다. 가져올 때는 모든 경로를 확인하고(모드·셰이더·
리소스팩·설정 등 정해진 폴더만), Modrinth·GitHub·GitLab에서 HTTPS로만 받으며, 모든 파일을 해시로 검증합니다.

**플레이 시간과 백업**: 인스턴스마다 플레이 시간과 마지막 플레이를 기록합니다. 게임을 끝내면 바뀐 월드를 `backups/<인스턴스>`에
zip으로 백업하고(기본 최근 5개 보관, 끌 수 있음), **월드 백업…**에서 새 월드 폴더로 복원합니다. 지금 월드를 덮어쓰지 않습니다.

**통계**는 최근 7일·30일·12개월의 플레이 시간을 전체 또는 인스턴스 하나로 보여 주고, 합계·플레이한 날·플레이한 날 평균·인스턴스
순위를 함께 보여 줍니다. 기록은 내 컴퓨터의 `play-log.json`에 400일 동안 두며 어디에도 보내지 않습니다.

**복제와 설정 가져오기**: **복제…**는 인스턴스를 새 이름으로 복사하고(월드는 선택했을 때만), **설정 가져오기…**는 다른 인스턴스의
게임 설정과 조작 키(`options.txt`, 1.12 이하와 그 이후의 키 형식을 바꿔 옮김)·FF777 모드 설정·서버 목록을 골라서 가져옵니다.
바뀌는 파일은 `*.ff777-bak`으로 옆에 남겨 둡니다.

**스킨**: 설정의 Microsoft 계정마다 **스킨** 버튼이 있습니다. 지금 스킨을 보고, PNG(64×64 또는 64×32)와 기본·슬림 모델을 고른 뒤
**적용**을 눌렀을 때만 Minecraft에 올립니다.

**로그 공유**: **사본 저장**은 계정 이름·사용자 이름·토큰을 지운 로그를 저장합니다. **링크 공유**는 확인을 누르면 같은 정리본(마지막
25,000줄)을 [mclo.gs](https://mclo.gs)에 올리고 공개 링크를 클립보드에 복사합니다. 누르지 않으면 아무것도 올리지 않습니다.

**어두운 테마**: 설정 → 테마 → 어둡게(다시 시작하면 적용).

**업데이트**: GitHub에서 새 버전을 확인합니다(끌 수 있음). 프로젝트의 Ed25519 키로 서명되고 서명이 맞는 릴리스만 스스로
설치하고, 그렇지 않으면 릴리스 페이지 링크만 보여 줍니다. [`docs/RELEASING.md`](docs/RELEASING.md)를 참고하세요.

게임이 오류로 꺼지면 **크래시 도우미**가 로그와 크래시 리포트를 읽어 무슨 일이 있었는지, 어떤 모드가 원인인지 쉬운 말로 알려
주고(필요한 모드 없음, 다른 버전용 모드, 모드 충돌, 믹스인 실패, 메모리 부족, 그래픽 드라이버, 셰이더, 손상된 파일), 모드 끄기·
필요한 모드 설치·모드 업데이트·메모리 늘리기·셰이더 끄기·다시 설치 같은 해결 버튼을 보여 줍니다.

> 새 런처는 Microsoft의 Minecraft 사용 승인이 필요합니다. 승인 전에는 로그인이 Minecraft 단계에서 멈추고 그 이유를 안내합니다.

같은 엔진을 명령줄로도 쓸 수 있습니다.

```bash
./gradlew :launcher-core:installDist
launcher-core/build/install/ff777/bin/ff777 install my263 --version 26.3
```

런처에는 [Pretendard](https://github.com/orioncactus/pretendard) 글꼴(SIL Open Font License 1.1)과
[TwelveMonkeys ImageIO](https://github.com/haraldk/TwelveMonkeys)(Modrinth의 WebP 이미지용, BSD 3-Clause License)가 포함되어 있습니다.

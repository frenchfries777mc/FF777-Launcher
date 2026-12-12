# Building the installers

The launcher is packaged with `jpackage` (part of the JDK). Every installer carries its own Java runtime, so players
do not need Java installed. Minecraft itself still runs on the Java runtime that the launcher downloads from Mojang for
each version.

| System | File | Gradle task | Built on |
|---|---|---|---|
| Windows | `FF777 Launcher-<version>.exe` | `:launcher-app:jpackageExe` | Windows, with the WiX Toolset |
| Windows | `FF777 Launcher-<version>.msi` | `:launcher-app:jpackageMsi` | Windows, with the WiX Toolset |
| Linux | `ff777-launcher_<version>_amd64.deb` | `:launcher-app:jpackageDeb` | Debian or Ubuntu, with `fakeroot` |
| Linux | `FF777_Launcher-<version>-x86_64.AppImage` | `:launcher-app:appImage` | Linux, with `appimagetool` |

All files land in `launcher-app/build/jpackage/installers/`. jpackage cannot cross-build, so each file is made on its
own system. `:launcher-app:jpackageImage` builds only the app folder (`launcher-app/build/jpackage/image/`), which is
what the installers are made from and is handy for a quick test.

## Requirements

* The JDK that runs Gradle provides `jpackage` and the bundled runtime, so it must be a full JDK with its `jmods`
  folder (Eclipse Temurin is fine). Use `-PjpackagePath=/path/to/jpackage` to pick another one.
* **Windows**: the [WiX Toolset](https://wixtoolset.org). JDK 21 works with WiX 3; JDK 24 and newer also work with WiX
  4 and 5. With WiX 5:

  ```powershell
  dotnet tool install --global wix --version 5.0.2
  wix extension add --global WixToolset.Util.wixext/5.0.2
  wix extension add --global WixToolset.UI.wixext/5.0.2
  ```

* **deb**: `dpkg-deb` and `fakeroot` (`sudo apt install fakeroot`). The package lists the system libraries it needs,
  named as on the system where it was built: a package built on Ubuntu 24.04 needs Ubuntu 24.04, Debian 13 or newer.
  For older systems, use the AppImage.
* **AppImage**: [appimagetool](https://github.com/AppImage/appimagetool) on `PATH` or passed with
  `-PappimagetoolPath=/path/to/appimagetool`. The task runs it in extract-and-run mode, so FUSE is not needed.

## What the installers do

* **Windows**: installs for the current user only (no administrator rights), lets the player choose the folder, and
  adds a Start menu entry in the FF777 group and an optional desktop shortcut. The MIT licence is shown during setup. A
  newer installer replaces an older install, because both use the same upgrade code (`winUpgradeUuid` in
  `launcher-app/packaging.gradle`; never change it).
* **deb**: installs to `/opt/ff777-launcher` and adds "FF777 Launcher" to the Games menu.
* **AppImage**: one file that runs on most Linux systems after `chmod +x`.

The installers do not touch the launcher's data folder, so instances, accounts and settings stay when the launcher is
reinstalled or removed.

## The bundled runtime

The runtime is cut down with jlink to the modules the launcher needs (found with `jdeps`), plus `jdk.naming.dns` for
server SRV records, `jdk.crypto.ec` and `jdk.charsets` for TLS and older servers, `jdk.localedata` (English and Korean
only) for dates, and `jdk.unsupported` and `jdk.accessibility` for FlatLaf, JNA and screen readers. It is about 60 MB.

Signed updates (see [RELEASING.md](RELEASING.md)) keep working with installed launchers: the update is unpacked into
the data folder and started with the bundled runtime's `bin/java`. That is why the runtime keeps its `bin` folder
(jlink's `--strip-native-commands` is not used), and why the module list is generous: a later launcher version that
needs a module this runtime lacks would fail to start, and the updater would then fall back to the installed version.
If a release adds a module, ship new installers with it.

## Building in GitHub Actions

`.github/workflows/installers.yml` builds the Windows and Linux files when started by hand (Actions, Installers, Run
workflow) or when a `v*` tag is pushed. It only keeps the files as workflow artifacts for download; it never creates or
changes a GitHub Release. Attaching installers to a release stays a manual step.

## Code signing

The installers are not code-signed yet. Windows SmartScreen will warn about an unsigned `.exe` and `.msi`, and some
antivirus programs flag unsigned launchers (see PLAN.md §7). Signing needs a certificate, which costs money, and is
planned before the first stable release.

## Checked so far

On Linux (JDK 21): `jpackageImage` builds and the app starts with the bundled runtime (Servers page with live status,
Statistics page); `jpackageDeb` builds a package with the right menu entry and dependencies; the AppImage folder is
assembled and starts from `AppRun`. On 2026-12-12 the Installers workflow built all four files (Windows `.exe` and
`.msi`, Linux `.deb` and AppImage) with JDK 25. Installing and starting them on a real Windows PC is still to be checked.

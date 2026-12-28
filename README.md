# WristBreeze

**English** · [Português](README.pt-BR.md)

Control your TCL split air conditioner from your Wear OS watch. Dark by design, so you can use it in bed without lighting up the room.

> **Unofficial project.** WristBreeze is not affiliated with, endorsed by or supported by TCL. It uses the same cloud service as the TCL Home app, which TCL does not document and may change at any time.

![WristBreeze screens: main, airflow height, airflow side, mode, more and brightness](docs/screens-en.png)

## What has been tested

Everything here was tested on a single setup:

- **Air conditioner:** TCL T-Pro 2.0 **TAC-12CHTG2-INV** (split, 12,000 BTU, inverter, cooling and heating, 220 V)
- **Watch:** OPPO Watch X (Wear OS, Android 14)

| Feature | Status on the real AC |
|---|---|
| **Vertical airflow (up/down positions and swing)** | ✅ Tested and working |
| **Horizontal airflow (left/right positions and swing)** | ✅ Tested and working |
| **Temperature up and down** | ✅ Tested and working |
| Turn on and off | ✅ Tested and working |
| Mode (cool, heat, dry, fan, auto) | ⚠️ Should work, not confirmed |
| Fan speed | ⚠️ Should work, not confirmed |
| Gentle breeze, Eco, Sleep, Health, Self-dry | ⚠️ Should work, not confirmed |

The features marked ⚠️ send the expected commands to a simulated AC, but nobody has checked how a real one reacts. **Please keep that in mind before installing.** If you try them, [tell us how it went](../../issues/new/choose).

### Will it work with my AC?

| Your AC | Expectation |
|---|---|
| TCL split that you already control with the TCL Home app | Should work. AC functions only show up if your unit reports them. |
| TCL portable or window unit | Uncertain. Mode and fan speed are hidden because these units may number them differently. |
| No Wi-Fi, or not in the TCL Home app | Will not work. |

## Requirements

- A watch with Wear OS 3 or later. Apple Watch and Tizen watches are not supported.
- Internet on the watch, through Wi-Fi or the paired phone.
- A TCL account **with an email and password**.
- A computer, only for the installation.

### Which TCL account to use

**Your usual account works.** If you sign in to TCL Home with an email and password, you can use the same ones on the watch. A second account is optional.

**Could TCL block the account?** It is possible, because this is an unofficial app. We do not know of any case, but we cannot rule it out. If it happened to your main account, you could also lose access to the AC in TCL Home.

To avoid that risk, use a second account just for the watch. You also need one if you sign in to TCL Home without a password, for example with Google.

1. Create a second TCL Home account, in the same region, with a password you do not use anywhere else.
2. In your main account, share the AC with it.
3. Sign in to the second account on the phone, accept the invitation and check that it controls the AC.

## Install

1. Download `WristBreeze.apk` from the [latest release](../../releases/latest).
2. Download [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) on your computer and unzip it. It contains `adb`.
3. On the watch, open **Settings > About watch** and tap the build or version number 7 times.
4. In **Developer options**, turn on **ADB debugging** and **Wireless debugging**. The watch and the computer must be on the same Wi-Fi network. Menu names vary between watches.
5. In **Wireless debugging**, tap **Pair new device**. Open a terminal in the Platform-Tools folder, run the command below with the address on that screen, and type the pairing code:

   ```
   adb pair IP:PORT
   ```

6. Go back one screen on the watch. It shows another address, with a different port. Use that one here:

   ```
   adb connect IP:PORT
   adb -s IP:PORT install -r path/to/WristBreeze.apk
   ```

7. Open **WristBreeze** on the watch and sign in with your TCL account.
8. Turn off wireless debugging and ADB debugging. They use battery and leave an access port open on your network.

On Windows PowerShell, macOS and Linux, type `./adb` instead of `adb` if the command is not found.

**To update**, install the new version the same way. You stay signed in.
**To uninstall**, remove it from the watch like any other app.

## Using it

- The button at the top opens the modes. The arrows open the airflow height and side.
- **•••** opens fan speed, the other functions, app brightness, language and sign out.
- **App brightness** goes from night colors (0%) to daylight colors (100%). It only changes the app, not the watch.
- Changing the mode turns off Eco and Turbo and resets the fan speed.
- **"AC did not confirm"** means the command was sent but the AC did not report the change. It may be offline, or the function may not be available in the current mode.

## Privacy

- The app talks only to TCL's servers and to the Amazon Web Services endpoints TCL uses. It has no ads, analytics or server of its own.
- The session stays on the watch, encrypted with a key held by the Android Keystore. The app stores a hash of your password (MD5, the format TCL requires), not the password itself. MD5 is weak, which is one more reason to use a unique password.

## Known risks

- TCL can change its service, and the app may stop working without notice.
- TCL could block accounts that use unofficial apps. See [which account to use](#which-tcl-account-to-use).
- The software comes with no warranty. See the [license](LICENSE).

## Build from source

You need JDK 17 and the Android SDK (platform 36).

```
./gradlew testDebugUnitTest assembleRelease
```

The APK goes to `app/build/outputs/apk/release`. Without a key of your own it is signed with your debug key, so it cannot update a copy installed from the releases page.

To try the app without an AC, run `python teste/simulador.py` and install the debug build on a Wear OS emulator. The debug build only talks to the simulator. The test login is in the script.

See [CONTRIBUTING.md](CONTRIBUTING.md) to report a model, add a language or send code.

## Credits

The communication with TCL's cloud follows [ha-tcl-home-unofficial-integration](https://github.com/nemesa/ha-tcl-home-unofficial-integration), by András Nemes (MIT). This app would not exist without that work. See [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

Released under the [MIT license](LICENSE). TCL and other names are trademarks of their owners and are used here only to say what the app works with.

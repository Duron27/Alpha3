# Alpha3: OpenMW for Android

Play Morrowind on your Android phone or tablet with [OpenMW](https://openmw.org), and a launcher that sets up the game, downloads whole mod lists and fixes them up for you. An iOS version is in the works.

**[Download the latest APK](https://gitlab.com/duron27/alpha3/-/releases/permalink/latest)** (Android 8.0 or newer, 64-bit ARM). On the release page, pick the file ending in `.apk`. There is also a [download page](https://alpha3-7fee67.gitlab.io/) with install steps.

**Coming from the cavebros builds?** This is the new home of `openmw-android` and `openmw-android-docker`, by the same developer. New releases are published here. The cavebros 2.7.4 app is signed with a different key, so Android will not install Alpha3 over it: back up your saves and settings, uninstall the old app, then install this one.

<p align="center">
  <img src="docs/screenshots/01-data.jpg" width="49%" alt="Data tab">
  <img src="docs/screenshots/05-mod-downloader.jpg" width="49%" alt="Mod Downloader">
</p>

## Contents

- [Quick start](#quick-start)
- [A tour of the launcher](#a-tour-of-the-launcher)
- [Downloading a mod list](#downloading-a-mod-list-mod-downloader)
  - [Free Nexus accounts](#free-nexus-accounts-slow-downloads)
- [Mod Tools](#mod-tools)
- [Free up space: remove overridden files](#free-up-space-remove-overridden-files-experimental)
- [Construction Set](#construction-set-experimental)
- [Settings, GPU driver and controls](#settings-gpu-driver-and-controls)
- [Help and search inside the app](#help-and-search-inside-the-app)
- [Updating](#updating)
- [Troubleshooting](#troubleshooting)
- [Building from source](#building) (for developers)

## Quick start

1. Install the [latest APK](https://gitlab.com/duron27/alpha3/-/releases/permalink/latest). Get your own copy of Morrowind (Steam, GOG or disc) and put its `Data Files` folder on the device.
2. Open the launcher. On the **Data** tab, press the folder button at the bottom and add the Morrowind `Data Files` folder. It becomes load order 1.
3. On the **Content** tab, tick `Morrowind.esm` (and `Tribunal.esm` / `Bloodmoon.esm` if you have them).
4. Press the **Play** button at the bottom right.

## A tour of the launcher

The bar at the top has two groups, switched with the **Mods | Settings** toggle on the left. The selected tab is outlined in gold. The icons on the right are Search, Help, Construction Set, and (with developer options on) Terminal and Kram.

On tablets and in landscape the Play button floats at the bottom right. In portrait on a phone, the usual bottom navigation is used instead.

| | |
|---|---|
| ![Data](docs/screenshots/01-data.jpg) | ![Content](docs/screenshots/02-content.jpg) |
| **Data**: the folders OpenMW loads files from. Later rows win when two mods have the same file. Drag the handle on the right to reorder; the Load Order number shows each row's position. | **Content**: the plugins (`.esm`, `.esp`, `.omwaddon`) found in those folders. Tick the ones you want. Masters go first. |
| ![Groundcover](docs/screenshots/03-groundcover.jpg) | ![Resources](docs/screenshots/04-resources.jpg) |
| **Groundcover**: plugins whose grass and plants OpenMW draws as groundcover. | **Resources**: archives (BSA) and other resource entries the game loads. |

The same screens in portrait:

<p align="center"><img src="docs/screenshots/16-portrait.jpg" width="40%" alt="Portrait layout"></p>

**Search** (the magnifying glass) looks through the mods in your lists. Use the chips under the box (All, Data, Content, Groundcover, Resources) to narrow it down.

![Search](docs/screenshots/13-search.jpg)

## Downloading a mod list (Mod Downloader)

The Mod Downloader fetches a whole list of mods from [modding-openmw.com](https://modding-openmw.com) (the same lists as the UMO tool), downloads each archive, unpacks it, runs the list's file actions, and writes a ready-to-use `openmw.cfg`.

**You need:** a [Nexus Mods](https://www.nexusmods.com) account and its API key, plenty of free space, and a network connection. Premium accounts download automatically. Free accounts confirm each file on the Nexus website; see [Free Nexus accounts](#free-nexus-accounts-slow-downloads) below. Nexus limits how many requests you can make per hour and per day; the limits are shown above the list.

1. Open **Mods > Mod Downloader**. The first time, it fetches the lists, which can take a moment.
2. Tap the list name at the top-left and pick a list. The number is how many mods it has.

   ![Choosing a list](docs/screenshots/07-downloader-list-picker.jpg)

3. Tap the **gear** to open **Download Options**:

   ![Download options](docs/screenshots/08-downloader-options.jpg)

   - **Allow Archive Extraction**: leave on to unpack what is downloaded. Turn off to download only.
   - **Sync, Download, and Extract** / **Only do the sync process**: the second only refreshes the list data and downloads nothing.
   - **Sync threads**: how many mods are looked up at the same time during the sync step. Lower it if requests fail or Nexus limits you.
   - **Wipe database**: clears the mod entries the app has stored so the lists are synced again. It does not touch files already on disk.
   - **Nexus API key**: paste your key and save it. **Remove API Key** signs it out.

4. Tap the **download button** at the top right to start. Each mod shows its progress, speed and extraction state. You can leave the screen and come back.
5. When the whole list is downloaded and unpacked, the list is installed into a **profile** of its own, `Alpha3/config/<list>` (for example `Alpha3/config/i-heart-vanilla`), and an **"<list> installed"** box tells you what was done:
   - **settings.cfg** is copied from your default profile (`Alpha3/config`), so your graphics and control settings carry over. If the profile already has its own `settings.cfg` (you installed the list before), it is kept.
   - **openmw.cfg** is *replaced* by the list's generated `Alpha3/OpenMW/<list>.cfg`. It is not appended: the generated file already holds the game's data folder, the fallback values, the archives, every mod folder and every plugin (Morrowind and the expansions too), so adding it to the default's lines would only list them twice.
   - Every `data=`, `content=`, `groundcover=` and `fallback-archive=` line is checked. If the file or folder is missing, the line is disabled with a `;` in front, and a backup is saved as `openmw.cfg.alpha3-check.bak`. The box says how many were disabled. Nothing is re-enabled automatically, so download the missing mod again and remove the `;` yourself.
   - Saves, screenshots and the navmesh of that list are kept in the profile folder too.
   - **Switch to <list>** makes the profile active; **Stay on current** leaves your active profile alone. **Review Logs** shows what happened, including any mods that failed.
6. **Profiles.** The menu at the top right has **Profile: <name>**. It opens the switcher: tap a profile to use it, create one by name (it starts as a copy of the default `openmw.cfg` and `settings.cfg`), or delete one. The **Default** profile is the plain `Alpha3/config` folder and stays in use until you switch. Everything that reads or writes `openmw.cfg` and `settings.cfg` (the Data, Content and Groundcover lists, the settings pages, Mod Tools, the navmesh, the log and crash views and the game itself) uses the active profile.
7. Open **Mod Tools** (below), then press **Play**.

### Free Nexus accounts (slow downloads)

Free accounts cannot download through the API, so Nexus needs a button press for every file. The launcher keeps that to one tap per file:

**You need:** to be signed in to Nexus Mods in your phone's browser (the launcher opens the pages in a browser tab, so it uses your existing sign-in), and your Nexus API key saved in **Download Options**. The API key and the browser must be the **same Nexus account**.

1. Tap the **download button** next to the list name, or **Download** on a single mod. For every file that is not already downloaded, the launcher opens that file's Nexus page in a browser tab. Only one tab is open at a time; the others wait in a queue. The biggest files are queued first so they are not left to the end.

   ![The Nexus file page](docs/screenshots/17-nexus-file-page.jpg)

2. Scroll down to the **Free: Slow download** box and press **Slow download**. The button is greyed out for a few seconds, then it turns on. **Do not press the blue "Fast download - free trial" button.**

   ![Slow download](docs/screenshots/18-nexus-slow-download.jpg)

3. The browser hands the file back to the launcher, which comes to the front and starts the download itself. The next file's page opens straight away, so repeat step 2 for each one. You do not have to wait for a download to finish before pressing the next button.
4. Files are saved in `Alpha3/OpenMW/CACHE` and unpacked into `Alpha3/OpenMW/Mods/<category>/<mod folder>`. The top of the list shows how many files are left, how many are downloading, how many are extracting and how many are waiting for the browser. Large files can take several minutes on a free account because Nexus limits their speed.

   ![Progress](docs/screenshots/19-free-download-progress.jpg)

   While a file is downloading, its card shows the percentage, speed and a progress bar, with a **Pause** button (it becomes **Resume**). Press **Skip this file** at the top of the list if a Nexus tab was closed and you want to move on.

   ![A download on its card](docs/screenshots/22-card-download-progress.jpg)

5. When every file is downloaded and unpacked, **Processing Complete** appears (see above). A single mod you downloaded from its card shows **Downloaded** with **Extract** and **Delete** buttons.

   ![A finished download](docs/screenshots/20-download-finished-card.jpg)

**Stopping and continuing.** A file is saved as `<name>.part` in `Alpha3/OpenMW/CACHE` and renamed only when it is complete, so a half-downloaded file is never unpacked. If the connection drops the launcher retries up to four times, continuing where it stopped. If you close the app or pause for a long time, press **Download** on the file again: the card says "Partial download (N MB)" and the download continues from that point after you press **Slow download** once more.

![A partial download](docs/screenshots/21-partial-download.jpg)

If something goes wrong:
- A message saying the browser is signed in as one Nexus user and the API key belongs to another means the two accounts differ. Use the key from the account the browser is signed in to.
- "Nexus refused the download" or "the link may have expired": the one-time key is only valid for a short time. Press **Slow download** again.
- If you close a Nexus tab without pressing **Slow download**, the queue waits for that file. Press **Skip this file** to move on, and download it again later.

Lists also carry the file *actions* that UMO runs after extracting a mod (remove, rename, copy, copy-rename and clean). The launcher runs the same actions after each archive is unpacked, so the result matches a UMO install.

## Mod Tools

Open **Mods > Mod Tools**. Tick the tools you want and press **Run selected**, or press **Run** next to a single tool. The log underneath shows what each tool did. When a run ends, the config is checked and lines with missing files are disabled, as above.

![Mod Tools](docs/screenshots/06-mod-tools.jpg)

| Tool | What it does | Writes |
|---|---|---|
| Clean plugins (tes3cmd) | Removes junk the Construction Set leaves in plugins | A cleaned copy; the original is backed up when **Replace cleaned plugins** is on |
| Merge records | Combines leveled lists, NPC/creature inventories, spells, AI, dialogue and similar records so mods that change the same record all work | `alpha3_merged.omwaddon` |
| Groundcover | Turns grass, ferns and kelp from your plugins into OpenMW groundcover | `alpha3_groundcover.omwaddon`, `alpha3_deleted_groundcover.omwaddon` |
| Light fixes | Rebalances every light for OpenMW's lighting | `alpha3_lightfixes.omwaddon`, `alpha3_lightfixes.log` |

The generated plugins go in the `alpha3_generated` folder, which the launcher adds to your data folders. Run the tools again whenever you change your load order or add mods.

With developer options on, Mod Tools also has **Realistic textures: Balmora (experimental)**. It downloads free CC0 photo textures from [Poly Haven](https://polyhaven.com) and blends their detail into about 35 of Balmora's textures (Hlaalu walls, roofs, roads, wood, stone), with normal maps. They go in `alpha3_realtex`, which is added after your other data folders so it wins. **Rebuild** makes them again, and **Remove** takes them out. The normal maps only show when **auto use object normal maps** is on.

## Free up space: remove overridden files (experimental)

Big mod lists often contain many files that a later mod replaces. OpenMW only ever loads the last one, so the others are dead weight.

1. Turn on **Settings > Launcher Settings > System & Debug > Enable Developer Options**. The section is hidden until you do.
2. Open **Mod Tools** and press **Scan**. This only counts files; nothing is deleted.
3. Check the numbers. If you want them gone, press **Delete N files** and confirm.

Things to know before you delete:

- Deleting is permanent. The only way back is to download the mod again.
- If you change the load order afterwards, a file you deleted might have been the one you wanted.
- Only files inside the launcher's `OpenMW/Mods` folder are touched. Plugins, archives and your Morrowind install are never touched.
- The launcher keeps a list of what it deleted (`alpha3_pruned.txt`), so unpacked mods are not downloaded and extracted again just because files are missing.
- Updating or re-extracting a mod can bring its files back. Scan again afterwards.

On a test list with 2,082 overlapping files, the scan found 1,138 overridden files (273 MiB) that were safe to remove.

## Construction Set (experimental)

A plugin editor in the launcher, made for touch, in the spirit of the original Construction Set and OpenMW-CS. Open **Construction Set** (the arch icon) from the menu.

- **Open** a plugin from your load order. Its masters are read too, so every record from `Morrowind.esm`, the expansions and your other masters is listed and can be changed in your plugin.
- **The official files are read-only.** `Morrowind.esm`, `Tribunal.esm`, `Bloodmoon.esm` and Bethesda's official plugins are never written, by the Construction Set or any other tool in the launcher. Picking one starts a new mod that has it as a master, and your changes go there.
- **New** makes an empty `.esp` (or `.omwaddon`) over the masters you tick. New plugins go in the `alpha3_cs` folder.
- **Only this plugin** (on by default when you open a mod) lists just what the plugin adds, changes or deletes, so a mod's changes don't get lost among the master's records. The type list shows the plugin's counts and puts the types it touches first. Turn it off to browse everything.
- **Records**: pick a type on the left, then search the list. Colours show what each record is: from a master, changed, new or deleted. **Create**, **Clone**, **Delete** and **Revert** work on the selected record. New records start with values that work (a new NPC gets a race, class, head and hair and is levelled by the game; a new weapon can be swung).
- **3D preview**: records with a model show it above the form. Drag to turn it, pinch to zoom, or open **Full screen** for the part and texture switches. An NPC shows its head and hair. Items with an icon can switch to **Icon**. Models and textures come from your data folders and their BSA archives, the same way the game finds them. Both Morrowind's NIF format (4.0.0.2) and the later 20.0.0.5 format that some mods use (for example Better Bodies' female body) can be shown.
- **Cells**: pick **Cell** to open a cell in a 3D view, drawn on the GPU (OpenGL ES 3). Every file's objects are merged the way the game merges them.
  - Tap an object to select it. **Look** turns the view with one finger; two fingers move and zoom.
  - **Move**, **Turn** and **Raise** drag the selected object. **Frame cell** shows the whole cell.
  - To get around, hold the arrows in the corner to fly forward, back and sideways, and the two on the left to go up and down. Double-tap a spot to fly to it.
  - **Full screen** gives the view the whole screen, with the tools on top. **Exit full screen** goes back, and whatever you selected stays selected.
  - **Live** keeps the view running: lights flicker and pulse as their flags say, and water moves.
  - The inspector has position, rotation and scale, plus owner, lock, door destination, count and the rest. **Place object** adds any item, NPC, creature or static. **Cell settings** edits lighting, water, region and flags.
  - Your plugin only stores what you changed. A moved or deleted master object becomes an override in your plugin, and the master stays as it was.
- **Record editor**: a form for every subrecord. Numbers, text, flag chips, drop-downs for skills, attributes and magic effects, and pickers for references to other records (inventory items, spells, scripts, sounds). Subrecords can be added and removed.
- **Undo** and **Redo**, **Header** (author, description, masters) and **Save**. Saving writes to a temporary file, keeps the previous save as `<name>.bak`, then offers to add the plugin to your load order.

Supported record types are game settings, globals, classes, factions, races, skills, magic effects, scripts (header only), regions, birthsigns, sounds, sound generators, spells, land textures, enchantments, body parts, statics, doors, activators, containers, lights, NPCs, creatures, every item type, and levelled items and creatures. Any record or subrecord the editor doesn't know is kept byte for byte. A plugin that is opened and saved without changes comes out identical (checked on `Morrowind.esm`, `Tribunal.esm`, `Bloodmoon.esm` and several mods).

Not yet: dialogue, script text, landscape (exterior cells show their objects without the ground), animated NPCs and creatures, full NPC bodies in the preview, and path grids. Use OpenMW-CS on a PC for those for now.

## Settings, GPU driver and controls

The **Settings** group has Launcher Settings, Settings.cfg, Controls and (with developer options on) a Developer Menu.

![Launcher settings](docs/screenshots/09-settings-launcher.jpg)

**Change the GPU driver.** Open **Settings > Launcher Settings > Graphics & Performance**. Turn on **Use Freedreno driver** to use an open-source Turnip driver instead of the device's own. Pick the bundled driver, or download another from the list or from a link to a driver `.zip`. Only install drivers you trust. Close and restart the game for the change to apply.

![Graphics and performance](docs/screenshots/12-graphics-performance.jpg)

**Pick a renderer.** In the same section, **Renderer** chooses how the game draws: **Device** (the phone's own OpenGL ES, the default), **ANGLE** or **Zink** (OpenGL on top of Vulkan), or **Vulkan** (native Vulkan, still in development). Vulkan starts at the newest version the driver offers (1.2, else 1.1, else 1.0). On a Galaxy Tab S6 (Adreno 640) native Vulkan was the fastest in the benchmark below: about 43 fps with Samsung's driver and 40 with Turnip, against 35 for Device.

**Benchmark: Vivec fly-through.** Press **Run** under Graphics & Performance. It flies over Vivec for about two minutes, the same way every time: the base game only (no mods), the reset settings with a long view distance, the screen's own resolution, clear weather at noon, and no post-processing or frame generation. Your chosen renderer and GPU driver are used, so you can compare them. Afterwards a box shows the average fps, how each part of the route went against your last run, and settings to try. **Apply to my settings** writes the ones you tick into your own settings, and **Run again** tries them. Results are saved in `Alpha3/benchmarks/flythrough-*.txt`.

**Point light shadows (experimental).** Candles, lanterns and torches can cast shadows from the objects near them, on both GLES and Vulkan. They are off by default. To turn them on, add these to the `[Shadows]` section of `settings.cfg`:

    point light shadows = 8
    point light shadow resolution = 512
    point light shadow faces per frame = 8

`point light shadows` is how many lights cast shadows at once (0 to 16, 0 is off). It needs a lighting method other than clustered. Every shadowed light costs frame time, so start low on a phone. Other settings:

- `point light shadow darkness`: how dark the shadow is, from 0 to 1 (default 0.5).
- `point light shadow near`: lower it to let small objects close to a light cast shadows.
- `point light shadow from own object`: whether a light's own object shadows it, such as a lantern's frame or a candle's wax.

The game's `settings.cfg` explains each one.

**Settings.cfg** is the game's own settings file, shown as a list of options:

![Settings.cfg](docs/screenshots/10-settings-cfg.jpg)

### Add, edit and delete on-screen buttons

Open **Settings > Controls**. **Configure Controls** starts the game in control-editing mode. **Reset Controls** puts the default layout back.

![Controls](docs/screenshots/11-controls.jpg)

In the game:

1. Tap the **expand arrow** to open the menu, then the **edit icon** to enter edit mode. Tap the icon again to leave it.
2. **Add:** in edit mode, tap the red **+** to add a button. The same + switches on the right thumbstick if it is off.
3. **Move:** press and hold a button, then drag it. It snaps to the grid when you let go.
4. **Edit:** tap the spinning **yellow dots** on a button. The settings box has Options, Interact, Colors and Vibration, plus an icon from a URL, *toggleable*, *show in mouse UI* and *Apply Globally* (use the style on every button).
5. **Resize or delete:** use the **Increase Size / Delete / Decrease Size** row in the same box. **+** makes the button bigger, the bin deletes it, and **-** makes it smaller.
6. Scroll to the bottom and press **Close**, then leave edit mode.

The first time you start, the **Configure Controls Tutorial** walks you through this.

## Help and search inside the app

The **?** icon in the top bar opens the in-app guide. It has the same how-tos as this page, and a search box that finds an answer from a few words (try `nexus`, `load order`, `driver` or `crash`). A search with one or two matches opens the answer straight away.

| | |
|---|---|
| ![Help](docs/screenshots/14-help.jpg) | ![A help topic](docs/screenshots/15-help-topic.jpg) |

## Updating

On Android the launcher looks for a new release once a day when it opens, and shows a banner when there is one. Press **Update**, and confirm in Android's own window. The first time, Android also asks you to allow Alpha3 to install apps. Your mods, settings and saves stay. **Later** hides that release for a week. The switch and a **Check now** button are in **Settings > Launcher Settings > System & Debug**.

## Troubleshooting

- **The game does not start or crashes.** Open the menu (the three lines at the top right) and choose **View last crash**. **Settings > Launcher Settings > System & Debug** has the custom log output.
- **A line in `openmw.cfg` starts with `;`.** Its file was missing when the launcher checked, so it was turned off. Download the mod again and remove the `;`.
- **No Morrowind files found.** Check that the first Data row points at the folder that contains `Morrowind.esm`.
- **Downloads stop.** Check the Nexus limits above the list, the free space shown in the downloader, and your connection.
- **Black screen or graphics glitches.** Try a different GPU driver or renderer (see above). Device is the safest renderer.

---

# For developers

OpenMW for Android and iOS, built from one repo with **one shared native build** (`cpp/CMakeLists.txt`).

```
androidApp/   Native Android app (Compose + Hilt). Gradle externalNativeBuild -> ../cpp
composeApp/   Kotlin Multiplatform launcher: the iOS "ComposeApp" framework (+ an Android library)
iosApp/       Xcode project. Embeds the ComposeApp framework and the natively built libs
cpp/          Shared C++ build: vcpkg deps, OpenMW, MoltenVK (iOS), Alpha3/kram/dethrace/MegaMod (Android)
```

## One CMakeLists, two platforms

`cpp/CMakeLists.txt` detects the platform (`ALPHA3_PLATFORM` = `android | ios | ios-simulator`) and
branches on `ALPHA3_IS_ANDROID` / `ALPHA3_IS_IOS`. Everything platform specific is chosen there:

| | Android | iOS |
|---|---|---|
| OpenMW source | `OursCodeur/openmw` `clockwork-alpha` | `OursCodeur/openmw` `clockwork-alpha` |
| OpenMW patches | `cpp/openmw/patches/android/` | `cpp/openmw/patches/ios/` |
| Extra vcpkg ports | none (official ports) | `cpp/vcpkg-extras/ports-ios/` (sdl2, luajit) |
| Graphics | glad + GLES / Vulkan | SDK GLES3 + static MoltenVK |
| Output goes to | `androidApp/src/main/{jniLibs,assets}` | `iosApp/{EmbeddedLibsDevice,EmbeddedLibsSim,OpenMWAssets}` |
| Extra targets | `Alpha3`, `kram`, `dethrace`, `uqm` | `device_ipa` |

Shared by both: `cpp/vcpkg-extras/{vcpkg.json,ports,triplets}` (platform-conditional entries).

## Building

Android (Linux/macOS, NDK 29.0.14206865):

    ./gradlew :androidApp:assembleDebug

iOS (macOS + Xcode only):

    ./gradlew :composeApp:buildNativeIos                          # device libs (default)
    ./gradlew :composeApp:buildNativeIos -PnativeIosPlatform=both # + simulator
    open iosApp/iosApp.xcodeproj                                  # then Run

Xcode's build phase calls `./gradlew :composeApp:embedAndSignAppleFrameworkForXcode` from the repo root,
which also triggers the native build for the platform Xcode is targeting.
`-PnativeIos=false` skips the native build. Signed `.ipa`: `cmake --build composeApp/build/cmake-ios --target device_ipa`.

iOS runs stock OpenMW (`cpp/openmw-upstream`, patches `common/` + `ios/`) on Apple's OpenGL ES 3.0, through glad and the
same OSG GLES patches as Android (`cpp/vcpkg-extras/ports/openmw-osg`). Apple's OpenGL ES stops at 3.0, so there are no
compute shaders (clustered lighting and compute ripples are off). `-DALPHA3_IOS_OPENMW_FORK=ON` builds the Vulkan fork
(MoltenVK) instead.

TestFlight: `iosApp/ci/testflight.sh` builds the device libraries, archives and uploads to App Store Connect, signed
automatically through an App Store Connect API key (`ASC_KEY_ID`, `ASC_ISSUER_ID`, `ASC_KEY_P8` or `ASC_KEY_P8_BASE64`).
The GitLab job `iosTestFlight` (disabled for now: it is named `.iosTestFlight` until a Mac runner is set up) runs it on tags (and by hand) on a Mac runner tagged `$IOS_RUNNER_TAG` (default `macos`).

## Licensing

See `LICENSE`, `THIRD_PARTY_NOTICES.md`, `RELEASE_COMPLIANCE.md` and `3rdparty-licenses.txt`.

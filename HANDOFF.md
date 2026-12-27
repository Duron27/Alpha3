# Handoff: Alpha3 (2026-11-02)

Alpha3 is an Android launcher plus a build of stock OpenMW. Repo: `/home/arinmal/AndroidStudioProjects/alpha3`, branch `main`. Nothing from this session is pushed.

## Rules the user has set (follow them)
- **Commit only when asked.** Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. The user likes small separate commits so they can revert one feature during testing.
- **Before installing on the phone**, run `adb -s RF8N124YRQX shell pidof com.alpha3.launcher`. It must print nothing (the game is closed). Install with `adb -s RF8N124YRQX install -r <apk>`.
- **Keep engine features in the support library** (`cpp/openmw-upstream/support/`, wired in through OSG RuntimeHooks) and the openmw-osg vcpkg port. OpenMW patch hunks (`cpp/openmw-upstream/patches/common/00NN-*.patch`, git format-patch style) stay minimal: just a call into support.
- **Trees:** the tree generator in the openmw-oblivion project is `treegrower.*`. Never call it SpeedTree, and never use the leaked SDK.
- **Shaders:** GLSL 1.20 style, checked with `glslangValidator`. Texture units 11–15 are reserved on the phone (8 is the rain map, 9 the footprints).

## Build
- `./gradlew :androidApp:assembleRelease -q` builds `androidApp/build/outputs/apk/release/androidApp-release.apk`.
- OpenMW is patched and built as an ExternalProject in `androidApp/.cxx/RelWithDebInfo/3p164l22/arm64-v8a/openmw-upstream/openmw_upstream-prefix/src/openmw_upstream`. That tree is the place to read engine source.
- Engine log on the phone: `adb logcat` (OpenMW logs through `logcat.cpp`).

## Commits made this session (on top of `3a2203d`)
| Commit | Content |
|---|---|
| `5219973` | F2 menu: ground mist pass, cloud tuning, live-gated options |
| `e6b5b22` | Occlusion buffer default 768 wide (was 2048) |
| `8c1abbc` | Thermal: view, grass and shadow distances follow phone temperature (patch 0023) |
| `a4aa2ec` | TODO updates |
| `20e9dad` | Grass fire: fire and lightning spells set grass alight (patch 0024, `grassfire.cpp`, `grassfire.glsl`, `fireparticles.glsl`) |
| `0ab5399` | Wet ground: rain drips off things (`drips.glsl`), footprints |

## The open problem: 60 → 40 fps
- A tester got 60 fps at a fixed spot in a save on `8cbbd0a`, and 40 fps with the newest APK, using the same settings. The cause is unknown.
- Suspects, all changed since `8cbbd0a`:
  - everything in `3a2203d`: F2 passes for water, clouds, air, mist and sharpen; wet ground; fuller leaves; birds
  - occlusion buffer 2048 → 768
  - thermal backoff
  - grass fire shader injection into the terrain
  - wet ground maps, footprint cameras and drips
- The benchmark below was built to find it. **Next step: get the two benchmark `.json` files from the tester and run `benchcompare.py` on them.**

## Benchmark (UNCOMMITTED, in the working tree)
**Files:**
- `support/src/benchmark.cpp` (new)
- `support/buildid.cmake` (new): writes `generated/buildid.hpp` with `ALPHA3_BUILD_COMMIT` and `ALPHA3_BUILD_TIME`
- `tools/benchcompare.py` (new)
- small hooks:
  - `experimental.cpp`: the "benchmark" option on the Testing page (`a3_testing`), `setGrassOn`, `benchmarkMenu()` in `experimentalLiveUpdate`
  - `occlusionculling.cpp`: `occlusionOn`/`occlusionPause`
  - `wetground.cpp`: `wetGroundPause`, `lastRain`
  - `hooks.cpp`:
    - `benchmarkFrame` in `renderingTraversals`
    - `benchmarkDrawableAdded` in `drawableAdded`
    - `benchmarkGlInfo` in `extensionsRead`
  - `support.hpp`: declarations
  - `support/CMakeLists.txt`: the source file and the `alpha3_build_id` target

**What it does:**
- **Trigger:** in the F2 post-processing window, enable the `a3_testing` technique, tick "benchmark" and close the window. It turns itself off afterwards.
- **Run:** 5 s warmup, then 15 phases of 2.5 s settle plus 5 s measure:
  - baseline
  - no shadows (`MWShadowTechnique::disableShadows(true)`, current state read through a member pointer)
  - removed with the scene camera's cull mask: terrain, groundcover, statics, objects, actors, water, sky, effects, the whole scene
  - support-library toggles: no grass, no occlusion culling, no wet ground extras
  - baseline again (shows heat drift)
- **Measured:**
  - frame intervals (mean and percentiles)
  - all OSG viewer and camera stats per frame, read 3 frames late through the locked `osg::Stats::report()`, with "rendering", "gpu" and "scene" collection switched on; GPU time comes from timer queries
  - per phase: `/proc/stat` CPU busy, process cores, thermal zones, battery temperature, CPU and GPU clocks, GPU busy
- **Header:** build, device properties, GL strings, environment, eye position and look direction, rain, all settings, and the F2 values (`shaders.yaml`).
- **Holds the view:** OpenMW's idle vanity camera starts after 30 s without input (`files/data/scripts/omw/camera/camera.lua`). The benchmark pushes an SDL mouse motion with zero movement every 0.5 s to reset that timer (`holdView`).
- **Output:** `/storage/emulated/0/Alpha3/benchmarks/benchmark-<date>-<commit>.json` plus a `.txt` table with `data\t` lines that the next run reads to compare against. An on-screen MyGUI panel (`DialogBG` + `MonoFont`, layer "Notification") shows the table until F2 opens, with "then" columns comparing against the previous run.
- **PC side:** `python3 cpp/openmw-upstream/tools/benchcompare.py A.json B.json` prints a fairness check, the baseline, per-part costs ranked by growth, and the stats that changed most. With one file it prints a summary.
- **Status:** builds. Its output has not been seen from a real run yet, so the first real run is the test: the panel layout, the stat key names (the script expects "GPU draw time taken", "Cull traversal time taken" and similar on camera `SceneCam`), and whether the zero mouse motion stops the idle pan.
- **Commit:** when the user asks, commit it as one commit, e.g. "Benchmark: the frame measured part by part, saved and compared (F2 Testing page)".

## Test APKs on the Desktop
- `~/Desktop/Alpha3-NEW-0ab5399-40fps-benchmark.apk`: the current tree with the benchmark. Installed on the user's phone. Started from F2.
- `~/Desktop/Alpha3-OLD-8cbbd0a-60fps-benchmark.apk`: `8cbbd0a` with the benchmark backported.
  - That commit has no F2 pages, wet ground or forced weather, so those are stubbed.
  - It starts by itself once the world has been drawn for 20 s after a load.
- `handoff/build_both.sh` rebuilds both:
  1. builds NEW
  2. stashes `cpp/`
  3. checks out `8cbbd0a`
  4. brings the benchmark files over from the stash
  5. applies `handoff/adapt_old.py`
  6. builds OLD
  7. restores `main` and pops the stash (in a trap)
- Each switch rebuilds OpenMW, about 5–10 minutes. Check `git stash list` afterwards; it should be empty.

## Phone test setup (user's phone, adb RF8N124YRQX)
- **Test mod:** `/storage/emulated/0/Alpha3/OpenMW/Mods/Alpha3Test/`
  - `alpha3-test.omwscripts` → `PLAYER: scripts/alpha3test/player.lua`
  - effects: 20000 magicka kept topped up, magic skills at 100, 17 fire and shock spells
  - It is enabled in the profile `openmw.cfg` (`data=` and `content=` lines). The backup is `openmw.cfg.before-alpha3-test`; restore it to remove the mod.
- `thermal mode = auto` is set in the profile's `settings.cfg`.

## Other pending items
- **Grass fire:**
  - Last tuning, from user feedback:
    - spreads at 1/4 the speed and 1/3 the size of the first version
    - regrows in half the time (30 s setting, about 15 s regrowth)
    - flames redone as fbm turbulence teardrops
  - The user has not confirmed it now looks realistic.
  - Tuning lives in `support/src/grassfire.cpp` (`struck()`, `update()`) and `experimental/fireparticles.glsl`.
- **Footprints and drips** need `[Experimental] wet ground = true`. Drips also need "dry under objects".
- Untracked `HANDOFF.md` and `handoff/` are this note and its scripts. They aren't meant to be committed unless the user wants them.

## Seamless cells and doors (2026-11-05, UNCOMMITTED, waiting for the user to try it)
**Off by default since 2026-11-08** (user's request): `seamless cells`, `seamless doors` (and so live cells, patch 0027)
are `false` in `alpha3.cfg` and in `seamless.cpp`'s fallbacks, and `[Shadows] point light shadows` is `0` (`alpha3.cfg`,
`pointshadows.cpp`). Profiles made before keep whatever their settings.cfg says.
Files: `support/src/seamless.cpp` (settings), `support/src/doorportal.cpp` (the stencil portal),
`support/include/alpha3/upstream.hpp`, `support/CMakeLists.txt`, `cpp/settings/alpha3.cfg` (`[Cells]`), and patch
`0024-Seamless-cells-no-loading-screen-and-doors-open-onto.patch` (scene.cpp quiet listener; new
`mwworld/seamlessdoors.cpp/.hpp`; hooks in `mwclass/door.cpp`, `worldimp.cpp`, `apps/openmw/CMakeLists.txt`).
- `[Cells] seamless cells`: no fade or loading screen on any cell change after the first. Loading still happens
  synchronously, so there is a hitch while the cell loads.
- `[Cells] seamless doors` (`mwworld/seamlessdoors.cpp`): a door between an exterior and an interior (or two
  interiors) works both ways. From outside, the real door is hidden and the interior's door is drawn in the portal
  swinging into the room. From inside, the real door swings into the room and the portal shows outside: objects within
  7000 units, terrain chunks, a sky gradient from the weather's fog and sky colours with the weather's clouds over it (support
  `doorportal.cpp` clear pass; `weather.cpp` passes them through `Alpha3::setOutsideClouds`), and fog. The interior's and the
  exterior's NPCs and creatures (up to 16) idle in the portal. Both sides' content is built 4 ms a frame while the door
  swings (1.1 s), so crossing builds nothing.
- Walking through: `Alpha3::doorwayPassable` (asked by `actorconvexcallback.cpp` and `movementsolver.cpp`'s contact
  callback) lets the player through walls, the door, and a lintel in a box around the doorway (depth 100). Floors still
  hold them, except upward faces more than 12 above the door's floor within 40 of the plane: interior doorways have a
  sill and a low lintel (141 high at the Cornerclub) that used to stop the player going out. Crossing happens when the
  player's centre passes the door plane: `changeToCell(..., false)`, then `moveObject`/`rotateObject` to the same place
  and heading, then the other door opens behind them.
- Tested on the tablet at Balmora, South Wall Cornerclub: in and back out by walking, NPCs seen through the door both
  ways. Crossing costs OpenMW's cell change, about 70 ms in and 110–160 ms out. `preload cell cache max = 25` (in
  `alpha3.cfg`) stops the preloader warning and helped a little.
- Test: `scratchpad`-style `setup.sh` loads the save, teleports out of the Cornerclub and faces the door from 175
  units. Activate with the button at (685,1338), walk with the left stick (swipe from 455,1190), turn with the right
  stick (swipe from 2053,1265). (An earlier "input freeze" was a turn swipe that missed the stick; not a bug.)
- Crossing hitch profiled (simpleperf, 2026-11-05): of ~140 ms going out, ~90 ms CPU is OpenMW's `Scene::insertCell`
  for the 9 exterior cells: model cloning 24%, NPC animation build 22%, physics addObject 20%. Removing it means
  loading the cell over several frames (an engine change, not started).

## Texture memory: every texture is held twice (found in openmw-xenon, 2026-11-08, NOT applied here)
Found while porting Alpha3's Vulkan renderer to the Xbox 360 (`~/AndroidStudioProjects/openmw-xenon`, which copies
`cpp/openmw-upstream/support/src/vulkan/` at `15ef7f8` into `renderer/from-alpha3/`). It applies to Alpha3 as it
stands; nothing in this repo has been changed.

- **How textures load:** OpenMW reads a DDS straight out of the BSA through a stream over that file's slice of the
  archive (`Files::openConstrainedFileStream`, an 8 KB buffer; the archive is never unpacked or held). OSG's DDS
  reader keeps the DXT1/3/5 blocks and mipmaps compressed in an `osg::Image`, and the Vulkan renderer maps them to
  BC1-3 (`resources.cpp`, the `GL_COMPRESSED_*_S3TC_*` cases) and uploads the blocks as they are. Kept compressed, a
  512x512 texture with mips is ~171 KB (DXT1) or ~341 KB (DXT5) against ~1.33 MB as RGBA8. Only uncompressed sources
  (TGA/BMP, generated maps) go up as RGBA8, RGB padded to 4 bytes.
- **The waste:** after the upload the `osg::Image` stays in the heap, so each texture sits once in CPU memory and once
  in GPU memory. OSG would drop it only for textures with `setUnRefImageDataAfterApply(true)`, and OpenMW never sets
  that on NIF textures: `engine.cpp` calls `SceneManager::setUnRefImageDataAfterApply(false)` ("keep to Off for now to
  allow better state sharing"), and `SceneManager::mUnRefImageDataAfterApply` is set but never read anywhere. Only
  MyGUI's static textures set it. Alpha3's Vulkan renderer doesn't look at the flag at all. This likely holds for the
  GL path too, since NIF textures never get the flag (not checked on Alpha3).
- **The fix in openmw-xenon** (`Resources::releaseImages` in `renderer/from-alpha3/src/vulkan/resources.cpp`, under
  `__XSDK__`; here it would go in `cpp/openmw-upstream/support/src/vulkan/resources.cpp`): after a successful upload in `Resources::texture()`, if every image of the texture has a file name and
  isn't `DYNAMIC`, call `texture.setImage(i, nullptr)` for each and set the entry's `mSource` to null, so the next
  frame's "same source" check keeps the upload instead of retrying. Images the game writes into (fog of war, the
  global map overlay, terrain blend maps) have no file name and are left alone. OpenMW's image cache keeps the image
  a few seconds longer (`cache expiry delay`), so models loading meanwhile still find it. The GPU copy lives as long
  as the `osg::Texture` (it's never evicted while the texture is alive), so the pixels are never needed again.
- **Reads of `getImage(0)` checked:** `shadervisitor.cpp` (normal and specular map names: runs when a model loads,
  before upload, and null-checks), `terrain/material.cpp` (normal map format, null-checked), `texturereport.cpp`
  (debug). All tolerate a null image.
- **Risk:** the draw thread clears `texture->_image` while a loading thread might read it (the SharedStateManager
  comparing textures). The image cache still holds the image, so a stale read isn't a freed one, but it is a data race.
  Shared-state merging also no longer matches an uploaded texture with a new one of the same image, so that image can
  end up on the GPU twice.
- **Why it matters:** on the console (512 MB shared) Seyda Neen had 206 MB of heap in use with 591 cached images, and
  16 MB free. How much the release frees there isn't measured yet: the build reports textures released and MB of
  pixels in `user/stats.log`. On Alpha3, measure before and after in the same save, e.g. heap and RSS from
  `dumpsys meminfo com.alpha3.launcher`, if phones run short of memory.

## Touch cursor movement and the cursor magnifier (2026-11-08, committed)
**Cursor smoothness** (`androidApp/.../SdlEngineBridge.kt`; every relative mouse move from the right thumbstick,
dynamic buttons and touch areas goes through `onNativeMouse` there):
- Cause, measured on the SM-T720 (screenrecord + frame-by-frame cursor tracking, `getevent -lt`): the panel reports a
  slow drag in 1-px steps, x and y in separate reports, a slow diagonal being runs of 3-5 steps on one axis then the
  other. The controls apply a fixed ~2 game px per screen px (4 screen px at the 1280x800 window), so the finger's
  wobble showed as stairs ("etch a sketch"). SDL2's `Android_OnMouse` also casts motion to int, dropping fractions.
- Fix, in order: pointer acceleration while OpenMW's cursor is shown (`GAIN_SLOW` 0.45 under `ACCEL_SLOW` 150 game
  px/s, `GAIN_FAST` 1.4 over `ACCEL_FAST` 1500, smoothstep between; look mode keeps plain gain), a 1€ filter run per
  display frame on Choreographer (`MIN_CUTOFF_HZ` 1.0, `BETA` 0.02), then the int remainder carried (`carryX/Y`, as
  `IosEngineBridge` already did). Clicks flush the waiting motion first. `MouseIcon` draws at `getMouseX() +
  Engine.mouseFractionX()` so the arrow moves between game pixels.
- What did not work: the fraction carry alone, and a fixed 20 ms smoothing (the user found that worse). The user called
  the acceleration build "perfect, or at least better". iOS has only the carry.

**Cursor magnifier** (`[Experimental] cursor magnifier = false`, `cursor magnifier zoom = 2.0`, `cursor magnifier size =
140` dp): Android's `android.widget.Magnifier` on SDL's SurfaceView (`AndroidSystemServices.showMagnifier`, Android
10+), driven each frame by `CursorMagnifier` in `ui/controls/mouse.kt`. With the cursor shown the lens is centred on
OpenMW's cursor point (sub-pixel), and `pointer_arrow.png` is drawn over it as the Magnifier's overlay at MouseIcon's size
and offset, tip on the centre: the magnified spot is where the click lands. In look mode it sits on the screen centre
(crosshair), no arrow. The SurfaceView's buffer is the [Video] resolution stretched over the view (1280x800 on the
2560x1600 tablet); Magnifier reads the buffer as if view sized, so the source point is scaled by buffer/view and the zoom
divided by it (without that it sampled twice as far out at 1x). Clipping is off so the lens is not pushed in at the
screen edge. The switch is a small zoom button on the right thumbstick's top-right (`UIStateManager.magnifierOn`, now in the gamecontrols library),
there while the setting is on. Checked on the tablet's main menu 2026-11-08. The settings editor only lists keys already
in the profile's settings.cfg, and existing profiles do not get new keys from `alpha3.cfg`; they were added to the
tablet's by hand.

## Lua mod creator (2026-11-08) — compiles, host tests pass, NOT yet tried on a device

Entry: Construction Set start screen → "Lua mods". Code in `composeApp/src/commonMain/kotlin/org/alpha3/launcher/cs/lua/`:
- `LuaApi.kt` — loads `composeResources/files/lua_api.json`, the API catalog (46 modules, 293 types, 793 functions,
  38 handlers, 22 built-in events). The catalog is generated by `cpp/openmw-upstream/tools/lua_api_catalog.py` (re-run it
  after an engine update). It reads:
  - the engine's LuaDoc (`assets/libopenmw-upstream/resources/lua_api`, vfs interfaces, openmw_aux)
  - multiplayer `net`/`modstore` + `docs.patch` (applied in a temp dir)
  - `tools/lua_api_extra/` (undocumented multiplayer bindings `setMovementOverride`, `addMainMenuButton`)
  - handlers found in the engine source (`mwlua/*scripts.hpp`, `_`-prefixed ones skipped)

  The docs come from the built engine tree under `androidApp/.cxx/.../openmw_upstream`. `contexts()` reads per-function
  limits from the doc text ("Can be called only from a global script").
- `LuaModel.kt` — the mod: scripts by kind, handlers (`Trigger`), blocks, values (`Expr`) and settings. It is saved as
  `alpha3-luamod.json` in the mod folder.
- `LuaGen.kt` — generates readable Lua, `.omwscripts` and the l10n settings page. A call the script kind can't make is
  routed as an event to the first world or player script, which is created if missing. Saved variables get
  `onSave`/`onLoad`.
- `LuaParser.kt` + `LuaCheck.kt` — a LuaJIT parser and a checker for:
  - syntax
  - requires and functions that aren't allowed in the script kind
  - unknown members, with suggestions
  - argument counts
  - handler names
  - unhandled events
  - unset names

  Problems map back to blocks through the line map.
- `ModTemplates.kt` — 13 templates (HUD, settings, events world↔player, console commands, saved state…).
- `LuaModStore.kt` — mods live in `<alpha3_cs>/lua/<id>/`. "Save & enable" adds `data=` + `content=<id>.omwscripts`.
- `ui/` — `ChainMenu.kt` (radial step-by-step picker plus search), `Editors.kt` (block, value, trigger and settings
  dialogs), `LuaModCreator.kt` (mod list, template gallery, editor with scripts | blocks | Lua/Problems/Help, undo).

Tests: `./gradlew :composeApp:testAndroidHostTest --tests '*LuaCreatorTest*'`. They cover:
- the parser reading all of multiplayer and the engine scripts
- the checker on the multiplayer mod
- every template compiling with `luajit -bl`
- routing

Next for the creator:
- try it on the tablet; tune the layout on the phone
- record id pickers from the CS Document
- live `reloadlua` after saving
- show Lua errors from the log
- drag to reorder

## Vulkan: where to pick up

- Fixed 2026-11-08 (3dfdc44): on phones held landscape, `VK_SUBOPTIMAL_KHR` (no pre-rotation) rebuilt the swap chain
  every frame. That also made the cursor magnifier's PixelCopy fail and flicker. It now rebuilds only when the surface's
  transform or extent changes (`support/src/vulkan/context.cpp`).
- Next ("keep going with interaction"): continue the Vulkan renderer's interaction work. See the plan in
  `~/.claude/plans/expressive-riding-neumann.md` and the memory note "Vulkan 1.0 renderer plan" (to-do and tablet
  restore list in it). Open items there: the view out from inside through seamless doors (grey, dark sun direction);
  pre-rotation (`preTransform` = currentTransform) is optional now.

### 2026-11-09: point light shadows fixed (f51b08a), CPU recording work (4544076)

- **Committed f51b08a:** with point light shadows on, many pipelines failed (VK_ERROR_UNKNOWN on Adreno), so objects and terrain lit by a shadowed light vanished about 1 s after loading.
  - Cause: a program's defines were applied per stage. OSG applies the union of all the program's shaders' defines to every stage, so `A3_PS_ON` differed between vertex and fragment and the stage interfaces mismatched.
  - Also in that commit: glslang preprocessing before varying planning, a varying-limit warning, and failed shaders dumped to `/storage/emulated/0/Alpha3/dump_shaders`.
- **Committed 4544076** (all in `support/src/vulkan/`, builds and runs, 0 pipeline failures, scene correct):
  - `programs.cpp/hpp`:
    - `blockLights()` moves `LightBuffer`, `PointLightCount` and `a3PointShadowSlots` into their own UBO `a3LightUniforms` (set 0, binding 3).
    - Samplers now start at binding 4.
    - `Variant::mLightUniforms`/`mLightStages` hold the light block's layout and stages.
  - `translator.cpp`:
    - Three state blocks (vertex, fragment, lights). Blocks with volatile uniforms (OpenMW's per-frame light-list state sets) are streamed once per frame per key and shared through `mSharedBlocks`.
    - The key is variant + stage + the chain state sets the volatile uniforms come from (+ the template, unless the block holds only volatile uniforms). The old per-template `mCopies` is gone.
    - `refresh()` rewrites only uniforms whose modified count changed and skips volatile ones. It used to copy and rewrite every block every frame.
    - Kept descriptor sets per frame slot (`DrawTemplate::Kept`) are reused while buffers, images and `Resources::mImageGeneration` don't change.
    - A float fast path in `writeUniform`.
    - A single-pass `fingerprint()` for `step()`.
  - `context.cpp/hpp`: `allocateKeptSet`/`freeKeptSetLater` (pools with FREE_DESCRIPTOR_SET_BIT).
  - `resources.cpp/hpp`: `mImageGeneration`.
  - `vk.hpp`: `vkFreeDescriptorSets`.
- **Not measured yet:** the last change (keying shared blocks on state set pointers instead of a per-draw `getUniform` lookup) is built and installed on the tablet. Its measurement was stopped. Next: run `measure.sh vulkan`, check the screenshot, then profile.
- **Numbers so far** (SM-T720, Balmora autosave at the door, idle camera off; point light shadows, seamless doors and seamless cells off):
  - Vulkan: 40.2 fps, about 23 ms CPU recording per frame, GPU about 19.3 ms (SceneCam 13.3, Reflection 5.1), 559 draws.
  - GLES: 43.3 fps.
  - The changes above cut `templateFor` from 25% to 16% of the render thread, but fps has not moved yet.
- **Remaining hotspots** (inclusive, render thread):
  - `bindUniforms` 24%: before the last change, 5% of this was `StateSet::getUniform` string lookups.
  - `templateFor` 16%
  - `accumulate` 12% (`step` 7.5%)
  - `vkCmdBindDescriptorSets` 7%
  - `derive` 6%
  - `Resources::texture` 6%
  - `vkCmdBindVertexBuffers` 5%
  - malloc/new 4.5%
- **Tablet state to restore later:** `point light shadows` (was 4), seamless doors and seamless cells were turned off in the tablet's settings.cfg for these tests. The Lua position mod was removed from the tablet.
- **Test scripts** are in the session scratchpad (they won't survive). They did the following:
  - `vkrun.sh`: set `renderer =` in the device settings.cfg, launch with `--load-savegame saves/Duron/Autosave.omwsave`, take timestats, a screenshot and logcat.
  - `measure.sh`: settle 50 s, then `--script-run novan.txt` (DisableVanityMode) and print the Vulkan counters.
  - `prof.sh`: simpleperf `--call-graph dwarf` on the render thread, using the unstripped `libopenmw_upstream.so` from `.cxx` with `binary_cache_builder.py`.

### 2026-11-09 (later): GPU and CPU work, UNCOMMITTED (all in `support/src/`)

**Test view:** use `saves/Duron/Quicksave.omwsave` from now on. It shows the canal: water, bridges, town, about 1270 draws and 375k triangles.

**Two tablets are attached now. Always pass `-s R52M40E147K` (the SM-T720).**
- R52NA12J8FW is an SM-T867U Galaxy Tab S6 (Snapdragon 855, Adreno 640, 6 GB, Vulkan 1.1.128). It is not tested yet.

**Results on the Quicksave view (SM-T720, system driver, 1280x800):**
- GLES: 31.2–31.8 fps, CPU-bound. Vulkan before: 28.9 fps. **Vulkan now: 33.0 fps.**
- Vulkan GPU now: SceneCam 22.7 ms (was 27), Reflection 6.56 ms (was 6.75), opaque copy 1.0 ms.
- GL timer queries (the inspector) for the same view: Reflection 2.95 ms, SceneCam 12.4 + 6.2 ms.

**Changes:**
- `vulkan/programs.cpp`:
  - `centroid` is stripped. Every pass is single-sampled, and the Adreno 615 Vulkan driver charged ~3.2 ms of SceneCam for it.
  - Clip distances are written only by the clip variants (`variant(..., clip)`). Writing them on every draw cost 1.2 ms of scene time.
- `vulkan/context.cpp`:
  - Two-part submit: render-target work goes before acquire.
  - FIFO with 4 images. Mailbox only with `vsync mode = 0` and the env var `A3_VK_MAILBOX`.
  - Most of the old "23 ms recording" was time blocked in `vkAcquireNextImageKHR`.
- `vulkan/translator.cpp` and `vulkan/resources.cpp`: CPU caches:
  - kind per typeid; static_cast in `derive`
  - accumulated state and shared blocks kept across frames
  - textures and samplers checked once per frame
  - cofactor normal matrix; memcpy for uniform arrays
  - recording now takes 11–15 ms
- `vulkan/translator.cpp`:
  - nested GPU timestamps
  - more counters in the 300-frame log line
- `inspector.cpp`: create `/storage/emulated/0/Alpha3/cache/inspect.request` to start the GL inspector. It writes `cache/inspector.json`.

**Measuring switches, debug only (drop or keep before committing):** `/storage/emulated/0/Alpha3/vkexp.txt` holds a bit mask, read once.
- 1: skip descriptor rebinds
- 2: draw everything twice
- 4: no point lights
- 16: flat objects/terrain fragment
- 32: same, running the real main
- 64: diffuse only
- 128: keep `centroid`
- 256: flat water too

**GPU breakdown of SceneCam (before the centroid fix, 26 ms):**
- flat objects/terrain fragment: 14.7 ms
- with the diffuse texture: 17.4 ms
- with water flat too: 9.8 ms (water is about 5 ms)

**Ruled out:**
- uniform block size: objects' fragment block is 336 bytes, and pruning unread uniforms changed nothing
- varying count (objects 11 locations, terrain 13)
- light block size, light loop, spirv-opt, mipmaps, samplers, ASTC, SurfaceFlinger, GPU clock, render target formats (RGBA8 + D24S8, same as GL)

**Open:**
- Reflection is still 2.2× GL's time. It is vertex or per-draw bound (drawing everything twice adds 5.4 ms).
- Ideas: mediump/RelaxedPrecision; per-draw descriptor cost (4 dynamic UBOs); the vertex attribute formats.
- Descriptor binds cost the GPU nothing measurable: binding every set a second time, with a draw in between, changed no pass time. So push constants for the matrices are not worth doing.
- The S6 (R52NA12J8FW) was unplugged when its test was due, so it is still untested.

### 2026-11-10 (overnight, UNCOMMITTED for review): shadows, frame generation, hitches, local map
The user asked for no commits. Everything below is in the working tree. Test saves: `saves/Duron/Autosave.omwsave` (sunny forest path) and `Quicksave.omwsave`.

**Shadows on Vulkan (they match GLES now):**
- `vulkan/translator.cpp`: the draw block's normal matrix was transposed. It is now `normal[c*4+r] = inverse[r][c]`, because OSG builds its Matrix3 from columns of the inverse. This was why the sun's diffuse light was missing.
- `vulkan/programs.cpp` `fixShortCircuits()`: SPIRV-Cross writes `a && b` as `bool t; if (a) t = b; else t = a;`. The Adreno 615 Vulkan driver gets `t` wrong when `a` is a uniform-block bool, and leaves cast solid shadows because of it. The else branch is rewritten to `false` (and the then branch of `||` to `true`).
- `PipelineState::mDepthClamp` follows GL_DEPTH_CLAMP.
- Depth-only targets fall back to a format that filters linearly.
- Color, SecondaryColor and Normal inputs are always normalized.

**Frame generation on Vulkan (the "glitchy when looking around quickly" report):**
- **Main bug:** the warp moved nothing behind the first-person model.
  - The translator clears the scene depth for the first-person bin (`DepthClearCallback`). GL draws that bin against a proxy depth instead, so in GL the scene depth stays world-only.
  - On Vulkan the scene depth therefore held only the bow, and every world pixel failed the "opaque nearer than scene" test, so it got zero motion. Generated frames repeated the last frame (shown with the tint: shift 0 every time).
  - **Fix:** `mFirstPersonCleared` → uniform `uFirstPerson`. When it is set, the world depth comes from the opaque copy, and a scene depth below 1 marks the first-person model (no motion).
  - The opaque copy is now forced on frames that generate.
- **Placement:** generated frames are placed where they are shown. `FrameGenLock::shownAt(i, period)` = i × refresh ÷ measured interval (capped at the even split). At ~21 fps rendered the 1:1 pattern runs as real = 1 refresh, generated = 2. Before, the motion went 0.5 in 16.7 ms and then 0.5 in 33 ms; now its speed is even.
- **Screen edges:** what comes into view past the edge is mirrored instead of clamped (no streaks). This is in both the Vulkan warp and GLES `framegen.cpp`.
- **Program compiles off the draw thread:** `Programs::prepare(Job&)` (merge stages, uniform initializers, cache key, cache read) now runs on the worker too. Before, it cost the draw thread 90–180 ms per new program mid-turn.
  - Worker threads run at nice 10.
- **Periodic hitch:** a 70–95 ms frame every 300 frames came from the `mAccumulated` sweep (~40k entries). `sweepSlice()` now does 1/300 of the buckets each frame.
- **Measured** with `turnrec.sh` (5 s screenrecord while swiping the look joystick):
  - largest gap mid-turn: 0.23 s → 0.10 s cold, 0.07–0.1 warm
  - generated frames sit between their real frames in proportion to time
  - screenrecord drops frames shown for only one refresh, so judge by SurfaceFlinger timestats: 42 fps shown = 21 + 21
- **Answers to the user's frame-gen questions:**
  - At ~21 fps rendered, 1:1 is the only pattern that reaches 60 shown frames. A 2-rendered/1-generated pattern needs at least 40 fps rendered.
  - "the lighter pattern did not hold" means the periodic half-second try of fewer generated frames failed, so it went back.

**Features checked under Vulkan:**
- **Texture conversion (ASTC 6x6):** on. The GL pbuffer answers the capability check, and Vulkan reports BC no / ETC2 yes / ASTC yes.
- **Impostors and distant meshes:** listed and drawn as ordinary NIFs.
- **Texture streaming:** `Resources::upload` now also calls `texturePreloadTextureLoading` and `textureStreamingTextureLoading`, as GL's upload hook does. Before, textures the scene camera never draws were not made full size, and the preload list was not kept.
  - By design, streaming does nothing for what the main thread loads (save load, coc). It shows while walking into new cells.
- **Occlusion culling:** works. It culls 70–90 of ~700 tested objects and keeps itself on (45.4 ms with vs 46.0 ms without).
  - The tablet's settings.cfg had it off, so it was turned back on. Backup: `settings.cfg.before-occl2`.
- **Local map (minimap) was black on Vulkan (fixed):** its camera draws once per cell, and its programs were still compiling then, so its draws were left out for good.
  - **Fix:** an unnamed render-to-texture camera that was not drawn the frame before waits for its programs and pipelines (`mCamerasDrawn`), as the composite maps do.
- The "drawn as the dummy" log line now includes the texture's own size.

**Performance at Autosave (SM-T720, 1280x800, shadows on, frame gen on):**
- Vulkan: 41.9 fps shown (21 rendered). GLES: 30.1 shown (15 rendered).
- GPU per frame:

  | Pass | Vulkan | GLES (inspector) |
  |---|---|---|
  | SceneCam | 28.2 ms | 38.7 ms |
  | Shadows | 7.5–9 ms | 5.3 ms |
  | Reflection | 6.3 ms | 3.6 ms |
  | **Total** | **44 ms** | **53 ms** |

- Vulkan's remaining gap is in the draw-heavy small passes (shadow cascades, reflection).
- GLES frame generation holds the draw thread ~17.6 ms per generated swap ("generated swaps 17.6" in its timing log). That is a likely cause of GLES rendering only ~15 fps here, and is worth a look.

**Tablet state:**
- `renderer = vulkan`, shadows on, occlusion culling on.
- Still to restore: point light shadows 4, seamless doors and cells.
- `dump_shaders` was removed.
- **Tried and reverted:** pipelines without a fragment stage for shadow casters that cannot discard (`shadowcasting.frag` with alpha function ALWAYS and `alphaTestShadows` false). They were used, but the shadow pass time did not change (8.1–8.4 ms), so the cascades are not limited by fragment work.

### 2026-11-10 (day): cell crossing, bow string ghost, HUD — committed 2026-11-11
Commits: ee7a434 (ASTC block size per texture), 9d83e2b (cell borders), 9db8567 (Vulkan).

**Already done this day (also uncommitted):**
- Reverse-z, clustered lighting, post-processing with the normals MRT, and the source-change rebuild.
- The purple screen at startup is fixed: the GUI waits for its programs.
- F3 stats overlay through osgText.
- Perf check at the Balmora autosave with frame gen off: Vulkan 26 fps vs GLES 20.7 fps.

**Cell-crossing stutter:** the user confirmed it happens on PC too, so it is not a Vulkan bug.
- New patch `patches/common/0030-Cell-borders-chunks-built-in-the-background-levelled.patch` plus `support/src/cellborders.cpp`. Each part has its own setting in `[Cells]` of `cpp/settings/alpha3.cfg`:
  - Object paging chunks are built on the work queue. While a chunk builds, the old chunk stands in, or nothing does if the chunk is more than 3072 units from the player.
  - Levelled creatures' models are preloaded (`getModelsToPreload`).
  - Physics object removal is spread over frames (`cell unload budget`).
  - The fog-of-war PNG save is deferred.
- **A/B on the tablet:** worst crossing frame is 66–83 ms with these on, 100–166 ms with them off.
- **What remains** is mostly `Scene::insertCell`. "Load cells over frames" exists but only with seamless cells.
- The patch README's contents list stops at 17, so it was not updated for 0030.

**Performance HUD:** it did not count Vulkan's generated frames.
- `Alpha3::noteShownFrame()` (in `support.hpp` and `framepacing.cpp`) is now called after each generated present in `translator.cpp` `drawGenerated`.
- Built, but not yet checked on screen.

**Frame generation ghosts, first and third person (Vulkan):** fixed, the user confirmed both (2026-11-11). Committed in 9db8567.
- **Root cause of the first-person ghost:** not the mask, and not depth from another frame. The warp looked the motion up twice (at the pixel, then where the pixel comes from). When the second lookup landed on the bow or string, the motion became 0 and the pixel was left unwarped. That left a bow- and string-shaped strip of stale world beside the real bow, which reads as a dark second string. A diagnostic tint (fill blue, static world yellow, model green) showed it at once.
- **What is in the code now** (`support/src/vulkan/translator.cpp`, `sWarpFragment`):
  1. `modelAt()` says which pixels go with the camera. First person: the scene depth after the first-person clear (handles reversed depth too). Third person: inside a cylinder around the player.
  2. A model pixel stays put. A world pixel takes the world's motion; if its source is behind the model, it keeps the motion found at the pixel itself and goes to the fill.
  3. The fill takes the world at the model's edge: the edge along the motion first (what is past it is drawn beside these pixels), the other way only if none is found. 8-texel steps, then 3 halvings to about a texel.
  4. `drawGeometry`: in the first-person bin with frame gen on, draws that write no depth write it (the bow string), so they are in the mask.
  5. `captureForFrameGen` uses the depth images the scene was drawn with (`mSceneDepth`, `mSceneOpaqueDepth`).
- **Third person ("very jerky player"):** the player was warped as part of the world, so it jumped each generated frame.
  - `FrameGenView` (`upstream.hpp`) gained `player`, `playerFeet`, `playerHeight`, `playerRadius`. `androidmain.cpp` `submitFrameGenView` fills them when not in first person (base node position, physics half extents). Patch 0003 has the same lines; applying 0003 and 0019 reproduces the tree's file.
  - `drawGenerated` passes the cylinder in view space: from 6% of the height above the feet (the ground stays world) to 115%, radius 2.5 × the half extent.
  - GLES `framegen.cpp` has no such handling yet.
- **Tried, didn't work or wasn't the cause:**
  - Swapping to the depth of the "other pair": never fired, removed.
  - Widening `nearModel` from ±1 to ±2 texels: no change (kept at ±2).
  - Depth from another frame: the log showed it always matched (960/960).
  - Sharpening `none` instead of rcas: removed only faint GUI pass-through ghosts.
  - A fill that took the nearest world pixel in 8-texel steps: it removed the bow copies but left comb-like repeated slices behind the bow and hand. Replaced by the edge fill.
  - Mirroring the world past the nearer edge: a large mirrored wedge with a hard edge beside the bow. The user called it worse than before. Replaced by the edge fill.
- **Capturing:** `screenrecord --size 1280x800 --bit-rate 24000000` keeps more frames than full size. TAB (`input keyevent 61`) toggles third person. The scratchpad scripts (`turn.sh`, `run3.sh`, `sheet3.py`) are lost after the session.

**Tablet state to restore:**
- `/storage/emulated/0/Alpha3/config/settings.cfg.before-test` → `settings.cfg`. The test copy has shadows off, point light shadows 0 and sharpening none.
- Delete `/storage/emulated/0/Alpha3/sunny.txt`.
- The installed build matches the source (no diagnostic code).

### 2026-11-11: seamless cells and doors on Vulkan — UNCOMMITTED, the user is testing
Test save: `saves/Duron/Autosave.omwsave` (outside the South Wall Cornerclub door, Balmora). The tablet's `settings.cfg` has `seamless cells = true` and `seamless doors = true` under `[Cells]` (backup from before: `settings.cfg.before-seamless2`).

**What the user reported:**
- The light changes at once at the doorway. Both sides' light is right; it should go over gradually.
- A small stutter going in, a large one going out. From an interior, the outside cells should not unload.
- From inside, the view out looks like a reduced render compared with the real outside.
- A black strip on the ground outside the door, seen from inside. The user says it is part of the step ("the only part not culled I guess"). Not looked into yet.

**What I measured:**
- Crossing in or out right away costs 20–45 ms ("the cell changed in") and loads nothing: the other side's cells are kept and promoted.
- The large exit stutter is when the door has swung shut behind the player (it shuts by itself once the player is 1000 units away). `SeamlessDoors::close()` then unloaded the nine exterior cells, so going out loaded them all again.
- With frame generation on, the generated frame at the crossing was garbage (a mirrored smear): the camera is in another cell's coordinates from one frame to the next.
- The view out differs from the real outside in the sun's direction (it used this side's, the interior's sideways one), has no sun shadows, a sky that goes to the overhead colour too low, and its own fog distances.

**Changed (built, waiting for the user's test):**
- **Light blend.** `Alpha3::startLightBlend()` is called in `SeamlessDoors::cross()`. `Alpha3::blendSunlight()` is asked in `lightmanager.cpp` where the sun uniforms are set each frame, and `Alpha3::blendFog()` in `RenderingManager::update`. Both mix from what was shown to what the engine sets, over `[Cells] seamless light blend` seconds (default 1, 0 is at once). Code in `support/src/seamless.cpp`.
- **Outside cells held.** `SeamlessDoors::close()`: when the player is in an interior and the other side is the exterior, the secondary cells are not unloaded. They go under `mHeld`, a group nothing draws (`Scene::holdSecondaryCells`). `Scene::loadSecondaryCells` puts a held cell under the new portal's group when a door opens onto it again. `open()` first unloads what is held but not behind the door being opened (`Scene::unloadSecondaryCellsBut`).
- **Frame generation at the cut.** `generateFrames` in `vulkan/translator.cpp` makes no frame when the camera moved more than 512 units between the two views.
- **View out.** `DoorPortalLight::mSunPosition`: the other side's own sunlight position. Outside it comes from `Alpha3::setOutsideSunDirection`, which `weather.cpp` now sets also while inside. `doorportal.cpp` `OtherSunCallback` sets `sun.position` for the portal's content per camera, turned as the other side is placed. The sky gradient reaches the overhead colour at 0.6 up instead of 0.35.

**Not a seamless bug:** the hard-edged block of shadow by the NPC inside the Cornerclub. It is there with seamless off and on GLES, and goes with `object shadows = false`: the room's own walls cast it (`object shadows` with `enable indoor shadows`).

**Still to do:**
- (Done) The engine edits are in patch 0027 (the live-cells patch): `mwworld/seamlessdoors.cpp/.hpp`, `scene.cpp/.hpp`, `weather.cpp`, `mwrender/renderingmanager.cpp`, `components/sceneutil/lightmanager.cpp`. 0028 and 0030 only had their hunk line numbers moved. Checked: the 30 patches applied in order with `git apply` on a clean checkout give the build tree's files.
  - How it was done: a worktree of the build tree's checkout (`git worktree add --detach`), `git am` 0001–0027, the new diff applied, `git commit --amend`, `git am` 0028–0030, `git format-patch --zero-commit -N --no-signature --start-number 27`.
- The black strip of the step.
- The view out still has no sun shadows and no point lights from the other side; its fog starts at 45% of 7000 units.
- The 20–45 ms of the crossing itself is not profiled.
- Third option not tried: the same blend for the light of the view through the door before crossing.

### 2026-11-11 (later): performance at a 50,000 view distance (Vulkan) — done by Fable 5.2, in its own commit ("Vulkan (Fable 5.2): ...") so it can be reverted as one
The user raised `viewing distance` to 50000 and asked for more speed without changing `settings.cfg` or visibly lowering quality, each change behind a setting. Test view: `saves/Duron/Quicksave.omwsave` (a hill over Balmora), camera untouched after the load, numbers read from the "Vulkan: frame" and "Vulkan: GPU ms" log lines after about two minutes.

**Where the time goes (before):** 10.7 fps, GPU 94 ms a frame; the CPU's 51 ms of recording overlaps it and is not the limit.
- Main view 52.5 ms for 780,000 triangles (501,000 objects, 279,000 terrain).
- Water reflection (512x512) 32.8 ms for 713,000 triangles (444,000 objects, 268,000 terrain).
- Sun shadows 6.6 ms for 224,000 triangles.
- The frame is bound by triangle count, not by pixels: the small reflection costs nearly as much as its triangle share.
- Object triangles of the main view by the chunk's distance: under 8,000 units 80,000; to 16,000 75,000; to 33,000 110,000; 33,000 to 46,000 173,000; beyond 38,000.

**Kept (all in `support/src/vulkan/`, each with a setting in `alpha3.cfg`):**
1. `[Water] reflection where water is seen` (default true), with `reflection objects from water cover = 0.02`.
   - The scene's water is drawn once per cell of a 4x4 grid (scissor), each in an occlusion query (`drawWaterInQueries`). The answers are read at the start of a later frame (`waterQueriesBegin`); precise counts need `occlusionQueryPrecise`, now enabled in `device.cpp` when the device has it.
   - In the reflection's stage (`reflectionShows`): nothing with bounds is drawn when no water is seen (the sky still is); below 2% of the screen covered, only terrain and sky; otherwise what can show in the seen part of the screen (with a 0.15 margin).
   - Result: reflection 32.7 → 12.8 ms, 10.6 → 13.4 fps (water covered 0.8% of the screen). The remaining 12.8 ms is the reflection's terrain.
   - The screen-area test alone left out only 13 of 654 draws: distant chunks and the distant river both lie along the horizon. The cover rule is what gave the gain.
2. `[Camera] draw nearest first` (default true): the opaque draws of the scene's bin 0 are drawn in bands of distance (two per doubling), state order kept inside a band. Main view 53.5 → 51.8 ms. Only bin 0 with state sorting: applied to every bin it broke the sky when looking up (its layers are drawn in order).
3. `[Video] packed vertex data` (default true): float normals go up as 4 signed bytes (made unit vectors), float colours as 4 unsigned bytes (`Resources::packedArray`). Arrays that change, and colours outside 0 to 1, go up as before. Graphics memory 151 → 140 MB, main view about 1 ms less; the picture differs by no more than two runs of the same build do.

**Tried, no gain, removed:**
- Coarser far levels of the simplified distant meshes (three times the error and a third of the triangles per level instead of twice and half): 1.31M against 1.33M triangles a frame, the same within noise. The far chunks' triangles are not limited by the level's error. Not looked into further: `simplified mesh min triangles = 200` leaves small meshes alone at every distance, and locked borders stop many meshes from simplifying at all ("simplified only to 1180 of 1190").

**Now:** 13.7 fps, GPU about 73 ms (main view 51–52, reflection 12.8, shadows 6.5).

**Ideas not done:**
- The reflection's terrain (268,000 triangles) with a lower level of detail than the main view's. It would need chunks of its own, so more memory.
- Far object chunks: find why 173,000 triangles remain 4 cells and more away (which meshes, at which level).
- Memory (the user's other request): 1.08 GB total, native heap about 870 MB, graphics 140 MB. Texture release freed only 29 MB. A guess, not measured: the merged distant chunks keep their vertex arrays in RAM after they are on the GPU. Measure what the heap holds before changing anything.

### 2026-11-11 (evening): the fly-through benchmark — the reference for GLES vs Vulkan
**What it is.** Launcher → Settings → Graphics & Performance → "Benchmark: Vivec fly-through" → Run. The run cannot be steered:
- a new game (`--skip-menu --start "Seyda Neen"`) with the vanilla content only (Morrowind, Tribunal, Bloodmoon and their BSAs; no mods, no groundcover), in its own profile `Alpha3/benchmarks/profile/`;
- the reset settings (`settings.fallback.cfg`) with `viewing distance = 63545`, post-processing off, no frame generation, the screen's native resolution, and the user's `[Textures]` conversion settings (without them textures are white on a GPU with no BC formats);
- first person, nothing in the hands, HUD hidden, collision off;
- holds 15 s at the start, then flies 90 s from (33055.8, -70769.0, 6185.4), yaw 179.94°, pitch -0.22°, to (32815.6, -102628.4, 6310.2), straight over Vivec;
- the renderer is the launcher's choice (`glRenderer`).
- Results: `Alpha3/benchmarks/flythrough-vivec-<date>-<build>.txt/.json`. The `data` lines hold fps per tenth of the route and overall. The launcher then shows the average and settings to try.
- Code: `support/src/benchmark.cpp` (flyFrame/finishFly), patch 0031 (`omw_benchmark_fly` in androidmain.cpp, called from engine.cpp), `androidApp/.../utils/FlyBenchmark.kt`, `RestartActivity.kt`, `composeApp/.../benchmark/FlyTuning.kt` and `BenchmarkResultsDialog.kt`.
- From adb (rooted tablet): the scratchpad `flybench.sh vulkan|gles <label>` sets the renderer and starts EngineActivity with `--es benchmark_route vivec`.

**Weather and time are fixed** (patch 0031, from the hold on): 12:00, the game clock stopped (timescale 0, given back after), clear weather in every region applied at once and put back if anything changes it. Before this a run could start raining (rain is in the transparent bin) and runs did not compare. Scores taken before 2026-11-11 16:58 are not a reference.

**Reference scores (SM-T720, system driver, 2560x1600, weather fixed, build 48e1e8c + uncommitted work):**

| tenth   | Vulkan | GLES |
|---------|-------:|-----:|
| 0-10%   | 13.4 | 12.9 |
| 10-20%  | 11.6 | 11.7 |
| 20-30%  | 11.9 | 12.5 |
| 30-40%  | 12.2 | 12.6 |
| 40-50%  | 11.1 | 12.0 |
| 50-60%  |  9.9 | 12.2 |
| 60-70%  |  7.9 |  8.8 |
| 70-80%  |  9.2 | 11.9 |
| 80-90%  |  8.7 | 11.7 |
| 90-100% |  8.4 | 10.4 |
| **overall** | **10.4** | **11.7** |

Repeated runs agree within 0.1 fps. The GPU stays at its top clock (430 MHz) and 99% busy for the whole flight, so there is no throttling (read as root from `/sys/class/kgsl/kgsl-3d0`). An app cannot read those nodes on this ROM: SELinux denies `sysfs_kgsl` to untrusted apps, which is why the HUD and the benchmark show no GPU load or clock here.
- Vulkan's SceneCam GPU time grows from 29 ms to 100 ms along the route while its triangles fall (573k → 505k): a per-pixel cost (the end of the route is mostly water and sky), not geometry. CPU recording is 12–31 ms.
- GL's timer queries (the GPU ms column on GLES) are not reliable on this driver: values of seconds. The benchmark now drops GPU values outside 0–10 s per frame. The result JSON now records `OSG_USE_VULKAN` in `environment`; the `gl` strings are recorded in both modes and do not tell the renderer.
- Ruled out: half precision. The GLES path declares `precision highp` everywhere too (`glesdialect.cpp`, `shaderconverter.cpp`).

**Where Vulkan loses to GLES on this route: the water, and in it the anisotropic filtering of the wave normal maps.**
- Water drawn, everything else the same: Vulkan 10.4 → 23.0 fps without the water, 21.1 with a flat-colour water shader (GLES 17.7 with a flat one). Vulkan is faster than GLES at everything but the water ("Water Geometry", bin 10, TransparentDepthBinCallback).
- Fixed (lossless): `inverse(osg_ModelViewMatrix)` was computed for every pixel. The GL driver lifts it out of the shader, the Adreno Vulkan driver does not. programs.cpp now swaps it for `osg_ModelViewMatrixInverse`, a mat4 added at offset 272 of a3DrawUniforms (`sDrawBlockSize` 336), filled by translator.cpp only for programs that read it (`Variant::mInverseModelView`, saved in the program cache, salt a3vk4). Vulkan 10.4 → 11.0.
- Bisected with early returns in water.frag: cut right after the wave normal is computed, Vulkan 10.8 / GLES 16.0. So on Vulkan the six chained normal-map taps (+ ripple map) are the whole cost; the reflection, refraction, fog, fresnel and scattering are close to free.
- The cause: `anisotropy = 4` on those taps. With `anisotropy = 1` in the benchmark profile: **Vulkan 12.4, GLES 12.1** (Vulkan ahead). Anisotropy costs Vulkan 1.4 fps and GLES 0.4. GLES does apply it (screenshots differ between 4 and 1), so it is the Adreno 615 Vulkan driver's anisotropic sampling that is slower, with `texture mipmap = nearest`. Not changed: lowering it would lower quality.
- No effect (each 10.4–11.0): the rain branch, point-light specular, the 3x3 depth taps, the six normal samples alone set constant, screen-space reads as constants, the FragData1 write, mediump, a `#version 320 es` compile, glslang's optimiser off, the render-target textures as the dummy, the water occlusion queries off.
- Ideas not tried: the water normal map's sampler with anisotropy only on the low-frequency taps (a quality call for the user), or a mipmapped trilinear sampler for it (may suit the driver better).

**Scores after the fix (clean build, weather fixed):** system driver Vulkan **10.9**, GLES **11.7** (Vulkan per tenth 13.5 11.9 12.7 12.6 11.5 10.4 8.1 10.0 9.1 8.8). **Turnip (useFreedreno=true): Vulkan 13.7**, ahead of GLES by 2 fps on the same tablet.

### 2026-11-11 (night): Vulkan 1.2 → 1.1 → 1.0 at startup, ray-tracing groundwork
- `device.cpp createInstance`: asks for 1.2, then 1.1, then 1.0 (a 1.0 loader refuses anything above 1.0 with VK_ERROR_INCOMPATIBLE_DRIVER; `vkEnumerateInstanceVersion` is null on 1.0). The device version is the lower of the instance's and the GPU's, clamped to 1.0/1.1/1.2 (`Device::mApiVersion`).
- On 1.2 the 1.1/1.2 features the GPU has are enabled through `VkPhysicalDeviceFeatures2` (timeline semaphores, host query reset, scalar block layout, float16, 16-bit storage, buffer device address, descriptor indexing with runtime arrays and partially bound non-uniform sampled images, ...) and recorded on `Device` (`mTimelineSemaphores`, `mDescriptorIndexing`, `mBufferDeviceAddress`, ...). Nothing in the renderer uses them yet. If vkCreateDevice refuses the chain, a plain 1.0 device is made.
- VMA is now built with `VMA_VULKAN_VERSION 1002000` in vma.cpp, vma.hpp, device.cpp **and** context.cpp. They must agree: a mismatch changes `VmaVulkanFunctions` and crashed in vmaCreateImage.
- Ray tracing: VK_KHR_acceleration_structure + VK_KHR_ray_query + VK_KHR_deferred_host_operations are enabled (`Device::mRayQuery`) when the device is 1.2 with buffer device address and descriptor indexing; the acceleration-structure functions are loaded (null otherwise). **No effect uses them yet.** Neither the Adreno 615's system driver (1.1) nor Turnip on it (1.3, a6xx) has ray queries, so nothing here can be tried on the test devices; RT needs a GPU such as Adreno 740+/Mali-G715+/Xclipse. The next step is building BLAS/TLAS for the static cell geometry and a ray-query sun shadow or water reflection in the fragment shaders, behind `mRayQuery`.
- Seen on the tablet: system driver "instance 1.2 (the loader has 1.3) … API 1.1.128, using 1.1"; Turnip "API 1.3.366, using 1.2; timeline semaphores yes, descriptor indexing yes, buffer device address yes, float16 yes, ray queries no".

### 2026-11-11 (late): second tablet SM-T867U (Adreno 640), GLES crash, renderer in results
- SM-T867U, serial R52NA12J8FW: Android 12 (Samsung), not rooted (EngineActivity is exported, so `am start` works without su; prefs edited with pbset.py over adb). Morrowind in Download/Morrowind, ASTC cache copied to Alpha3/astc-auto-test.
- Its Vulkan loader says 1.1, so startup now asks a 1.1+ loader for 1.2 regardless (the spec says such a loader takes any apiVersion); system driver 1.1.128 → 1.1 device, Turnip 1.3 → 1.2 device.
- GLES crashed at start in the Adreno 640 driver (V@0502, 07/15/22): glGenerateMipmap on the terrain composite maps' empty GL_RGB render targets (FrameBufferAttachment::createRequiredTexturesAndApplyGenerateMipMap). `texture mipmap = none` is now the default in cpp/settings/alpha3.cfg (mipmap generation is WIP); existing settings.cfg files with nearest still crash there.
- Fly-through (mipmaps off): Vulkan system 1.1 **43.4–43.7**, GLES **34.5**, Turnip 1.2 35.9 (with mipmaps on: Vulkan 37.8, Turnip 36.0). The SM-T720 references above were taken with mipmaps on and need re-running.
- The benchmark adds the vanilla BSAs to its own openmw.cfg when the player's does not list them (only files that exist, an expansion's only with its .esm in content); the player's openmw.cfg is only read.
- Results now carry `renderer: Vulkan 1.1 (Adreno (TM) 640)` / `OpenGL ES 3.2` (txt, json, and under the fps in the popup).

### 2026-11-11 (late night): point light shadows on Vulkan, up to 16 lights, darker shadows

Test spot: the user's saves `saves/player/lfkf.omwsave` (Eight Plates, Balmora) and `saves/player/candle.omwsave`
(Eight Plates bar, a candle beside a goblet) on the T867. Load one with
`am start -n com.alpha3.launcher/org.openmw.EngineActivity --es omw_args '--skip-menu --load-savegame /storage/emulated/0/Alpha3/saves/player/candle.omwsave'`
(the full path: a relative one is resolved against `/` and fails). `[Shadows] point light shadow debug = true` paints
shadowed light red; compare with GLES.

- **Vulkan showed no point light shadows at all** (anywhere, not only indoors). glslang's reflection gives the packed
  element size as the array stride of `float[]`/`vec2[]` members of the default uniform block (`a3PointShadowFade` at
  stride 4; std140 puts them 16 apart), so every element after the first was written into the first one's padding and
  read as 0: fade 0, the lookup skipped. `vulkan/programs.cpp` rounds such strides up to 16 (helps any such array).
- **Vulkan program cache** (`cache/vulkan`): its key held the sources from before `translateShaderSource` adds the
  point shadows and experimental parts, so changing a point shadow setting (debug, taps, ...) kept the old programs; it
  now has the same stamps as the GLES program cache. The salt also has `programs.cpp`'s build time (the unpacked
  library keeps the zip's fixed time, its size can stay the same).
- **Up to 16 shadowed lights** (`sMaxLights` 16); an object still takes at most 4 (`sMaxObjectLights`: the varyings
  and `a3PointShadowSlots`). With point shadows on, each object's light list is always sorted closest first (second
  hunk of patch 0028), so those 4 are its nearest (they were in scene order: a long bar took far lanterns' shadows).
- **Near plane 4** (was 16): a goblet beside a candle was inside 16 and cast nothing. A candle's own wax can now
  shadow itself; `point light shadow from own object = false` would stop that (and lanterns' frames' shadows).
- **Soft edge**: a light's shadow fades in between the min-light threshold and twice it (`a3PointShadowEdge`), no hard
  line where its reach ends.
- **`point light shadow darkness` (0.5)**: a shadow took away only its light, faint against a bright room; where a
  shadowed light is blocked, that part of the rest of the light (ambient, other lights) goes too. Both paths (per
  vertex: `lighting` before the shadowed lights are added; per pixel: after `doLighting`).
  `A3_PS_DARKNESS` and `a3PointShadowOcclusion` are declared before `main()` (the `main` anchor): the merged shader
  has the engine's `main()` ahead of the libraries where the rest of the point shadow code goes. Seen on the candle
  save: the goblet's shadow across the bar is clear at 0.5, hardly there at 0. With near 4 the candle's body is
  darkened by its own wax's shadow; `from own object = false` is the choice to make (the user has not decided).
- T867, Vulkan, 16 lights at 512 px, 16 faces a frame: faces 5.3 ms GPU, scene 9.1 ms, 60 fps (frame limit).
- Fly-through check on the T867 (shadows off, mipmaps off): Turnip 40.1–40.6 with and without these changes; Samsung's driver 42.9 (85 C, warm after back-to-back runs) against 43.4–43.7 before. No loss.
- Why shadows pop as the camera turns: the lights are picked from what is on screen (closest in view), fade in over
  0.3 s, and a new light's faces are drawn first over a few frames. Picking by distance around the player instead would
  keep the set stable (and draw lights behind the camera).
- T867 state: point light shadows off again (the test lines removed from `settings.cfg`, the backup deleted). To test
  again add under [Shadows]: `point light shadows = 16`, `point light shadow resolution = 512`,
  `point light shadow faces per frame = 16` (near 4 and darkness 0.5 are the defaults now).

## Meshes for replacing Morrowind's (for looking up later)

Where to get textured meshes (e.g. a high-detail candle):
- **Poly Haven / ambientCG**: CC0, mostly materials, few models.
- **Sketchfab**: the largest pool. Filter "Downloadable" and check each licence: CC0 and CC-BY (credit the author) suit
  a mod; avoid NC (non-commercial) and ND (no derivatives: the meshes have to be edited).
- **Smithsonian Open Access 3D**: CC0 museum scans of real objects (period candles, vessels).
- **Fab** (Epic's store, which took in Megascans and Sketchfab's store): many free high-quality assets, licences vary
  by asset; check what is allowed outside Unreal.
- **BlenderKit, TurboSquid, CGTrader**: many royalty-free licences allow use in your own game but not redistributing
  the raw mesh, which a mod does: read them.
- **Nexus Mods (Morrowind)**: existing high-poly replacers are already NIFs with the right nodes: the quickest drop-in.

For a candle (or any light) replacement:
- keep the `AttachLight` node (where the light, and now its shadow cube, sits) and the flame particles;
- Blender with the io_scene_mw plugin (Greatness7) imports and exports Morrowind NIFs;
- Morrowind is about 70 units per metre: scans need rescaling;
- decimate and downsize: Poly Haven and scanned models are often tens of thousands of triangles with 4K textures,
  too much for a room of candles on the tablets;
- the official files stay untouched: replacements go in a new mod.

## Ray tracing: what is next (planned 2026-11-11, waiting on the user)

Done (fc53e3c): `VK_KHR_acceleration_structure` + `VK_KHR_ray_query` + deferred host operations are enabled when the
driver has them, with buffer device address and descriptor indexing on a 1.2 device (`Device::mRayQuery`); the
acceleration-structure functions are loaded. Nothing uses them.

Blocker: hardware. Neither tablet has ray queries (Adreno 615 and 640, system driver and Turnip). Needed: about
Snapdragon 8 Gen 2+ (Adreno 740+, also with recent Turnip), Dimensity 9200+ (Mali-G715+) or Samsung Xclipse. Samsung's
Remote Test Lab lends Galaxy S23/S24-class phones for free (remote: for checking it works, not for tuning).

Steps, all in the support library; 1-5 can be written and compiled now (checked only for not breaking the current
path), 6 needs a device with ray queries:
1. Buffers: vertex and index buffers get device addresses and acceleration-structure build input usage
   (`vulkan/resources.cpp`), only with `mRayQuery`.
2. BLAS per static mesh, built when a cell loads, cached like the GPU buffers. Statics first; actors would need a
   rebuild or refit every frame.
3. TLAS per frame from the visible cells' instances and transforms (cheap at Morrowind's object counts).
4. An acceleration-structure descriptor in the draws' set layout (`vulkan/programs.cpp`, `vulkan/translator.cpp`).
5. Shaders: ray queries need SPIR-V 1.4 on a Vulkan 1.2 target (the translator targets 1.0 / SPIR-V 1.0 now:
   `toSpirv`), only for the ray-traced variants; `GL_EXT_ray_query` added behind a define like the point shadows'.
6. First effect, recommended: point light shadows by ray query. It keeps the light picking, slots, edge fade and
   darkness, and replaces only the lookup (a ray from the pixel to the light): no cube maps, no 5 ms of faces, no
   near plane (the candle problem), no 4-lights-per-object limit, no pop-in as the camera turns. Then sun shadows by
   ray query or ray-traced AO.
7. Devices without ray queries keep the shadow maps.

Multiview for the point shadow faces was considered and set aside (2026-11-11): the receiving costs more than the
faces, multiview draws all six faces at once (more GPU work than 2 faces a frame), and it needs a texture array the
GLES path does not read. Culling once per light (a sphere) instead of per face would help both renderers.

## Texture upscaler (2026-11-12)

`[Textures] texture upscale = true` makes textures (up to `texture upscale max size`, 1024: every vanilla texture)
twice as large while they are converted: DXT is decoded, upscaled, encoded to ASTC (or ETC2) and cached in
`astc_cache.bin`, in one pass (`support/src/textureconversion.cpp`). It turns texture conversion on by itself, also on a
GPU that samples DXT (`hooks.cpp prepareDxtForGpu`). Only the largest mip level is new; the levels below are the
texture's own. Normal maps are left alone. Texture streaming's small stand-ins are not upscaled (`NoTextureUpscale`).
The fly-through benchmark always has it off.

- `texture upscale method = easu`: FSR 1 EASU on the CPU (the GPU render-scale's algorithm), then RCAS
  (`texture upscale sharpening`, 0.25). Scored against the HD texture packs it is only a little better than bilinear:
  a filter sharpens edges but cannot add the detail the packs invent.
- `texture upscale method = ai` (default): `support/src/aiupscale.cpp`, a small convolutional model (Real-ESRGAN's
  compact shape, 32 channels x 8 convolutions, ~79k weights compiled in from `aiupscale_weights.hpp`), run on the CPU
  in 64 px tiles across all cores, borders wrapped (textures repeat). Matches PyTorch to 1/255. About 200 ms per 256 px
  texture on the Note 10+ (Snapdragon 855). **The committed weights file is empty** (`AI_UPSCALE_AVAILABLE 0`), so `ai`
  falls back to `easu`: no model has been trained yet on data that may be shipped. Everything we add is for the public
  release; see the memory rule. Notes on the local experiments are outside the repo, in `~/alpha3-upscaler-local/`.
- Training: `support/upscaler-training/` (scripts and README).
- Next: train on shippable data (CC0 textures from Poly Haven or ambientCG, shrunk and DXT compressed to look like
  Morrowind's, the originals as targets), add a perceptual loss so it adds fine grain, then export into
  `aiupscale_weights.hpp`. Later: run it with Vulkan compute (10x or more faster than the CPU).
- Phone for testing: Galaxy Note 10+ (SM-N975W, serial RF8N124YRQX, Adreno 640), set to Vulkan with Turnip. Its active
  profile is total-overhaul (a large mod list); the Default profile is vanilla only.

Also in this change: `FlyBenchmark.prepare` writes the benchmark's fixed settings every time EngineActivity starts on a
route, so a run started over adb (or any other way) cannot use whatever was left in `benchmarks/profile`.

## 2026-11-12: white textures on Vulkan fixed; GLES and Vulkan crash reports from testing

**Fixed (committed): textures white on a fresh install under Vulkan** when texture conversion is off. Two causes:
- With conversion off, DXT is decoded on the CPU (`bcdecode.cpp decodeS3tc`) into 16-bit RGB565 / RGB5_A1 images.
  `vulkan/resources.cpp uncompressedLayout` had no mapping for them, so those textures were dropped (white). Log line:
  `Vulkan: texture pixel format 0x1907 type 0x8363 is not supported`. Now 565 goes as `VK_FORMAT_R5G6B5_UNORM_PACK16`
  (every Vulkan GPU samples it) and 5551 is expanded to RGBA8.
- `hooks.cpp prepareDxtForGpu` asked the hidden GLES context (`osg::GLExtensions`) whether DXT can be sampled. Under
  Vulkan that is the wrong driver (Adreno GLES samples DXT, its Vulkan driver does not), so DXT could be passed to Vulkan
  as it is. `vulkan/device.cpp` now records the Vulkan device's BC/ETC2/ASTC support (`vulkanTextureFormats()` in
  `support.hpp`), and the hook uses it under Vulkan; when the GPU cannot sample DXT and conversion does not happen,
  Vulkan always decodes (no need for `OPENMW_DECOMPRESS_TEXTURES`). The GLES path is unchanged.
- Checked on the T867 (system driver, conversion off): textures white before, correct after.

**Open: crashes the user hit by toggling settings in game.**
- Texture Filtering (Options → Video → Detail Level) and shadows crashed on **GLES on a Mali device** (user report).
  Not reproduced on Adreno: on the T867 neither crashes in game on Vulkan or GLES. No Mali log yet.
- Likely for Texture Filtering: both menu choices (Bilinear, Trilinear) set `texture mipmap` to nearest/linear, and on
  GLES that crashes at startup in the terrain composite maps (`CompositeMapRenderer::compile` →
  `FrameBufferObject::apply` → `glGenerateMipmap` on the empty GL_RGB render targets; reproduced on the T867 GLES with
  `texture mipmap = linear`, see the 2026-11-11 note). The in-game change also re-applies the filter to existing
  composite maps (`ChunkManager::updateTextureFiltering`). Proposed fix, not made: on GLES, keep composite-map RTTs
  without mipmaps (a support call after `applyFilterSettings` in `createCompositeMapRTT` and the update functor); the
  default look (mipmaps off) does not change, Vulkan untouched.
- Shadows on Mali GLES: cause unknown; turning shadows on in game makes every shader recompile with the shadow defines.
  Needs a crash log. The user has an S7 edge; the Exynos model (SM-G935F/FD, Mali-T880, Android 8.0) can run the app
  (minSdk 26), the US Snapdragon models cannot help.
- **Vulkan: VK_ERROR_DEVICE_LOST once** on a fresh install (T867, system driver, new game in Seyda Neen): about 4.5 s
  after Clustered Lighting was turned off in game (16:47:28 programs remade, 16:47:32.8 device lost), then Per-Pixel
  Lighting toggled. Every submit failed after that (frozen screen). Not reproduced in four tries (warm and cleared
  Vulkan cache, clustered off then per-pixel 4 times, menu open and closed). The user recalls an older bug from toggling
  per-pixel lighting 3–4 times. Suspect a race: turning clustered off resets the light manager's cull callback, which
  drops the cluster SSBOs and DispatchCompute nodes while frames in flight may still use them, or a stale program
  bound to bindings that are gone. Next: review how `vulkan/translator.cpp`/`resources.cpp` free buffers and compute
  pipelines when OSG releases them (deferred until the frame slots are done?). If it happens again, grab `adb logcat`
  at once (it rolls over in minutes).

**Device notes:** the T867 has a second Android user (10) with its own copy of Alpha3; `adb install` updated only that
one after the owner's copy was uninstalled; `pm install-existing --user 0 com.alpha3.launcher` fixed it. The T867 is
now a fresh install (the user's test), Vulkan, with the Duron saves in `Alpha3/saves/Duron/`. The launcher's renderer
choice is `glRenderer` in `Alpha3/game_files_prefs.preferences_pb` (shared storage).

## 2026-11-12: profiling a big mod list (Note 10+), Lua fixes, GPU split, main thread next

Device: the user's Note 10+ (SM-N975W, Adreno 640, Android 12, not rooted; adb `RF8N124YRQX`), profile
`total-overhaul` (678 content files, 1231 data folders, 390 Lua scripts incl. Fresh Loot), save
`Alpha3/config/total-overhaul/saves/kskd/narsis.omwsave` (Narsis), Vulkan.

**Tools (all off by default; keep them in the code):**
- Profiling without root: `<profileable android:shell="true">` in `androidApp/src/main/AndroidManifest.xml`, then
  `adb shell simpleperf record --app com.alpha3.launcher -g -f 1000 --duration 30 -o /data/local/tmp/x.data`
  (`-p pid` is refused; `--app` waits for the app). Report with the NDK's simpleperf and `--symfs` pointing at the
  unstripped `.cxx/.../openmw_upstream-build/libopenmw_upstream.so`. Threads are all named SDLThread: use `--tids`.
- Start straight into a save from adb: `adb shell am start -n com.alpha3.launcher/org.openmw.EngineActivity --es
  omw_args "--load-savegame '<path>'"` (the current profile is used).
- **GPU split** (`support/src/vulkan/translator.cpp`, `gpuSplitNext`): `adb shell setprop debug.alpha3.gpusplit 1`
  (0 off; `ALPHA3_GPU_SPLIT=1` off Android). The scene's pass (SceneCam) leaves out one kind of draw at a time
  (terrain, solid objects, sky, water, transparent, particles, first person), 60 frames each, each set against the
  60 frames with everything just before it, and logs "Vulkan: GPU split: ..." each round. Stand still while it runs.
  Timestamps inside a tiler's pass say little, hence leaving draws out.
- The "GPU ms a frame" line now has **window**: from the frame's first window pass to its end (the scene's pass is
  inside it). "window+rest" is then what comes before: mostly the GPU idle, waiting for the frame's commands.

**Lua (patches, not committed yet):**
- `0032-Lua-pcall-require-of-a-missing-module-answered-witho.patch`: mods probe with `pcall(require, 'openmw.world')`;
  a missing module threw a C++ exception that LuaJIT unwinds with the system unwinder on arm64 (~2.7 s CPU from start
  to a loaded save). The sandbox's `pcall` now asks the require (loaded table, else the VFS) first and returns the
  same `false, 'module not found: <name>'`. Startup `dl_iterate_phdr` 2.95% → 0.37%.
- `0033-Lua-engine-handlers-called-without-converting-the-fu.patch`: handlers were `sol::main_function`, timers
  `main_protected_function`, and `LuaUtil::call` took `const sol::protected_function&`, so each call built a temporary
  (2 luaL_ref/unref + a lookup of sol's default handler by name; ~7% of the Lua thread in play). Handlers are now
  `main_protected_function` and `call(ScriptId, ...)` takes any `basic_protected_function`. No default handler is ever
  set, so behaviour is the same.
- Both checked: same errors in the log as the old build on the same save (Signpost Fast Travel `time.lua:90` and
  LightHotkey `ui.lua:73` errors are the mods', 0.51-era scripts on 0.52 dev). Wall-clock startup and fps unchanged
  (Lua is not on the critical path); it is CPU saved.
- LuaJIT: rubic0n already has maxtrace 8000 / maxmcode 40 MB (no trace flushes). ~20% of the Lua thread is trace
  recording/compiling in play (390 scripts); left alone since Lua is not the limit.

**Findings (Narsis, standing still, ~26 fps):**
- **The main thread is the limit**: ~95% busy (~38 ms a frame); the GPU idles ~10 ms a frame; the Vulkan translator
  (~11–12 ms a frame) and navmesh/physics run on their own threads.
- Main thread: cull 38% (traversal, occlusion culling ~12% which pays for itself, RigGeometry cull, light lists are
  cheap), mechanics 17% (Actors::update, CharacterController), Lua synchronized update 15% (applyDelayedActions 9%),
  `World::updateFocusObject` raycast ~5% (`castRenderingRay` → IntersectionVisitor over the scene, every frame),
  update traversal 8%, physics step 6%.
- GPU split: solid objects 8–12 ms of a 16–23 ms scene pass; water ~2, transparent ~2, sky ~1, the rest ~0.
  ~328k triangles a frame: not geometry-bound. Render scale 0.5 cut the scene pass 17–24 → 6–11 ms but fps only
  26 → 28–33: the GPU's cost is pixels (lighting, normal maps, texture reads), and fps is held by the CPU.
- Occlusion culling A/B (on/off/on): 25.8 / 23.8 / 26.2 fps. Keep it (users with newer devices report big gains).
- Ideas not done: GPU (helps GPU-bound devices like the 2560x1600 tablet): cheaper shading of solid objects;
  vertex-cache reorder at load (meshoptimizer, MIT) and a position-only stream for Adreno's binning pass if geometry
  ever matters. Translator: `bindUniforms`, `step`, `templateFor`, hash lookups of textures/buffers dominate.

**Main-thread work** (user's choice, 2026-11-12). Note: the earlier numbers were without groundcover; from here on
the total-overhaul profile has its `groundcover=` lines (added by hand to the phone's openmw.cfg; backup
`/data/local/tmp/openmw.cfg.bak`). With grass, Narsis ran ~30 fps at first, later runs 25–27 (phone warm/charging:
compare fps only under the same conditions; the camera also drifts after loading, so later windows differ).

Done (committed):
- `8c3be82` patch 0034, rendering rays: the ignore list compared each transform's Ptr (findUserData, a dynamic_cast per
  user object) even when empty. Now the ignored objects' base nodes are compared (the Ptr user data is only on base
  nodes, objects.cpp and the player's node). All of `castRenderingRay` in play was Lua's (`nearby.castRenderingRay` /
  `asyncCastRenderingRay` via delayed actions), not the focus raycast. 7.7% → 3.3% of the main thread.
- `76b93cd` occlusion culling (support, `occlusionculling.cpp`): `OccluderIndices` keeps the triangle index list of
  occluders drawn as they are (≤ 1000 triangles; bigger ones are simplified already) instead of walking
  TriangleIndexFunctor each frame; `toViewSpace` transforms without the divide by w. Occluder drawing 3.8–3.9 → 2.6 ms
  a frame for the same 131 occluders; culled share unchanged (19% vs 18%). 12% → ~3% of the main thread.
- `1f6231c` texture streaming hook (`texturestreaming.cpp`): drawn sizes kept per state graph (max pixels) and handed to
  `TextureStreaming::drawn` once when the next frame starts (one lock), last graph cached. 5.4% → 3.5%. Textures still
  become full size (checked on screen).
- Main-thread CPU in the 30 s Narsis profiles: 53.2 → 47.4 → 43.8 → 36.5 G cycles over these builds (rough: the
  view drifts).

Profiling notes: symbols need the unstripped library at
`androidApp/.cxx/RelWithDebInfo/<hash>/arm64-v8a/openmw-upstream/openmw_upstream-prefix/src/openmw_upstream-build/
libopenmw_upstream.so` linked into `symfs/data/app/<install path>/lib/arm64/` (the install path changes with every
install; a wrong link silently falls back to the device's symbols, anonymous functions then show as addresses). The
main thread is the tid whose report has `OMW::Engine::frame`.

Left on the main thread (Narsis, with grass): cull ~44% (actors' Skeleton/RigGeometry ~16% incl. CPU skinning 5.5%,
already an affine vectorised loop; terrain QuadTreeWorld ~11%; Group::computeBound ~3%: a moving actor dirties its
cell group's bound, which then re-sums all its children each frame), mechanics ~16% (Actors::update,
CharacterController), Lua synchronized update (~5% engine handlers run on the main thread, delayed actions), physics
step ~6%. Proposed order: Lua main-thread handlers, mechanics; GPU skinning as its own project (shaders on GLES and
Vulkan, bone uploads; biggest cull win but riskiest for GLES).

**Mod downloader cfg generator: groundcover was dropped.** `CfgGenerator.kt` parsed the site's "groundcover files"
but `formatOpenMWConfig` never wrote them, so lists like total-overhaul had no `groundcover=` lines (no grass from
those plugins). Fixed (uncommitted): a `## Groundcover` section after the plugins, without `groundcover.omwaddon`
(the desktop tool's; Alpha3's groundcover tool writes and enables `alpha3_groundcover.omwaddon` itself).

## 2026-11-13: Vulkan crash turning shadows on in game with freedreno (Turnip) — NOT fixed yet

**Bug.** On the Note 10+ (RF8N124YRQX), Vulkan with the bundled freedreno driver: load a save with shadows off, then
Options > Video > Shadows > turn on Actor (or Object) shadows → `VK_ERROR_DEVICE_LOST` at once (the GPU hangs or
faults). The system (Qualcomm) driver does not crash. Loading a save with shadows already on in `settings.cfg` does
NOT crash on freedreno either: only turning them on in game does. Toggling in the main menu (no world) does not crash.

**Done (uncommitted unless said):**
- `cba7394` (committed): mipmaps on Vulkan. OSG's unset max LOD (-1) was cast to unsigned (0 on ARM), so every
  sampler had maxLod 0. Confirmed fixed by the user.
- `context.cpp`: `stopIfLost()` — on DEVICE_LOST (submit, present, acquire) logs "the GPU driver lost the device (...)"
  and aborts, instead of the later null-pointer crash in `Context::acquire` (swapchain could not be remade,
  NATIVE_WINDOW_IN_USE). `acquire()` also remakes a missing swapchain.
- `translator.cpp`:
  - the first-person `DepthClearCallback` clear now only runs in passes with a colour target (scene/window), not
    inside the shadow maps' passes (it cleared them part way and set mSceneDepth to a shadow map). Kept: correct
    anyway, but it was NOT the crash (my "fixed" test was the load-with-shadows path, which never crashed).
  - kept descriptor sets (`DrawTemplate::Kept`) now remember their `VkDescriptorSetLayout` and are not reused for
    another layout. Safety only; did not fix the crash.
  - dev switch `debug.alpha3.vkskip` (bits, read once at start; off by default, keep it):
    1 no draws into depth-only targets (shadow maps), 2 shadow samplers read the dummy, 4 no depth-only passes at all,
    8 depth-only passes begun/ended with nothing in them, 16 depth-only passes LOAD instead of CLEAR, 32 no draws but
    the GUI's, 64 no draws in the scene pass, 128 none in the other RTT passes (reflection, previews, maps),
    256 none into the window but the GUI's, 512 none in the water reflection pass.
- `programs.cpp`: dev switch `debug.alpha3.vkraster` (1 no depth clamp, 2 no depth bias). Neither was the cause; the
  user may want it dropped (asked, not answered).
- Turnip env vars already exist in the launcher (`composeApp/.../utils/DriverDebugEnvs.kt`, dev settings). Tried by
  the user, all still crash: sysmem, nolrz, noubwc, syncdraw. Depth clamp off / depth bias off: still crash.

**Bisect on the in-game toggle path** (scripts copied to `handoff/tools/shadow-toggle/`: `loadsave.sh` + `toggle.sh <vkskip>`; fix the scratchpad path
inside them first: loads the newest save
with shadows off, opens Options > Video > Shadows, taps Actor, reports CRASHED/SURVIVED):
| vkskip | what is skipped | result |
|---|---|---|
| 0 | nothing (with the two fixes above) | crash |
| 7 | shadow passes + shadow sampling | crash |
| 39 | every draw but the GUI's (+7) | **survived** |
| 71 | shadow passes, sampling, scene draws | crash |
| 199 | 71 + all other RTT passes' draws | **survived** |
| 512 | only the water reflection's draws | crash |
| 583 | 71 + water reflection | **survived** |
| 513 | water reflection + shadow-map draws | crash |
| 576 | water reflection + scene draws (shadow passes ON) | **survived** |

Reading: 71 crashed and 583 (71 + reflection skipped) survived, so the **water reflection's draws** fault after the
toggle. But 512 (only the reflection skipped) still crashed, so there is at least one more faulting draw in the
shadow passes or the scene pass (both on in 512, both off in 583). 513 crashed and 576 survived: the second one is in
the **scene pass**. So the world draws in the scene and in the water reflection both fault after the in-game toggle,
while the shadow-map draws are fine (on in 576). The shadow maps' sampling is not it either (dummy in 7, still
crashed). Look at what an ordinary world draw (objects/terrain shaders) binds after OpenMW rewrites the shader
sources in place: program variants, draw templates, uniform blocks, the 60-frame source check.

Before 583 the candidates were the RTT passes other than the scene and the shadow maps: the water reflection
(ReflectionCamera 512x512), CharacterPreview 512x1024, the local/global map RTTs ("RTT 512x512", "RTT 3402x2880",
"RTT 18x18"), possibly several. Toggling shadows makes OpenMW rewrite shader sources in place (ShaderManager global
defines); Programs::checkSources notices only every 60 frames. Ideas not yet checked: a program made again with
other bindings while a stage's cached pipeline/template still points at the old one; the reflection's clip variant
with the new shadow defines; the shadows' 1x1 fallback depth map ("drawn as the depth dummy") in passes that disable
shadows (SceneUtil::ShadowManager::disableShadowsForStateSet, used by reflection/previews).

**Next:** reproduce on the vanilla (default) profile, which loads much faster; then the bindings above. Six 1024x1024 D32 targets are made on the toggle (three on load) — find out why two sets.

**Phone state:** release build with all of the above installed; `debug.alpha3.vkskip` set back to 0. The total-overhaul `settings.cfg` has shadows off (each test
force-stops the game, so the toggle is never saved). Launcher has freedreno selected.

- Shadow crash, later result: with the **vanilla** profile the in-game shadow toggle does NOT crash on freedreno; only the total-overhaul profile does.

**2026-11-16 session (default profile, Note 10+, Turnip "API 1.3.366, driver 109457507"):**
- Now reproduces on the default profile too (shadow maps 512² X8_D24 there, 1024² D32 on total-overhaul). Fast loop:
  `handoff/tools/shadow-toggle/shadowtest.sh <vkskip>` starts EngineActivity with `omw_args` `--skip-menu
  --load-savegame` (no menu, no intro videos; game in the world ~7 s), then Options > Video > Shadows > Actor.
  Menu taps match the current menu (it has a Multiplayer entry now; the old toggle.sh taps hit Exit).
- **Single runs are not reliable:** `debug.alpha3.vkdedicated=1` survived once, then crashed twice. Repeat each
  bisect point 3x before trusting it (the table above was single runs).
- New dev switches (off by default, keep): `debug.alpha3.vkdrawlog=<frames>` logs every stage and draw (program,
  pipelines, images with format/layout, uniform values incl. ints, storage bindings, vertex/index buffers) of the frame
  before the first depth-only pass and the next <frames> frames; `debug.alpha3.vkdedicated` 1 depth-only targets / 2
  all targets in dedicated VMA memory.
- What the draw log showed: the world draws of the frames after the toggle are the same as before it (same programs,
  pipelines, images, uniform values, buffers); the world programs are not remade yet (checkSources every 60 frames);
  the ShadowCamera passes record no draws in those frames; OpenMW recreates the sky and reflection RTT textures one
  frame later (new osg::Texture objects; mTargets is keyed by raw pointer, no liveness check: a recycled address
  inherits an old target image; not shown to matter). Hang reported at the first-part submit 1-2 frames later.
- Ruled out this session: vkskip 4 and 8 (no / empty shadow passes) still crash; recreating the water RTTs alone
  (Refraction toggled 4x) does not crash; dedicated memory for targets does not fix it.
- **Cause found: a Turnip regression between Mesa 26.3 and 27.0.** Repeated 3x each: vkskip 576 and 39 survive, 7
  crashes (the old table holds). Same toggle with downloaded drivers (StevenMXZ, put in `<Alpha3>/gpu_drivers/<id>/`,
  `selectedGpuDriver` set in `game_files_prefs.preferences_pb`): **Turnip 27.0.0-R2 One UI (v39, 7 Nov, API 1.3.367)
  crashes 3/3; Turnip 26.3.0-R6 One UI (v37, API 1.3.363) survives 3/3 and the shadows render** (ShadowCamera ~0.35
  ms, world programs remade, confirmed on screen by the user). Our bundled Turnip is Mesa main `da28b3e40` (30 Oct
  2026), built by `cpp/Zink/CMakeLists.txt` from `GIT_TAG main`.
- **Correction (later the same day): it is not a plain regression, the GPU really faults.** Mesa bisect (our build
  options, 3 runs a step, `<cache>/vulkan/pipelines.bin` deleted before every run because a warm cache hid crashes):
  first bad commit **`b7ad24ada3` "tu/kgsl: Distinguish timestamp and sync wait errors"** (MR 44838, 8 Oct 2026); its
  parent `b889ab52c6` survives 3/3. Before it, a failed `IOCTL_KGSL_DEVICE_WAITTIMESTAMP_CTXTID` that was not a timeout
  hit an `assert` (compiled out) and came back as VK_TIMEOUT; since it, EDEADLK/EPROTO/ENOENT set the device lost. With
  a logcat print added there, the crash shows `timestamp wait: context N timestamp 1752 errno 71 (Protocol error)`
  every time: EPROTO = kgsl says the context **faulted** since the last check (most likely a GPU page fault; the
  phone's `ft_pagefault_policy` is 0, so the GPU goes on and old Turnip just never noticed). So some draw/copy right
  after shadows are turned on touches memory it shouldn't, and the shadows still look right on 26.3 only because the
  fault is ignored. Mali/vendor drivers may ignore it too. StevenMXZ 26.3 "survived" for the same reason.
- **Tablet (SM-T720, root dmesg), same session: it is a GPU hang in our rendering, on every driver.** kgsl prints
  `MISC: GPU hang detected` / `gpu fault ctx N ... status 00E51005` ~0.35 s (2 frames) after the toggle, with bundled
  Turnip **and with Qualcomm's own system driver** (status 00E51004/5). Older Turnip and the vendor driver on the phone
  just recover from it. Findings: TU_DEBUG nolrz / sysmem / noubwc / flushall don't help; vkskip 64 (no scene draws)
  and 512 (no reflection draws) each still hang, 576 (both) survives; 4 (no shadow passes) still hangs; new
  `debug.alpha3.vkskipshader=objects` survives (terrain, water, sky: hang), so it's objects.vert/frag draws (programs
  33/36 and 63/66 alpha-tested) in the scene and reflection after the toggle, with no program change in those frames.
  Clustered lighting is off on the tablet (the only data-driven loop is ruled out). New `debug.alpha3.vkskipdraws=
  <first>,<count>` bisect pointed at draws ~128-143, but draw numbering shifts between runs, so it isn't reliable.
  Tools (copied to `handoff/tools/shadow-toggle/`): `tabtest.sh` (tablet toggle test: Duron/Autosave, taps for 2560x1600, dmesg check), `drawbisect.sh`, `pbset.py`, `mesa-bisect/`.
- Old next step (superseded): find the fault address. `dmesg` is denied on the Note 10+; the rooted SM-T720 (Adreno 615, same Turnip a6xx
  path) shows kgsl page-fault lines with the address and buffer. The vkskip 7 (crash) / 39 (survive) split narrows the
  passes. Don't patch Mesa to ignore EPROTO except as a stopgap. Bisect tooling: scratchpad `mesa-bisect/` (build.sh,
  test.sh, rerun.sh); `handoff/tools/shadow-toggle/shadowtest.sh` is the toggle test.
- **FIXED (uncommitted, later the same day).** Capping the lighting loop (`i < min(PointLightCount, 8)`) in the
  tablet's shader copies stopped the hang, so the GPU read a garbage `PointLightCount`. A Turnip command-stream
  capture (`setprop debug.mesa.fd.rd.dump trigger,full` + `debug.mesa.fd.rd.dump.path`, then write a count into
  the `_trigger` file) showed the hung draw's binding 3 holding another block's data (512.0 where the count goes).
  `debug.alpha3.vknocache=6` (no once-a-frame or shared blocks) survived 5/5. Cause: when shadows are turned on, OpenMW
  draws a frame twice with no present between them; `Resources::beginFrame()` reset the slot's stream for the second
  pass while the first pass's commands in the same command buffer still read it, and the cached blocks then pointed
  at reused memory. Fix: `Resources::resetStream()` does nothing when the context's frame number hasn't changed
  since the last reset (log "a frame drawn again before the last was presented", verbose). Tablet: Turnip 4/4,
  system driver 2/2 survive. Also fixed: kept descriptor sets are matched by VkBuffer handle, and a freed and remade
  stream chunk can get the same handle; `Resources::mGeneration` (was mImageGeneration) now also goes up when a chunk
  is let go. New switches (off): `debug.alpha3.vkcheckuniforms=1`, `debug.alpha3.vknocache=<1 sets|2 static|4 shared>`.
  To do: retest on the phone with the newest Turnip; commit apart from the gamepad keyboard work.

## 2026-11-16 (evening): Vivec fly-through 39.4 -> 49.0 fps on the Note 10+ (Turnip 27)

- No regression since 12 Nov: a clean build of dfa8f24 scores 39.4 like today's. The 41.2 run of 12 Nov was made
  before the benchmark's settings were fixed (viewing distance 7168, 60 fps cap, mipmaps nearest), so not comparable.
- Over Vivec the 512x512 water reflection took 22-26 ms of a ~35 ms frame (470-490 draws, ~540k triangles: as many as
  the 2280x1080 scene). Two fixes, both settings:
  - `[Video] direct passes = reflection` (alpha3.cfg): Turnip draws those passes straight to memory, not in tiles
    (every render pass now has a vertex-to-vertex self-dependency; `Context::drawDirect()` records a vertex-stage
    barrier in the pass, which makes Turnip choose sysmem). Reflection 26 -> 13.5 ms, Vivec 27-30 -> 38-40 fps.
    Qualcomm's driver: no change either way (its reflection was already ~14 ms). `none`: Turnip chooses.
  - Simplified meshes (`simplifiedIndices`): plain triangle meshes of 1000+ indices drawn with a meshoptimizer list of
    about `[Camera] simplified mesh detail = 0.3` of their triangles (error at most 2% of the mesh's size), cached by
    `Resources::convertedIndices` variant 0x5e1f, made at most ~2 ms a frame. In the reflection
    (`[Water] reflection simplified meshes = true`): 13.5 -> 9.2 ms, Vivec 38-40 -> 46-48 fps, no visible difference
    in screenshots. In the scene (`[Camera] simplified mesh error = 1` pixel; 0 off): saves almost nothing on this
    route (400 triangles at 1 px, 70k of ~500k at 16 px, ~0.2 ms): the scene's triangles are terrain and paging's
    large merged chunks, and it is likely pixel-bound at 2280x1080. Left on (costs nothing measurable).
  - Full benchmark: 39.4 -> 49.0 overall (Vivec tenths 28-35 -> 44-48), p99 47 -> 36.5 ms.
- Tried and dropped: `TU_AUTOTUNE_ALGO` (no effect on this Turnip), a far cut-off for reflected objects (the cost is
  the near cantons). Not done yet: the tablet (bandwidth-bound) with direct passes; simplified meshes for small/far
  objects in the scene too; the xenon translator's alternate states and light lists by camera (CPU-side; the phone is
  GPU-bound in the benchmark).
- The periodic Vulkan log line now splits the reflection's triangles (terrain / other / saved).
- Quick test: scratchpad `vivecq.sh <label>` runs the route to frame 1230 and prints fps and reflection/scene GPU ms;
  benchmark settings can be changed through `Alpha3/benchmarks/profile/tuning.cfg` (`Section/name = value` lines).

## 2026-11-16: Vulkan old place shown for a frame or two after loading a save — fixed

Reported on fast phones (not reproducible on the Note 10+): after the loading screen, 1-2 frames of the place left
behind. The 3 frames after a loading-screen frame now draw whole (wait for programs, upload all textures) and the
frame's first window pass clears the image instead of DONT_CARE (`Context::clearWindowThisFrame`). User confirmed fixed.
Diagnostics kept: "Vulkan: frame N after the loading screen" (5 frames: draws, left out, scene image drawn vs shown,
camera) and "post-processing canvas shows scene image ..." on a Tex_Scene parity mismatch.

## 2026-11-13: Vulkan white distant terrain (composite maps) — fixed

Distant land showed white (the dummy texture) with big viewing distances (user's settings: 81920, `composite map level = 0`).
Cause: `Resources::purge()` freed render targets not sampled for 600 frames. A terrain composite map is drawn once, so a
chunk out of sight for ~10 s while the chunk manager kept it lost its image for good. Fix: `Resources::keepTarget()`
(set by `renderCompositeMaps`) keeps the target while its texture lives. Also: a map queued before its chunk's material
holds the texture (the chunk manager queues it first, on a loading thread) waits up to 120 frames instead of being
dropped, and a failed target is retried. The periodic Vulkan log line now ends with "composite maps: N drawn, N dropped
unused, N without a target, N waiting, N queued, N kept". Tested on the Note 10+ (vanilla, Downloads settings, Balmora):
44 drawn/kept, terrain stays textured after being out of view 25 s+, no 512x512 "drawn as the dummy" lines.

## 2026-11-13: Vulkan fps drop after saving a game — fixed

Saving takes a screenshot: OpenMW's ScreenshotManager sets a NotifyDrawCompletedCallback as the main camera's final
draw callback and never removes it. `runFinalDrawCallbacks` ran it through `Context::afterFrame`, and `present()` waits
on the frame's fence whenever there is after-frame work, so after the first save (autosaves too) every frame waited for
the GPU: no CPU/GPU overlap, 60 → 16-19 fps on the Note 10+ (GPU frame 17 → 58 ms). A load only looked affected when a
save came earlier in the session. Now the callback waits for the GPU only on a frame whose `readImages()` had reads (the
screenshot's); otherwise it runs at once, as on GL. Tested: after a save 46-55 fps (the rest is the reflection), the
save's thumbnail is right, an in-game load without a save 57 fps.

## 2026-11-13: Vulkan canal reflections changed with the camera's pitch — fixed

`reflection objects from water cover = 0.02` left all objects out of the reflection when water covered < 2% of the
screen. A canal seen level (Balmora, 1.3%) lost its bridges and walls and reflected bright sky; looked down at (3.9%) it
was right. New `[Water] reflection objects near = 6000` (game units): under the cover limit, objects nearer than that
are still reflected; only distant ones are left out. Balmora canal level view: reflection 69 → 215-355 draws, about
2 → 5-8 ms GPU, matches the looked-down picture.

## 2026-11-16 (night): Vulkan diagnostics for Mali testers (no device here) — UNCOMMITTED, builds

Mali (G76 tester) reports white textures and Vulkan slower than GLES. Added logging, nothing that changes rendering:
- Every `debug.alpha3.<name>` switch is now read through `Vk::debugSetting()` (vk.cpp): the property first, else the
  env var `ALPHA3_<NAME>` (e.g. `ALPHA3_VKSKIP`). All are in the launcher's Launch options ("Logging and debugging").
- `ALPHA3_VKDIAG=1` / `debug.alpha3.vkdiag`: driver messages (VK_EXT_debug_utils), every texture drawn as the white
  dummy with the reason (Info, up to 400), vkcheckuniforms, "Vulkan memory:" budgets and "Vulkan textures:" summary
  with the periodic frame line.
- Always on: device report at start (vendor, driver name/info/version, memory heaps/types, queue families, limits,
  features, per-format s/f/b/c/a/d support table, device + instance extensions); swap chain line with transforms
  (not pre-rotated warning), colour space, image counts; "texture not uploaded (reason)" (5 per reason); warning when
  a texture's format cannot be sampled / linearly filtered; vkCreateShaderModule / set layout / image view / sampler
  failures; on DEVICE_LOST, VK_EXT_device_fault addresses and memory budgets; the periodic line now has fence /
  swap chain image / present wait ms.
- Tester: set only ALPHA3_VKDIAG=1, load a save with white textures, ~30 s, send openmw.log.

### 2026-11-17: first Mali log (Mali-G76 MC4, driver r26p0, Vulkan 1.1) — white textures fixed

- White textures: `.ktx` textures (kram, read in place of .dds) in sRGB ASTC 8x8 (GL 0x93D7, Tamriel Rebuilt armour
  in the tester's mods) were not in `compressedFormat()`, so drawn as the dummy. Now all sRGB S3TC/ETC2/ASTC, signed
  EAC, BC4/5/6H/7 are mapped (`blockSize` covers them). Checked on the tablet with a magenta sRGB ASTC sky `.ktx`.
- Slowness in that log (63-67 ms recording, 7.6 fps): each failed texture was tried again on every draw (~370 a frame,
  texture release hooks reading files back). A failure that retrying can't fix is now remembered until the image changes.
- Mali's queue has timestampValidBits 0: the timestamp GPU times are skipped (logged once). With ALPHA3_VKDIAG,
  "Vulkan GPU:" gives GPU ms per frame from fence signalling (helper thread in Context; median/average/90%) and the
  kernel's busy %/clock where readable (not on the tablet). Diagnostics cost ~3 ms CPU a frame on the tablet
  (43.3 -> 40.5 fps). Next for Mali if still slow: the window is not pre-rotated (transform 0x2), then libGPUCounters.

### 2026-11-17: pre-rotated swap chain

- Phones are portrait displays held landscape (currentTransform ROTATE_90). Before, the swap chain was 2280x1080 with
  preTransform IDENTITY: SurfaceFlinger composed our layer on the GPU (`dumpsys SurfaceFlinger`: SurfaceView CLIENT,
  ROT_90), a full-screen 1440x3040 pass every frame. GLES drivers pre-rotate on their own (layer DEVICE, transform 0).
- Now (Context::createRotation/rotateToWindow, shaders in prerotate_spirv.hpp): swap chain in the display's way
  (1080x2280, preTransform = currentTransform), the window passes draw into a landscape image per frame slot
  (mWindowImages, same mExtent and depth as before, so nothing else changed), and one pass turns it into the swap chain
  image (nearest, pixel for pixel). Layer is DEVICE, transform 0.
- Note 10+, same save and spot: 48.3 -> 55 fps (59.4 standing still), present 10 -> 6-7 ms. Resume from background ok.
- Off: ALPHA3_VKNOPREROTATE=1 / debug.alpha3.vknoprerotate. Only mode 1 (90) tested; EngineActivity is
  `landscape`-locked so 180/270 come up only on devices whose landscape is the other way round. A failed setup logs an
  error and falls back to the old way.

### 2026-11-17: ReShade effects on the Vulkan renderer (UNCOMMITTED)

- What: ReShade .fx effects run on the window after the post-processing chain and before the GUI, with the scene's
  real depth. Compiled by ReShade's own FX compiler (support/third_party/reshadefx, crosire/reshade v6.7.3, BSD-3) to
  SPIR-V. The runtime is ours (support/src/vulkan/reshade.cpp), after vkShade's design, on Vulkan 1.0 render passes and
  inside our frame's command buffer. The back buffer is two images that take turns.
- Hook: translator.cpp drawCanvas() now calls drawPostProcessing() (the old body), then Effects::apply on
  Context::windowImage(). At frame start, `mContext.wantOwnWindow(mEffects.active())` (pre-rotation already gives the
  own window on phones).
- Files on the phone: Alpha3/reshade/Shaders (any pack; the bundled set from cpp/reshade-starter goes to
  `Shaders/Alpha3 starter`, replaced each build), Textures/, ReShadePreset.ini (ReShade's format plus
  Alpha3EffectsOn=). Licences: handoff/RESHADE_SHADER_LICENCES.md, THIRD_PARTY_NOTICES.md.
- Overlay: a new menu button (AutoAwesome icon) opens EffectsPanel.kt on the right side of the screen. It has the on
  switch, the running list (reorder, remove), the available techniques (tick), and per-file settings (sliders, combos,
  switches, #define steppers). Changes go to the game live through JNI omwEffectsReport/omwEffectsCommand. Values
  apply the next frame. Techniques and #defines recompile that file on a thread of its own.
- Tested on the Note 10+ (Seyda Neen, --start, frame 630). Vibrance + Vignette + CAS + a depth view all compiled and
  drew correctly on both drivers. Depth is the right way up and not reversed (RESHADE_DEPTH_INPUT_IS_UPSIDE_DOWN=1 and
  _IS_REVERSED from AutoDepth are the defaults we give):
  - System driver (Vulkan 1.1): 36.1 fps with effects off, 29.5 fps with the four on (GPU 27.3 -> 33.5 ms).
  - Turnip (Vulkan 1.3): 34.6 fps with the four on.
- Panel fixes after the first try:
  - Android draws its overlay in EngineActivity, not GameplayScreen, so the panel is added there too.
  - The panel's touch blocker consumed events in the Main pass, so the buttons' tap detection gave up. It now only
    takes the hit, without consuming.
  - The user has not yet confirmed the buttons work after that fix. Not supported: compute passes (that technique is
  marked unusable), stencil (ignored, logged), non-2D textures. Key/mouse/overlay uniforms are 0.
- Test shader: scratchpad A3DepthTest.fx (left half depth, right half scene). It is on the phone in
  reshade/Shaders/test, not bundled.
- The phone was left on renderer = vulkan, Turnip on. Backups: config/settings.cfg.before-effects,
  game_files_prefs.preferences_pb.before-effects.


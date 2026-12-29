**OpenMW for Android**: play Morrowind on your phone or tablet, with a launcher, mod list downloader and mod tools.

## [Download the APK (@TAG@)](@APK_URL@)

Needs Android 8.0 or newer on a 64-bit ARM device (arm64-v8a), and your own copy of Morrowind.

1. Download the APK and open it. Android may ask you to allow installs from your browser or file manager.
2. Copy Morrowind's `Data Files` folder to the device.
3. In the launcher, add the folder on the **Data** tab, tick `Morrowind.esm` on **Content**, and press **Play**.

The [guide](@PROJECT_URL@#quick-start) has the details. The other files of the [GitLab release](@PROJECT_URL@/-/releases/@TAG@) are only for debugging and for hosting a multiplayer server.

Alpha3 is the successor to the cavebros `openmw-android` and `openmw-android-docker` builds. The cavebros 2.7.4 app is signed with a different key, so Android will not install Alpha3 over it: back up your saves and settings, uninstall the old app, then install this one.

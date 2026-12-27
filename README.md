# Status Keeper

Saves WhatsApp photo and video statuses you have viewed. Full-screen ad after every 3 saves.

## Get a test APK without a powerful computer (GitHub)
1. Create a free account at github.com and a new repository.
2. Unzip this project and upload everything inside the StatusKeeper folder, including the
   hidden `.github` folder. If it is missed, use Add file > Create new file, name it
   `.github/workflows/build.yml` and paste in that file's contents.
3. Open the Actions tab, choose "Build APK", then Run workflow.
4. When it turns green, download "StatusKeeper-test-apk", unzip it and install the APK.

## Or use Android Studio
Open the StatusKeeper folder, wait for sync, connect your phone and press Run.

## Before publishing
- Change `applicationId` in app/build.gradle (it is permanent after the first upload).
- Replace the two AdMob test ids in app/src/main/res/values/strings.xml. Never tap your own live ads.
- In AdMob, set up the consent message under Privacy & messaging.
- Publish a privacy policy web page (see PRIVACY.md) and fill in the Data safety form, including ads.
- Build a signed bundle: Android Studio > Build > Generate Signed App Bundle. Keep the key safe.

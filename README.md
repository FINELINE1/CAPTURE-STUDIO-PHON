# CaptureStudio Phone (Android 10+)

Sends your screen / one game, with its sound (and optionally your microphone), to CaptureStudio on your PC.
From there CaptureStudio turns it into NDI, the External camera + mic, a real-time web link, or SRT.

## Get it onto your phone (pick ONE way)

### Way A - no Android Studio (build the APK online, free)
1. Make a free account at github.com, then **New repository** (name: CaptureStudioPhone, Private is fine).
2. On the new repo page press **uploading an existing file**, drag in EVERYTHING from this folder (`app`, `gradle`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, and the hidden `.github` folder), press **Commit changes**.
   (If the hidden `.github` folder is missing in the upload, create the file `.github/workflows/build-apk.yml` on GitHub with "Add file → Create new file" and paste in the same text.)
3. Open the **Actions** tab → "Build CaptureStudio Phone APK" → wait ~5 minutes for the green tick.
4. Click that run → **Artifacts** → download `CaptureStudioPhone-apk` (a zip) → unzip → you get `app-debug.apk`.
5. Send `app-debug.apk` to the phone (USB cable, Google Drive, WhatsApp to yourself...).
6. On the phone open the file → if asked, allow "Install unknown apps" for that app → Install. (Play Protect may warn because it is not from the Play Store: "Install anyway".)

### Way B - Android Studio (also lets you test with the cable)
1. Install Android Studio. File → Open → this folder. Wait for "Sync".
2. Phone: Settings → About phone → tap "Build number" 7 times → Developer options → USB debugging ON. Plug in, accept the prompt.
3. Press the green ▶ Run button (or Build → Build APK(s) to get the file).

## Use it
1. PC: open CaptureStudio → step 1 → **Phone** → press "Use the phone app as my source" → step 3 → pick where to send it → **GO LIVE**. The panel on the right shows the address to type into the phone.
2. Phone and PC on the same Wi-Fi. Open CaptureStudio Phone, type that address (srt://… or rtmp://…).
3. Choose the sound, keep "Silence calls…" on if you want, press START SHARING.
   - First time it asks for: microphone, notifications, "Do Not Disturb access" (Settings page opens - switch it on for the app).
   - Android asks what to share. Android 14+: choose "A single app" and pick the game.
4. Play. Press STOP in the app (or the notification) when done.

## Notes
- Some games block sound capture; then you get picture + microphone only.
- Calls are silenced with Do Not Disturb (priority mode: media and alarms still play). Your previous setting is restored on STOP.
- Streaming straight to TikTok / YouTube: put their RTMP address + key in the address box (rtmp://…/key). TikTok's rules about who can use a stream key change; check your account.
- This project has NOT been compiled by me. If Android Studio shows a red error, send me a screenshot of it.

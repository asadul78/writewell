# Writewell: native Android grammar checker

A real Android app written in Java, with no extra libraries. It checks spelling, grammar,
punctuation and style using the free LanguageTool service, so it needs internet.

Features:
- Highlights mistakes in colour as you type: spelling in red, grammar in orange, punctuation in teal, style in blue
- Suggestion cards with one-tap fixes, a Dismiss button and "Accept all"
- Writing score out of 100, plus word count, sentence count, reading time and readability
- US or UK English
- **AI mode:** paste a free Google Gemini key (aistudio.google.com/apikey) or a Claude key for Grammarly-level checking,
  plus one-tap rewrites (more formal, friendlier, shorter, clearer)
- Works with **any app**: select text in WhatsApp, Gmail, Docs and others, tap **⋮ → Check with Writewell**,
  fix it, then tap **Done — put text back**. You can also share text to Writewell.

---

## Option A: Build the APK on GitHub (free, nothing to install)

1. Make a free account at https://github.com and click **New repository**.
   Name it `writewell`, make it Public, and click **Create repository**.
2. On the new repo page, click **uploading an existing file**.
3. Unzip `WritewellAndroid.zip` on your computer. Open the `WritewellAndroid` folder,
   select **everything inside it** (including the `.github` folder), and drag it all into the
   upload box. Then click **Commit changes**.
   - Hidden folder tip: on Windows, turn on View → Show → Hidden items. On a Mac, press Cmd+Shift+. (Cmd, Shift and the full-stop key).
4. Open the **Actions** tab. A job called **Build APK** starts by itself and takes about 4–6 minutes.
   If it didn't start, click **Build APK → Run workflow**.
5. When it has a green tick, open it. Under **Artifacts**, download **Writewell-apk**,
   then unzip it to get `app-debug.apk`.
6. Send the APK to your phone (Google Drive, Telegram, USB…), open it, and allow
   "Install unknown apps" when asked.

## Option B: Android Studio

1. Install Android Studio from https://developer.android.com/studio
2. Choose **File → Open** and select the `WritewellAndroid` folder. Wait for the Gradle sync to finish.
3. Choose **Build → Build App Bundle(s) / APK(s) → Build APK(s)**, then click **locate** in the pop-up.
   The APK is at `app/build/outputs/apk/debug/app-debug.apk`.
4. Or plug in your phone with USB debugging turned on and press ▶ Run.

---

## Project layout

```
app/src/main/java/com/writewell/app/MainActivity.java   ← the whole app
app/src/main/AndroidManifest.xml                         ← permissions, "Check with Writewell" menu
app/src/main/res/mipmap-*/ic_launcher.png                ← app icon
app/build.gradle                                         ← app id, SDK versions
.github/workflows/build-apk.yml                          ← GitHub build script
```

To change the app name or colours, edit the constants at the top of `MainActivity.java`
and `android:label` in `AndroidManifest.xml`.

## Limits

The free LanguageTool service allows about 20 checks per minute and roughly 3,000 words per check.
This is a debug build. It installs on any phone, but publishing on the Play Store needs a signed
release build.

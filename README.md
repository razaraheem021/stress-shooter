# Stress Shooter

A calm, no-violence stress-relief app: a pistol, a paper target, and a satisfying shot.

- Tap anywhere to fire, hold for auto-fire
- Gunshot sound with a shell-casing tinkle, recoil, slide movement, muzzle flash, smoke, ejected casings
- Short vibration on every shot (can be turned off)
- Bullet holes on the paper target, "Clear target" button
- Total shot counter saved between sessions
- No ads, no internet, no permissions beyond vibration, no third-party libraries

## Get the APK without installing anything (GitHub, ~5 minutes)

1. Create a new **empty** repository on GitHub.
2. Upload every file and folder in this project (keep the `.github` folder; it holds the build script).
   ```bash
   git init && git add . && git commit -m "Stress Shooter"
   git branch -M main
   git remote add origin https://github.com/<you>/<repo>.git
   git push -u origin main
   ```
3. Open the repo's **Actions** tab. The "Build APK" workflow starts on its own (or press **Run workflow**).
4. When it finishes (green tick, ~3-4 min), open the run and download **StressShooter-apk** at the bottom.
5. Unzip it, copy `app-debug.apk` to your phone, and open it. Allow "Install unknown apps" for your file manager when Android asks.

## Build locally (Android Studio)

1. Open this folder in Android Studio (Koala or newer) and let Gradle sync.
2. Plug in your phone (USB debugging on) and press Run, or use
   **Build > Build App Bundle(s) / APK(s) > Build APK(s)**.

Command line, with the Android SDK installed and `ANDROID_HOME` set:
```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

## Project layout

```
app/src/main/
├── AndroidManifest.xml
├── java/com/raza/stressshooter/
│   ├── MainActivity.java   # lifecycle, fullscreen, prefs, vibration
│   ├── GunView.java        # scene drawing, input, recoil, particles
│   └── SoundManager.java   # low-latency SoundPool playback
└── res/
    ├── raw/shot.wav, casing.wav
    ├── drawable/ic_launcher_foreground.xml
    └── mipmap-anydpi-v26/ic_launcher.xml
```

Min Android 8.0 (API 26), target API 34. Landscape.

## Swapping the sound

Drop any recording you like in `app/src/main/res/raw/shot.wav` (same file name, WAV or OGG) and rebuild.
Free gunshot recordings: freesound.org (filter by CC0 licence).

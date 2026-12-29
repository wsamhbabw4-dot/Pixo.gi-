# Google Play Production Release Setup

This project is configured for one production Android package:
`com.pixoapp.android`.
The app's minimum Android version is Android 6.0 (API 23). Health Connect
requires Android 8.0 (API 26) or later; its panel is only loaded on supported
devices. Project editing and video tools remain available on Android 6 and 7.

## AI features

- Gemini: enter a personal Gemini API key in the app's AI settings.
- OpenAI: enter a personal OpenAI API key in the app's AI settings.
- Custom provider: provide an HTTPS endpoint and optional bearer key.
- Veo video generation: configure the HTTPS backend and Firebase App Check values below. The feature reports a configuration error until they are present.
- Local project editing, video trimming, overlays, export, and library features work without a network connection.

## 3D studio

The 3D studio imports GLB v2 files, previews them with Filament, and exports a turntable MP4 locally. 3D preview requires OpenGL ES 3.0; it is optional, so devices without it can still install and use the rest of the app. Text-to-3D generation uses the user's Meshy API account; the API key is saved encrypted on-device. Meshy may charge for generation according to the user's plan. Health Connect requires Android 8 (API 26) or later; the rest of the app supports Android 6 (API 23).

The app includes ARM 32-bit and 64-bit support, but Redmi models differ in hardware and MIUI power-management behavior. For background video tasks, allow Pixo notifications and background activity/autostart in the device's battery settings where available. Compatibility should be verified on each target Redmi model before release.

## Production Play signing

Create one 2048-bit RSA signing key and keep it private:

```bash
keytool -genkeypair -v -keystore pixo-release.jks -alias pixo-release -keyalg RSA -keysize 2048 -validity 10000
```

Configure these GitHub Actions secrets only in the repository's protected production environment:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Required repository variables for Veo video generation:

- `PIXO_VEO_BACKEND_URL`
- `PIXO_FIREBASE_APP_ID`
- `PIXO_FIREBASE_API_KEY`
- `PIXO_FIREBASE_PROJECT_ID`

The upload key must not be committed to Git or shared in chat. Google Play App Signing manages the app signing key; the upload key is used only to sign bundles uploaded to Play.

## Health Connect

Pixo requests read-only access to steps and heart-rate records. It does not write health records and does not send Health Connect data to AI or video providers. Google Play requires a Health Apps declaration, a publicly accessible privacy policy, and an account with Health Connect declarations before publishing.

## Build commands

```bash
gradle clean testDebugUnitTest lint assembleRelease
gradle clean bundleRelease
```

The GitHub Actions release workflow builds a signed Play AAB and an installable release APK. Both require the matching upload keystore secrets.

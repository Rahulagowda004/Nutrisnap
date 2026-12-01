# NutriSnap

NutriSnap is a local Android nutrition POC built in Java with SQLite and app-private image storage.

## Run

1. Open this folder in Android Studio.
2. Let Gradle sync and install the Android 37 SDK if prompted.
3. Revoke any API key shared in chat or committed to source control, then create a replacement. Add the replacement to the uncommitted `local.properties` file:

   ```properties
   GEMINI_API_KEY=your_api_key
   ```

4. Build and run the `app` module on Android 21 or newer.

The app works offline for accounts, profiles, dashboard, saved meals, deletion, and progress. Gemini analysis requires internet and a valid API key. The key is read at build time and should not be committed.
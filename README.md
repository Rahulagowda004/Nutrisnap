# NutriSnap

NutriSnap is a local Android nutrition POC built in Java with SQLite and app-private image storage.

## Run

1. Open this folder in Android Studio.
2. Let Gradle sync and install the Android 37 SDK if prompted.
3. Revoke any API key shared in chat or committed to source control, then create a replacement. Add the replacement to the uncommitted `local.properties` file:

   ```properties
   GEMINI_API_KEY=your_api_key
   GEMINI_MODEL=gemini-flash-latest
   ```

4. Build and run the `app` module on Android 21 or newer.

The app works offline for accounts, profiles, dashboard, saved meals, deletion, and progress. Gemini analysis requires internet and a valid API key. The API key and model name are read at build time from `local.properties`; the model defaults to `gemini-flash-latest` when `GEMINI_MODEL` is omitted. Do not commit the API key.

Daily meal reminders are configured from Profile. Breakfast (8:00 AM), Lunch (12:30 PM), and Dinner (7:00 PM) are provided by default; users can change their times and add/remove custom meal reminders. On Android 13+, allow notification permission for reminders to appear. Reminder schedules are stored locally and restored after a device restart.
package com.goutham.nutrisnap.utils;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

import com.goutham.nutrisnap.receivers.DailyMealReminderReceiver;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

public final class MealReminderScheduler {
    private static final String PREFERENCES = "nutrisnap";
    private static final String KEY_PREFIX = "meal_reminders_";

    private MealReminderScheduler() {}

    public static List<MealReminder> load(Context context, long userId) {
        String json = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .getString(key(userId), null);
        if (json == null) {
            List<MealReminder> defaults = defaultReminders();
            save(context, userId, defaults);
            return defaults;
        }

        return parse(json);
    }

    private static List<MealReminder> parse(String json) {
        List<MealReminder> reminders = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                String id = item.getString("id");
                String name = item.getString("name").trim();
                int hour = item.getInt("hour");
                int minute = item.getInt("minute");
                if (!id.isEmpty() && !name.isEmpty() && hour >= 0 && hour <= 23 &&
                        minute >= 0 && minute <= 59) {
                    reminders.add(new MealReminder(id, name, hour, minute));
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Could not load saved meal reminders", e);
        }
        return reminders;
    }

    public static void save(Context context, long userId, List<MealReminder> reminders) {
        android.content.SharedPreferences preferences =
                context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
        String oldJson = preferences.getString(key(userId), null);
        if (oldJson != null) {
            for (MealReminder oldReminder : parse(oldJson)) {
                cancel(context, userId, oldReminder);
            }
        }
        JSONArray array = new JSONArray();
        for (MealReminder reminder : reminders) {
            JSONObject item = new JSONObject();
            try {
                item.put("id", reminder.id);
                item.put("name", reminder.name);
                item.put("hour", reminder.hour);
                item.put("minute", reminder.minute);
            } catch (Exception e) {
                throw new IllegalStateException("Could not save meal reminders", e);
            }
            array.put(item);
        }
        preferences.edit().putString(key(userId), array.toString()).apply();
        schedule(context, userId, reminders);
    }

    public static void restoreAll(Context context) {
        Map<String, ?> values = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getAll();
        for (String preferenceKey : values.keySet()) {
            if (preferenceKey.startsWith(KEY_PREFIX)) {
                try {
                    long userId = Long.parseLong(preferenceKey.substring(KEY_PREFIX.length()));
                    reschedule(context, userId);
                } catch (NumberFormatException e) {
                    throw new IllegalStateException("Invalid user ID in meal reminder settings", e);
                }
            }
        }
    }

    public static void scheduleNext(Context context, long userId, String reminderId) {
        for (MealReminder reminder : load(context, userId)) {
            if (reminder.id.equals(reminderId)) {
                scheduleOne(context, userId, reminder);
                return;
            }
        }
    }

    public static void reschedule(Context context, long userId) {
        List<MealReminder> reminders = load(context, userId);
        for (MealReminder reminder : reminders) {
            cancel(context, userId, reminder);
        }
        schedule(context, userId, reminders);
    }

    public static List<MealReminder> defaultReminders() {
        List<MealReminder> defaults = new ArrayList<>();
        defaults.add(new MealReminder("breakfast", "Breakfast", 8, 0));
        defaults.add(new MealReminder("lunch", "Lunch", 12, 30));
        defaults.add(new MealReminder("dinner", "Dinner", 19, 0));
        return defaults;
    }

    private static void schedule(Context context, long userId, List<MealReminder> reminders) {
        for (MealReminder reminder : reminders) {
            scheduleOne(context, userId, reminder);
        }
    }

    private static void scheduleOne(Context context, long userId, MealReminder reminder) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Calendar next = Calendar.getInstance();
        next.set(Calendar.HOUR_OF_DAY, reminder.hour);
        next.set(Calendar.MINUTE, reminder.minute);
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (next.getTimeInMillis() <= System.currentTimeMillis()) {
            next.add(Calendar.DAY_OF_YEAR, 1);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                    next.getTimeInMillis(), pendingIntent(context, userId, reminder));
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP,
                    next.getTimeInMillis(), pendingIntent(context, userId, reminder));
        }
    }

    private static void cancel(Context context, long userId, MealReminder reminder) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            alarmManager.cancel(pendingIntent(context, userId, reminder));
        }
    }

    private static PendingIntent pendingIntent(Context context, long userId, MealReminder reminder) {
        String identity = userId + "/" + reminder.id;
        Intent intent = new Intent(context, DailyMealReminderReceiver.class)
                .setAction("com.goutham.nutrisnap.MEAL_REMINDER")
                .setData(Uri.parse("nutrisnap://meal-reminder/" + Uri.encode(identity)))
                .putExtra(DailyMealReminderReceiver.EXTRA_MEAL_NAME, reminder.name)
                .putExtra(DailyMealReminderReceiver.EXTRA_USER_ID, userId)
                .putExtra(DailyMealReminderReceiver.EXTRA_REMINDER_ID, reminder.id);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(context, identity.hashCode(), intent, flags);
    }

    private static String key(long userId) {
        return KEY_PREFIX + userId;
    }
}

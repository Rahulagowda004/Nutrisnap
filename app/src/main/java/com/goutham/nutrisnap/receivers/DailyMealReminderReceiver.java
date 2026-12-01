package com.goutham.nutrisnap.receivers;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.goutham.nutrisnap.MainActivity;
import com.goutham.nutrisnap.R;
import com.goutham.nutrisnap.utils.MealReminderScheduler;

import java.util.Locale;

public class DailyMealReminderReceiver extends BroadcastReceiver {
    private static final String TAG = "MealReminder";
    public static final String EXTRA_MEAL_NAME = "meal_name";
    public static final String EXTRA_USER_ID = "user_id";
    public static final String EXTRA_REMINDER_ID = "reminder_id";
    private static final String CHANNEL_ID = "meal_reminders";

    @Override
    public void onReceive(Context context, Intent intent) {
        String mealName = intent.getStringExtra(EXTRA_MEAL_NAME);
        if (mealName == null || mealName.trim().isEmpty()) return;
        long userId = intent.getLongExtra(EXTRA_USER_ID, -1);
        String reminderId = intent.getStringExtra(EXTRA_REMINDER_ID);
        if (userId < 0 || reminderId == null) return;
        MealReminderScheduler.scheduleNext(context, userId, reminderId);
        Log.i(TAG, "Triggered daily meal reminder: " + mealName);

        createNotificationChannel(context);
        Intent openApp = new Intent(context, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int requestCode = intent.getDataString() == null
                ? mealName.hashCode() : intent.getDataString().hashCode();
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent contentIntent = PendingIntent.getActivity(context, requestCode, openApp, flags);
        NotificationCompat.Builder notification = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_nutrition)
                .setContentTitle(mealName + " reminder")
                .setContentText("It's time for " + mealName.toLowerCase(Locale.getDefault())
                        + ". Log your meal in NutriSnap.")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(contentIntent);

        try {
            NotificationManagerCompat.from(context).notify(requestCode, notification.build());
        } catch (SecurityException e) {
            Log.w(TAG, "Notification permission is unavailable for meal reminder", e);
        }
    }

    private void createNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    "Meal reminders", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("Daily reminders for your meal schedule");
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }
}

package com.goutham.nutrisnap.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteConstraintException;

import com.goutham.nutrisnap.models.Models;
import com.goutham.nutrisnap.utils.NutritionCalculator;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class AppRepository {
    private final NutriSnapDbHelper dbHelper;

    public AppRepository(Context context) {
        dbHelper = new NutriSnapDbHelper(context.getApplicationContext());
    }

    public static String hashPassword(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] value = digest.digest(password.getBytes(StandardCharsets.UTF_8));
            StringBuilder out = new StringBuilder();
            for (byte b : value) out.append(String.format(Locale.US, "%02x", b));
            return out.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public long registerUser(String username, String email, String password) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        if (username == null || username.trim().isEmpty() || password == null || password.length() < 6)
            return -1;
        String normalizedEmail = email == null ? "" : email.trim();
        try (Cursor cursor = db.rawQuery(
                "SELECT id FROM users WHERE username=? COLLATE NOCASE " +
                        "OR (? <> '' AND email=? COLLATE NOCASE) LIMIT 1",
                new String[]{username.trim(), normalizedEmail, normalizedEmail})) {
            if (cursor.moveToFirst()) return -2;
        }
        ContentValues values = new ContentValues();
        values.put("username", username.trim());
        if (!normalizedEmail.isEmpty()) values.put("email", normalizedEmail);
        values.put("password_hash", hashPassword(password));
        values.put("created_at", nowIso());
        try {
            return db.insertOrThrow("users", null, values);
        } catch (SQLiteConstraintException e) {
            return -2;
        }
    }

    public long loginUser(String username, String password) {
        if (username == null || username.trim().isEmpty()) return -1;
        if (password == null || password.isEmpty()) return -2;
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT id, password_hash FROM users " +
                        "WHERE username=? COLLATE NOCASE OR email=? COLLATE NOCASE LIMIT 1",
                new String[]{username.trim(), username.trim()})) {
            if (!c.moveToFirst()) return -1;
            long id = c.getLong(0);
            return c.getString(1).equals(hashPassword(password)) ? id : -2;
        }
    }

    public Models.UserProfile getProfile(long userId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM user_profile WHERE user_id=?", new String[]{String.valueOf(userId)});
        Models.UserProfile p = null;
        if (c.moveToFirst()) {
            p = new Models.UserProfile();
            p.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
            p.age = c.getInt(c.getColumnIndexOrThrow("age"));
            p.heightCm = c.getDouble(c.getColumnIndexOrThrow("height_cm"));
            p.weightKg = c.getDouble(c.getColumnIndexOrThrow("weight_kg"));
            p.activityLevel = c.getString(c.getColumnIndexOrThrow("activity_level"));
            p.goal = c.getString(c.getColumnIndexOrThrow("goal"));
            p.targetCalories = c.getDouble(c.getColumnIndexOrThrow("target_calories"));
            p.targetProtein = c.getDouble(c.getColumnIndexOrThrow("target_protein_g"));
            p.targetCarbs = c.getDouble(c.getColumnIndexOrThrow("target_carbs_g"));
            p.targetFat = c.getDouble(c.getColumnIndexOrThrow("target_fat_g"));
        }
        c.close();
        return p;
    }

    public boolean saveProfile(Models.UserProfile p) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("user_id", p.userId);
        v.put("age", p.age);
        v.put("height_cm", p.heightCm);
        v.put("weight_kg", p.weightKg);
        v.put("activity_level", p.activityLevel);
        v.put("goal", p.goal);
        v.put("target_calories", p.targetCalories);
        v.put("target_protein_g", p.targetProtein);
        v.put("target_carbs_g", p.targetCarbs);
        v.put("target_fat_g", p.targetFat);
        db.beginTransaction();
        try {
            db.delete("user_profile", "user_id=?", new String[]{String.valueOf(p.userId)});
            db.insertOrThrow("user_profile", null, v);
            db.setTransactionSuccessful();
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            db.endTransaction();
        }
    }

    public Models.Dashboard getDashboard(long userId, String datePrefix) {
        Models.Dashboard dashboard = new Models.Dashboard();
        dashboard.profile = getProfile(userId);
        if (dashboard.profile != null) {
            SQLiteDatabase db = dbHelper.getReadableDatabase();
            Cursor c = db.rawQuery("SELECT * FROM meals WHERE user_id=? AND substr(consumed_at,1,10)=? " +
                    "ORDER BY consumed_at DESC", new String[]{String.valueOf(userId), datePrefix});
            while (c.moveToNext()) {
                Models.Meal meal = mealFromCursor(c);
                loadItems(db, meal);
                dashboard.meals.add(meal);
                dashboard.calories += meal.calories;
                dashboard.protein += meal.protein;
                dashboard.carbs += meal.carbs;
                dashboard.fat += meal.fat;
            }
            c.close();
        }
        return dashboard;
    }

    public long saveMeal(Models.Meal meal) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            meal.calories = meal.protein = meal.carbs = meal.fat = 0;
            for (Models.FoodItem item : meal.items) {
                meal.calories += item.calories;
                meal.protein += item.protein;
                meal.carbs += item.carbs;
                meal.fat += item.fat;
            }
            ContentValues v = new ContentValues();
            v.put("user_id", meal.userId);
            v.put("meal_name", meal.name);
            v.put("consumed_at", meal.consumedAt);
            v.put("image_path", meal.imagePath);
            v.put("total_calories", meal.calories);
            v.put("total_protein_g", meal.protein);
            v.put("total_carbs_g", meal.carbs);
            v.put("total_fat_g", meal.fat);
            v.put("created_at", nowIso());
            long mealId = db.insertOrThrow("meals", null, v);
            for (Models.FoodItem item : meal.items) {
                ContentValues iv = new ContentValues();
                iv.put("meal_id", mealId);
                iv.put("food_name", item.name);
                iv.put("quantity_g", item.quantityG);
                iv.put("calories", item.calories);
                iv.put("protein_g", item.protein);
                iv.put("carbs_g", item.carbs);
                iv.put("fat_g", item.fat);
                db.insertOrThrow("meal_items", null, iv);
            }
            db.setTransactionSuccessful();
            return mealId;
        } catch (Exception e) {
            return -1;
        } finally {
            db.endTransaction();
        }
    }

    public Models.Meal getMeal(long mealId, long userId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM meals WHERE id=? AND user_id=?",
                new String[]{String.valueOf(mealId), String.valueOf(userId)});
        Models.Meal meal = c.moveToFirst() ? mealFromCursor(c) : null;
        c.close();
        if (meal != null) loadItems(db, meal);
        return meal;
    }

    public boolean deleteMeal(long mealId, long userId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("meals", "id=? AND user_id=?",
                    new String[]{String.valueOf(mealId), String.valueOf(userId)});
            db.setTransactionSuccessful();
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            db.endTransaction();
        }
    }

    public Models.Progress getProgress(long userId, int days) {
        Models.Progress progress = new Models.Progress();
        Calendar calendar = Calendar.getInstance();
        for (int i = days - 1; i >= 0; i--) {
            Calendar day = (Calendar) calendar.clone();
            day.add(Calendar.DAY_OF_YEAR, -i);
            String prefix = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(day.getTime());
            Models.Dashboard dashboard = getDashboard(userId, prefix);
            Models.DayTotal total = new Models.DayTotal();
            total.date = prefix;
            total.calories = dashboard.calories;
            total.protein = dashboard.protein;
            total.carbs = dashboard.carbs;
            total.fat = dashboard.fat;
            progress.days.add(total);
        }
        for (Models.DayTotal day : progress.days) {
            progress.averageCalories += day.calories;
            progress.averageProtein += day.protein;
            progress.averageCarbs += day.carbs;
            progress.averageFat += day.fat;
        }
        if (!progress.days.isEmpty()) {
            progress.averageCalories /= progress.days.size();
            progress.averageProtein /= progress.days.size();
            progress.averageCarbs /= progress.days.size();
            progress.averageFat /= progress.days.size();
        }
        return progress;
    }

    private Models.Meal mealFromCursor(Cursor c) {
        Models.Meal meal = new Models.Meal();
        meal.id = c.getLong(c.getColumnIndexOrThrow("id"));
        meal.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
        meal.name = c.getString(c.getColumnIndexOrThrow("meal_name"));
        meal.consumedAt = c.getString(c.getColumnIndexOrThrow("consumed_at"));
        int imageIndex = c.getColumnIndex("image_path");
        meal.imagePath = imageIndex >= 0 ? c.getString(imageIndex) : null;
        meal.calories = c.getDouble(c.getColumnIndexOrThrow("total_calories"));
        meal.protein = c.getDouble(c.getColumnIndexOrThrow("total_protein_g"));
        meal.carbs = c.getDouble(c.getColumnIndexOrThrow("total_carbs_g"));
        meal.fat = c.getDouble(c.getColumnIndexOrThrow("total_fat_g"));
        return meal;
    }

    private void loadItems(SQLiteDatabase db, Models.Meal meal) {
        Cursor c = db.rawQuery("SELECT * FROM meal_items WHERE meal_id=? ORDER BY id",
                new String[]{String.valueOf(meal.id)});
        while (c.moveToNext()) {
            Models.FoodItem item = new Models.FoodItem();
            item.id = c.getLong(c.getColumnIndexOrThrow("id"));
            item.mealId = meal.id;
            item.name = c.getString(c.getColumnIndexOrThrow("food_name"));
            item.quantityG = c.getDouble(c.getColumnIndexOrThrow("quantity_g"));
            item.calories = c.getDouble(c.getColumnIndexOrThrow("calories"));
            item.protein = c.getDouble(c.getColumnIndexOrThrow("protein_g"));
            item.carbs = c.getDouble(c.getColumnIndexOrThrow("carbs_g"));
            item.fat = c.getDouble(c.getColumnIndexOrThrow("fat_g"));
            meal.items.add(item);
        }
        c.close();
    }

    public static String nowIso() {
        return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(System.currentTimeMillis());
    }
}

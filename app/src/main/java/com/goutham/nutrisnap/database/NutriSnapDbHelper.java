package com.goutham.nutrisnap.database;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class NutriSnapDbHelper extends SQLiteOpenHelper {
    public static final String DB_NAME = "nutrisnap.db";
    private static final int DB_VERSION = 1;

    public NutriSnapDbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE users (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT UNIQUE NOT NULL, " +
                "email TEXT UNIQUE, password_hash TEXT NOT NULL, created_at TEXT NOT NULL)");
        db.execSQL("CREATE TABLE user_profile (" +
                "user_id INTEGER PRIMARY KEY, age INTEGER, height_cm REAL, weight_kg REAL, " +
                "activity_level TEXT, goal TEXT, target_calories REAL, target_protein_g REAL, " +
                "target_carbs_g REAL, target_fat_g REAL, " +
                "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE)");
        db.execSQL("CREATE TABLE meals (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER NOT NULL, meal_name TEXT NOT NULL, " +
                "consumed_at TEXT NOT NULL, image_path TEXT, total_calories REAL NOT NULL, " +
                "total_protein_g REAL NOT NULL, total_carbs_g REAL NOT NULL, total_fat_g REAL NOT NULL, " +
                "created_at TEXT NOT NULL, FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE)");
        db.execSQL("CREATE TABLE meal_items (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, meal_id INTEGER NOT NULL, food_name TEXT NOT NULL, " +
                "quantity_g REAL NOT NULL, calories REAL NOT NULL, protein_g REAL NOT NULL, " +
                "carbs_g REAL NOT NULL, fat_g REAL NOT NULL, " +
                "FOREIGN KEY(meal_id) REFERENCES meals(id) ON DELETE CASCADE)");
        db.execSQL("CREATE INDEX idx_meals_user_date ON meals(user_id, consumed_at)");
        db.execSQL("CREATE INDEX idx_items_meal ON meal_items(meal_id)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS meal_items");
        db.execSQL("DROP TABLE IF EXISTS meals");
        db.execSQL("DROP TABLE IF EXISTS user_profile");
        db.execSQL("DROP TABLE IF EXISTS users");
        onCreate(db);
    }
}

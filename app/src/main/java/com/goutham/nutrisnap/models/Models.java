package com.goutham.nutrisnap.models;

import java.util.ArrayList;
import java.util.List;

public class Models {
    public static class UserProfile {
        public long userId;
        public int age;
        public double heightCm, weightKg;
        public String activityLevel = "moderate";
        public String goal = "maintain";
        public double targetCalories, targetProtein, targetCarbs, targetFat;

        public boolean isComplete() {
            return age > 0 && heightCm > 0 && weightKg > 0;
        }
    }

    public static class FoodItem {
        public long id, mealId;
        public String name;
        public double quantityG, calories, protein, carbs, fat;
    }

    public static class Meal {
        public long id, userId;
        public String name;
        public String consumedAt;
        public String imagePath;
        public double calories, protein, carbs, fat;
        public final List<FoodItem> items = new ArrayList<>();
    }

    public static class Dashboard {
        public double calories, protein, carbs, fat;
        public UserProfile profile;
        public final List<Meal> meals = new ArrayList<>();
    }

    public static class DayTotal {
        public String date;
        public double calories, protein, carbs, fat;
    }

    public static class Progress {
        public final List<DayTotal> days = new ArrayList<>();
        public double averageCalories, averageProtein, averageCarbs, averageFat;
    }
}

package com.goutham.nutrisnap.utils;

import com.goutham.nutrisnap.models.Models;

public class NutritionCalculator {
    public static Models.UserProfile calculate(int age, double heightCm, double weightKg,
                                               String activityLevel, String goal) {
        Models.UserProfile p = new Models.UserProfile();
        p.age = age;
        p.heightCm = heightCm;
        p.weightKg = weightKg;
        p.activityLevel = activityLevel;
        p.goal = goal;

        // POC formula: Mifflin-St Jeor using a neutral sex coefficient.
        double bmr = 10 * weightKg + 6.25 * heightCm - 5 * age - 78;
        double factor;
        switch (activityLevel) {
            case "light": factor = 1.375; break;
            case "very": factor = 1.725; break;
            case "high": factor = 1.9; break;
            default: factor = 1.55;
        }
        p.targetCalories = bmr * factor;
        if ("lose".equals(goal)) p.targetCalories -= 350;
        if ("gain".equals(goal)) p.targetCalories += 300;
        p.targetProtein = weightKg * 1.5;
        p.targetFat = p.targetCalories * 0.27 / 9;
        p.targetCarbs = (p.targetCalories - p.targetProtein * 4 - p.targetFat * 9) / 4;
        if (p.targetCalories < 1200) p.targetCalories = 1200;
        return p;
    }
}

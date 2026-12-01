package com.goutham.nutrisnap.utils;

public class MealReminder {
    public String id;
    public String name;
    public int hour;
    public int minute;

    public MealReminder(String id, String name, int hour, int minute) {
        this.id = id;
        this.name = name;
        this.hour = hour;
        this.minute = minute;
    }
}

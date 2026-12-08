package com.example.pacu;

public class DailyChallenge {
    public final String title;
    public final String description;
    public final int targetMinutes;

    public DailyChallenge(String title, String description, int targetMinutes) {
        this.title = title; this.description = description; this.targetMinutes = targetMinutes;
    }
}

package com.example.project.models;

public class DetailedGuide {
    private String warmup;
    private String main;
    private String cooldown;

    public DetailedGuide(String warmup, String main, String cooldown) {
        this.warmup = warmup;
        this.main = main;
        this.cooldown = cooldown;
    }

    public String getWarmup() { return warmup; }
    public String getMain() { return main; }
    public String getCooldown() { return cooldown; }
}
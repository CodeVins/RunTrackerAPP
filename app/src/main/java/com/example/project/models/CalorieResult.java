package com.example.project.models;

// 칼로리 계산 및 음식 환산 결과를 담는 모델
public class CalorieResult {
    private int burnedCalories; // 소모 칼로리 (kcal)
    private String foodEquivalent; // 환산된 음식 이름
    private String foodEmoji; // 환산된 음식 이모지 (Android에서는 텍스트로 대체)
    private String description; // Gemini가 생성한 코멘트

    public CalorieResult(int burnedCalories, String foodEquivalent, String foodEmoji, String description) {
        this.burnedCalories = burnedCalories;
        this.foodEquivalent = foodEquivalent;
        this.foodEmoji = foodEmoji;
        this.description = description;
    }

    // Getter methods
    public int getBurnedCalories() { return burnedCalories; }
    public String getFoodEquivalent() { return foodEquivalent; }
    public String getFoodEmoji() { return foodEmoji; }
    public String getDescription() { return description; }
}
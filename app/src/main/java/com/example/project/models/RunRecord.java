package com.example.project.models;

import com.google.firebase.Timestamp;

public class RunRecord {
    private String id;
    private String date; // UI 표시용 문자열 (예: "오늘", "어제")
    private double distance; // km
    private String time; // "00:32:10"
    private int calories; // kcal
    private Timestamp timestamp; // Firestore 정렬용 실제 시간

    // Firestore 역직렬화를 위한 빈 생성자 (필수)
    public RunRecord() {}

    // UI Mock용 생성자 (초기 테스트용)
    public RunRecord(String id, String date, double distance, String time, int calories) {
        this.id = id;
        this.date = date;
        this.distance = distance;
        this.time = time;
        this.calories = calories;
    }

    // Firestore 저장용 생성자 (Timestamp 포함)
    public RunRecord(String id, double distance, String time, int calories, Timestamp timestamp) {
        this.id = id;
        this.distance = distance;
        this.time = time;
        this.calories = calories;
        this.timestamp = timestamp;
        this.date = "오늘"; // 기본값, 실제 날짜 표시는 timestamp를 변환하여 사용
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; } // Firestore ID 세팅용

    public String getDate() { return date; }
    public double getDistance() { return distance; }
    public String getTime() { return time; }
    public int getCalories() { return calories; }
    public Timestamp getTimestamp() { return timestamp; }
}
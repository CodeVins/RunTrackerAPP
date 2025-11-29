package com.example.project.models;

// 로그인/회원가입 시 수집된 사용자 정보
public class UserProfile {
    private String name;
    private int age;
    private String gender; // "male" or "female"
    private int weight; // kg (칼로리 계산용)
    private int height; // cm

    public UserProfile(String name, int age, String gender, int weight, int height) {
        this.name = name;
        this.age = age;
        this.gender = gender;
        this.weight = weight;
        this.height = height;
    }

    // Getter methods
    public String getName() { return name; }
    public int getAge() { return age; }
    public String getGender() { return gender; }
    public int getWeight() { return weight; }
    public int getHeight() { return height; }

    // 기본 생성자 (Firebase Firestore 사용 시 필요)
    public UserProfile() {}
}
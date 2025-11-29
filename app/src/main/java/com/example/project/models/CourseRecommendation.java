package com.example.project.models;

import java.util.List;

public class CourseRecommendation {
    private String name;
    private String distance;
    private String difficulty;
    private String description;
    private String startPoint;
    private String endPoint;

    // 새로 추가된 필드들
    private String coursePath;
    private DetailedGuide detailedGuide;
    private List<String> pros;
    private String tips;

    public CourseRecommendation(String name, String distance, String difficulty, String description,
                                String startPoint, String endPoint, String coursePath,
                                DetailedGuide detailedGuide, List<String> pros, String tips) {
        this.name = name;
        this.distance = distance;
        this.difficulty = difficulty;
        this.description = description;
        this.startPoint = startPoint;
        this.endPoint = endPoint;
        this.coursePath = coursePath;
        this.detailedGuide = detailedGuide;
        this.pros = pros;
        this.tips = tips;
    }

    // Getters
    public String getName() { return name; }
    public String getDistance() { return distance; }
    public String getDifficulty() { return difficulty; }
    public String getDescription() { return description; }
    public String getStartPoint() { return startPoint; }
    public String getEndPoint() { return endPoint; }
    public String getCoursePath() { return coursePath; }
    public DetailedGuide getDetailedGuide() { return detailedGuide; }
    public List<String> getPros() { return pros; }
    public String getTips() { return tips; }
}
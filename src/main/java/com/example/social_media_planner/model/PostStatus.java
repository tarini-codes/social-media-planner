package com.example.social_media_planner.model;

public enum PostStatus {
    PENDING("Pending"),
    PUBLISHED("Published"),
    FAILED("Failed");

    private final String label;

    PostStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
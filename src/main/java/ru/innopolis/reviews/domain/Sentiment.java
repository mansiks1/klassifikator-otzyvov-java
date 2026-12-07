package ru.innopolis.reviews.domain;

public enum Sentiment {
    POSITIVE("positive"), NEGATIVE("negative");

    private final String value;

    Sentiment(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}

package ru.innopolis.reviews.domain;

public interface EventLogger {
    void info(String message);
    void error(String message, Exception cause);
}

package ru.innopolis.reviews.domain;

public final class ResultStorageException extends RuntimeException {
    public ResultStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}

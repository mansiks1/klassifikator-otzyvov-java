package ru.innopolis.reviews.domain;

public interface ResultRepository {
    void save(ClassificationResult result) throws ResultStorageException;
}

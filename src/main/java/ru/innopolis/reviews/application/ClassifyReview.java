package ru.innopolis.reviews.application;

import ru.innopolis.reviews.domain.ClassificationResult;
import ru.innopolis.reviews.domain.EventLogger;
import ru.innopolis.reviews.domain.ResultRepository;
import ru.innopolis.reviews.domain.ReviewClassifier;

public final class ClassifyReview {
    private final ReviewClassifier classifier;
    private final ResultRepository repository;
    private final EventLogger logger;

    public ClassifyReview(ReviewClassifier classifier, ResultRepository repository,
                          EventLogger logger) {
        this.classifier = classifier;
        this.repository = repository;
        this.logger = logger;
    }

    public ClassificationResult execute(String text) {
        validate(text);
        ClassificationResult result = classifier.classify(text);
        // Возвращаем успешный результат после записи. Сбой хранилища обработает HTTP-адаптер.
        repository.save(result);
        logger.info("Review classified: " + result.sentiment().value());
        return result;
    }

    private void validate(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Field 'text' must be a non-blank string");
        }
    }
}

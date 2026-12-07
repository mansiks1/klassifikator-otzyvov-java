package ru.innopolis.reviews.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import ru.innopolis.reviews.domain.ClassificationResult;
import ru.innopolis.reviews.domain.EventLogger;
import ru.innopolis.reviews.domain.ResultStorageException;
import ru.innopolis.reviews.domain.ReviewClassifier;
import ru.innopolis.reviews.domain.Sentiment;

class ClassifyReviewTest {
    private final List<ClassificationResult> saved = new ArrayList<>();
    private final RecordingLogger logger = new RecordingLogger();
    private final ReviewClassifier classifier = new ReviewClassifier(Map.of("отличный", 2.0), 0);
    private final ClassifyReview useCase = new ClassifyReview(classifier, saved::add, logger);

    @Test
    void returnsAndPersistsTheClassification() {
        var expected = new ClassificationResult(Sentiment.POSITIVE);

        var result = useCase.execute("отличный товар");

        assertEquals(expected, result);
        assertEquals(List.of(expected), saved);
        assertEquals(1, logger.infoMessages.size());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    void rejectsBlankInputWithoutSavingOrLoggingSuccess(String text) {
        assertThrows(IllegalArgumentException.class, () -> useCase.execute(text));

        assertTrue(saved.isEmpty());
        assertTrue(logger.infoMessages.isEmpty());
    }

    @Test
    void failedSaveDoesNotLogSuccess() {
        var failingUseCase = new ClassifyReview(classifier, result -> {
            throw new ResultStorageException("test failure", null);
        }, logger);

        assertThrows(ResultStorageException.class, () -> failingUseCase.execute("отличный"));

        assertTrue(logger.infoMessages.isEmpty());
    }

    private static final class RecordingLogger implements EventLogger {
        private final List<String> infoMessages = new ArrayList<>();

        @Override
        public void info(String message) {
            infoMessages.add(message);
        }

        @Override
        public void error(String message, Exception cause) {
            throw new AssertionError("Unexpected error log", cause);
        }
    }
}

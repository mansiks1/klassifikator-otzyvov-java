package ru.innopolis.reviews.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReviewClassifierTest {
    @ParameterizedTest
    @CsvSource({
            "отличный товар, POSITIVE",
            "плохой товар, NEGATIVE",
            "неизвестное слово, NEGATIVE",
            "отличный плохой плохой, NEGATIVE",
            "отличный плохой, POSITIVE",
            "Отличный, NEGATIVE",
            "отличный!, NEGATIVE"
    })
    void classifiesBySumOfKnownWordWeights(String text, Sentiment expected) {
        var classifier = new ReviewClassifier(Map.of("отличный", 2.0, "плохой", -1.0), 0);

        var result = classifier.classify(text);

        assertEquals(expected, result.sentiment());
    }

    @Test
    void scoreEqualToConfiguredThresholdIsNegative() {
        var classifier = new ReviewClassifier(Map.of("отличный", 2.0), 2.0);

        var result = classifier.classify("отличный");

        assertEquals(Sentiment.NEGATIVE, result.sentiment());
    }

    @Test
    void changingSourceMapDoesNotChangeLoadedWeights() {
        var source = new HashMap<>(Map.of("отличный", 2.0));
        var classifier = new ReviewClassifier(source, 0);
        source.put("отличный", -2.0);

        var result = classifier.classify("отличный");

        assertEquals(Sentiment.POSITIVE, result.sentiment());
    }
}

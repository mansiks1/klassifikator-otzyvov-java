package ru.innopolis.reviews.domain;

import java.util.Map;

public final class ReviewClassifier {
    private final Map<String, Double> weights;
    private final double threshold;

    public ReviewClassifier(Map<String, Double> weights, double threshold) {
        this.weights = Map.copyOf(weights);
        this.threshold = threshold;
    }

    public ClassificationResult classify(String text) {
        double score = 0;
        // Сохраняется алгоритм прототипа: регистр и пунктуация не меняются.
        for (String word : text.split(" ")) {
            score += weights.getOrDefault(word, 0.0);
        }
        // Как в прототипе, значение на пороге относится к negative.
        return new ClassificationResult(
                score > threshold ? Sentiment.POSITIVE : Sentiment.NEGATIVE);
    }
}

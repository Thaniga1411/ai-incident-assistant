package com.thaniga.incidents.incident;

import com.thaniga.incidents.incident.IncidentDtos.SimilarIncident;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Finds resolved incidents that read like a new one, using TF-IDF and cosine similarity.
 * Rare words such as "voicemail" count for more than words found in most incidents.
 */
@Component
public class SimilarIncidents {

    private static final int LIMIT = 3;
    private static final double THRESHOLD = 0.12;
    private static final Set<String> STOP_WORDS = Set.of("the", "and", "for", "are", "not", "but", "was", "has", "have",
            "with", "this", "that", "from", "they", "when", "our", "all", "any", "can", "cannot", "since", "after", "been");

    private final IncidentRepository incidents;

    public SimilarIncidents(IncidentRepository incidents) {
        this.incidents = incidents;
    }

    public List<SimilarIncident> to(Incident target) {
        // Only the latest 500, so the work stays small as history grows.
        return rank(target, incidents.findTop500ByStatusOrderByIdDesc(Status.RESOLVED));
    }

    static List<SimilarIncident> rank(Incident target, List<Incident> resolved) {
        var candidates = resolved.stream().filter(i -> !i.getId().equals(target.getId())).toList();
        var documents = candidates.stream().map(SimilarIncidents::wordCounts).toList();
        Map<String, Integer> documentsWithWord = new HashMap<>();
        documents.forEach(d -> d.keySet().forEach(word -> documentsWithWord.merge(word, 1, Integer::sum)));

        var targetVector = weigh(wordCounts(target), documentsWithWord, documents.size());
        record Match(Incident incident, double score) { }
        return java.util.stream.IntStream.range(0, candidates.size())
                .mapToObj(n -> new Match(candidates.get(n),
                        cosine(targetVector, weigh(documents.get(n), documentsWithWord, documents.size()))))
                .filter(m -> m.score() >= THRESHOLD)
                .sorted(Comparator.comparingDouble(Match::score).reversed())
                .limit(LIMIT)
                .map(m -> new SimilarIncident(m.incident().getId(), m.incident().getTitle(),
                        m.incident().getResolution(), (int) Math.round(m.score() * 100)))
                .toList();
    }

    private static Map<String, Double> wordCounts(Incident incident) {
        Map<String, Double> counts = new HashMap<>();
        // The title is counted twice because it carries most of the meaning.
        String text = incident.getTitle() + " " + incident.getTitle() + " " + incident.getDescription();
        Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(word -> word.length() > 2 && !STOP_WORDS.contains(word))
                // A light plural rule, so "calls" matches "call".
                .map(word -> word.length() > 3 && word.endsWith("s") ? word.substring(0, word.length() - 1) : word)
                .forEach(word -> counts.merge(word, 1.0, Double::sum));
        return counts;
    }

    private static Map<String, Double> weigh(Map<String, Double> counts, Map<String, Integer> documentsWithWord, int total) {
        Map<String, Double> weights = new HashMap<>();
        counts.forEach((word, count) ->
                weights.put(word, count * (1 + Math.log((1.0 + total) / (1 + documentsWithWord.getOrDefault(word, 0))))));
        return weights;
    }

    private static double cosine(Map<String, Double> a, Map<String, Double> b) {
        double dot = a.entrySet().stream().mapToDouble(e -> e.getValue() * b.getOrDefault(e.getKey(), 0.0)).sum();
        return dot == 0 ? 0 : dot / (length(a) * length(b));
    }

    private static double length(Map<String, Double> vector) {
        return Math.sqrt(vector.values().stream().mapToDouble(v -> v * v).sum());
    }
}

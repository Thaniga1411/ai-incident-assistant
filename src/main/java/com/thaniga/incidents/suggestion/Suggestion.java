package com.thaniga.incidents.suggestion;

import com.thaniga.incidents.incident.Category;
import com.thaniga.incidents.incident.Priority;
import java.util.List;

public record Suggestion(Category category, Priority priority, String reason, List<String> steps, Source source) {
    public enum Source { AI, RULES }
}

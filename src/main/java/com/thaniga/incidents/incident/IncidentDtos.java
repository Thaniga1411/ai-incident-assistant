package com.thaniga.incidents.incident;

import com.thaniga.incidents.suggestion.Suggestion;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class IncidentDtos {
    private IncidentDtos() { }

    public record ReportRequest(@NotBlank @Size(max = 150) String title,
                                @NotBlank @Size(max = 3000) String description) { }

    public record TriageRequest(@NotNull Category category, @NotNull Priority priority) { }

    public record ResolveRequest(@NotBlank @Size(max = 2000) String resolution) { }

    public record Summary(Long id, String title, String reporterName, Status status, Category category,
                          Priority priority, Instant createdAt, Instant dueAt, boolean overdue) {
        static Summary from(Incident i, Instant now) {
            return new Summary(i.getId(), i.getTitle(), i.getReporterName(), i.getStatus(), i.getCategory(),
                    i.getPriority(), i.getCreatedAt(), i.getDueAt(), i.isOverdue(now));
        }
    }

    public record SimilarIncident(Long id, String title, String resolution, int matchPercent) { }

    /** suggestion and similar are for engineers only; reporters get null and an empty list. */
    public record Detail(Summary incident, String description, String engineerName, String resolution,
                         Instant resolvedAt, Suggestion suggestion, List<SimilarIncident> similar) { }

    /** averageFixHours and acceptedPercent are null until there is something to measure. */
    public record Dashboard(long open, long overdue, long resolved, Double averageFixHours, Integer acceptedPercent,
                            Map<Category, Long> openByCategory) { }
}

package com.thaniga.incidents.incident;

import com.thaniga.incidents.suggestion.Suggestion;
import com.thaniga.incidents.user.User;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "incidents")
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    /** Optimistic lock: two engineers cannot take the same incident. */
    @Version
    private long version;
    private String title;
    private String description;
    private Long reporterId;
    private String reporterName;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private Status status = Status.NEW;
    private Instant createdAt;

    // What the assistant suggested. Kept apart from the engineer's decision so the two can be compared.
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private Category suggestedCategory;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private Priority suggestedPriority;
    private String suggestionReason;
    private String suggestedSteps;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private Suggestion.Source suggestionSource;

    // What the engineer decided.
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private Category category;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private Priority priority;
    private String engineerName;
    private Instant dueAt;
    private String resolution;
    private Instant resolvedAt;

    protected Incident() { }

    public Incident(String title, String description, User reporter, Instant createdAt) {
        this.title = title;
        this.description = description;
        this.reporterId = reporter.getId();
        this.reporterName = reporter.getFullName();
        this.createdAt = createdAt;
    }

    public void suggest(Suggestion suggestion) {
        this.suggestedCategory = suggestion.category();
        this.suggestedPriority = suggestion.priority();
        this.suggestionReason = suggestion.reason();
        this.suggestedSteps = String.join("\n", suggestion.steps());
        this.suggestionSource = suggestion.source();
    }

    public void triage(Category category, Priority priority, String engineerName) {
        this.category = category;
        this.priority = priority;
        this.engineerName = engineerName;
        this.dueAt = createdAt.plus(priority.target);
        this.status = Status.IN_PROGRESS;
    }

    public void resolve(String resolution, Instant when) {
        this.resolution = resolution;
        this.resolvedAt = when;
        this.status = Status.RESOLVED;
    }

    /** An incident nobody has triaged yet is measured against its suggested priority. */
    public Instant getDueAt() {
        if (dueAt != null) {
            return dueAt;
        }
        return suggestedPriority == null ? null : createdAt.plus(suggestedPriority.target);
    }

    public boolean isOverdue(Instant now) {
        return status != Status.RESOLVED && getDueAt() != null && getDueAt().isBefore(now);
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Long getReporterId() { return reporterId; }
    public String getReporterName() { return reporterName; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Category getSuggestedCategory() { return suggestedCategory; }
    public Priority getSuggestedPriority() { return suggestedPriority; }
    public String getSuggestionReason() { return suggestionReason; }
    public List<String> getSuggestedSteps() {
        return suggestedSteps == null ? List.of() : suggestedSteps.lines().toList();
    }
    public Suggestion.Source getSuggestionSource() { return suggestionSource; }
    public Category getCategory() { return category; }
    public Priority getPriority() { return priority; }
    public String getEngineerName() { return engineerName; }
    public String getResolution() { return resolution; }
    public Instant getResolvedAt() { return resolvedAt; }
}

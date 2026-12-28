package com.thaniga.incidents.incident;

import com.thaniga.incidents.incident.IncidentDtos.Dashboard;
import com.thaniga.incidents.incident.IncidentDtos.Detail;
import com.thaniga.incidents.incident.IncidentDtos.ReportRequest;
import com.thaniga.incidents.incident.IncidentDtos.Summary;
import com.thaniga.incidents.incident.IncidentDtos.TriageRequest;
import com.thaniga.incidents.suggestion.Suggestion;
import com.thaniga.incidents.user.User;
import com.thaniga.incidents.user.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IncidentService {

    public record IncidentReported(Long incidentId) { }

    private static final int DEMO_CAPACITY = 500;

    private final IncidentRepository incidents;
    private final UserRepository users;
    private final SimilarIncidents similar;
    private final ApplicationEventPublisher events;
    private final boolean demo;

    public IncidentService(IncidentRepository incidents, UserRepository users, SimilarIncidents similar,
                           ApplicationEventPublisher events, @Value("${app.demo}") boolean demo) {
        this.incidents = incidents;
        this.users = users;
        this.similar = similar;
        this.events = events;
        this.demo = demo;
    }

    /** Saves and returns at once. The suggestion is made in the background, so a slow AI reply never blocks a report. */
    @Transactional
    public Summary report(Long userId, ReportRequest request) {
        if (demo && incidents.count() >= DEMO_CAPACITY) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "The demo is full. It resets when it restarts.");
        }
        var incident = incidents.save(new Incident(request.title().trim(), request.description().trim(),
                user(userId), Instant.now()));
        events.publishEvent(new IncidentReported(incident.getId()));
        return Summary.from(incident, Instant.now());
    }

    @Transactional(readOnly = true)
    public List<Summary> list(Long userId, boolean engineer, Status status) {
        List<Incident> found;
        if (!engineer) {
            found = incidents.findByReporterIdOrderByIdDesc(userId);
        } else {
            found = status == null ? incidents.findAllByOrderByIdDesc() : incidents.findByStatusOrderByIdDesc(status);
        }
        Instant now = Instant.now();
        return found.stream().map(i -> Summary.from(i, now)).toList();
    }

    @Transactional(readOnly = true)
    public Detail detail(Long id, Long userId, boolean engineer) {
        Incident incident = find(id);
        // Someone else's incident looks the same as a missing one, so IDs can't be probed.
        if (!engineer && !incident.getReporterId().equals(userId)) {
            throw notFound();
        }
        return toDetail(incident, engineer);
    }

    /** The engineer decides, whether or not that matches the suggestion. */
    @Transactional
    public Detail triage(Long id, Long engineerId, TriageRequest request) {
        Incident incident = find(id);
        if (incident.getStatus() != Status.NEW) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This incident was already triaged");
        }
        incident.triage(request.category(), request.priority(), user(engineerId).getFullName());
        return toDetail(incident, true);
    }

    @Transactional
    public Detail resolve(Long id, String resolution) {
        Incident incident = find(id);
        if (incident.getStatus() != Status.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only an incident in progress can be resolved");
        }
        incident.resolve(resolution.trim(), Instant.now());
        return toDetail(incident, true);
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard() {
        Instant now = Instant.now();
        var all = incidents.findAll();
        var open = all.stream().filter(i -> i.getStatus() != Status.RESOLVED).toList();
        var resolved = all.stream().filter(i -> i.getStatus() == Status.RESOLVED).toList();
        var averageMinutes = resolved.stream()
                .mapToLong(i -> Duration.between(i.getCreatedAt(), i.getResolvedAt()).toMinutes()).average();
        Double averageHours = averageMinutes.isPresent() ? Math.round(averageMinutes.getAsDouble() / 6) / 10.0 : null;

        var reviewed = all.stream().filter(i -> i.getCategory() != null && i.getSuggestedCategory() != null).toList();
        long accepted = reviewed.stream().filter(i -> i.getCategory() == i.getSuggestedCategory()
                && i.getPriority() == i.getSuggestedPriority()).count();
        Integer acceptedPercent = reviewed.isEmpty() ? null : Math.round(100f * accepted / reviewed.size());

        Map<Category, Long> byCategory = new TreeMap<>();
        for (Incident i : open) {
            Category category = i.getCategory() != null ? i.getCategory() : i.getSuggestedCategory();
            byCategory.merge(category == null ? Category.OTHER : category, 1L, Long::sum);
        }
        return new Dashboard(open.size(), open.stream().filter(i -> i.isOverdue(now)).count(), resolved.size(),
                averageHours, acceptedPercent, byCategory);
    }

    private Detail toDetail(Incident i, boolean engineer) {
        boolean suggested = engineer && i.getSuggestedCategory() != null;
        return new Detail(Summary.from(i, Instant.now()), i.getDescription(), i.getEngineerName(), i.getResolution(),
                i.getResolvedAt(),
                suggested ? new Suggestion(i.getSuggestedCategory(), i.getSuggestedPriority(), i.getSuggestionReason(),
                        i.getSuggestedSteps(), i.getSuggestionSource()) : null,
                engineer ? similar.to(i) : List.of());
    }

    private Incident find(Long id) {
        return incidents.findById(id).orElseThrow(IncidentService::notFound);
    }

    private User user(Long id) {
        // A signed token can outlive its user when an in-memory database restarts.
        return users.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in again"));
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found");
    }
}

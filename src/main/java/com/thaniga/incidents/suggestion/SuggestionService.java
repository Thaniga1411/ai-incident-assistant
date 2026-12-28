package com.thaniga.incidents.suggestion;

import com.thaniga.incidents.incident.Incident;
import com.thaniga.incidents.incident.IncidentRepository;
import com.thaniga.incidents.incident.IncidentService.IncidentReported;
import com.thaniga.incidents.incident.SimilarIncidents;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

/** Adds a suggestion to each new incident: from Claude when possible, otherwise from rules. */
@Service
public class SuggestionService {

    private static final Logger log = LoggerFactory.getLogger(SuggestionService.class);

    private final IncidentRepository incidents;
    private final SimilarIncidents similar;
    private final ClaudeSuggester claude;
    private final RuleSuggester rules;
    private final int dailyLimit;
    private LocalDate day = LocalDate.now();
    private int callsToday;

    public SuggestionService(IncidentRepository incidents, SimilarIncidents similar, ClaudeSuggester claude,
                             RuleSuggester rules, @Value("${app.ai.daily-limit}") int dailyLimit) {
        this.incidents = incidents;
        this.similar = similar;
        this.claude = claude;
        this.rules = rules;
        this.dailyLimit = dailyLimit;
    }

    /** Runs after the report is saved, on another thread, with no database transaction open during the AI call. */
    @Async
    @TransactionalEventListener
    public void onReported(IncidentReported event) {
        Incident incident = incidents.findById(event.incidentId()).orElseThrow();
        incident.suggest(suggest(incident));
        try {
            incidents.save(incident);
        } catch (OptimisticLockingFailureException e) {
            log.info("Incident {} was triaged before its suggestion was ready", incident.getId());
        }
    }

    Suggestion suggest(Incident incident) {
        if (claude.isAvailable() && takeCall()) {
            try {
                return claude.suggest(incident.getTitle(), incident.getDescription(), similar.to(incident));
            } catch (RuntimeException e) {
                // A failed AI call must never leave an incident without help.
                log.warn("AI suggestion failed for incident {}, using rules: {}", incident.getId(), e.toString());
            }
        }
        return rules.suggest(incident.getTitle(), incident.getDescription());
    }

    private synchronized boolean takeCall() {
        LocalDate today = LocalDate.now();
        if (!today.equals(day)) {
            day = today;
            callsToday = 0;
        }
        return callsToday++ < dailyLimit;
    }
}

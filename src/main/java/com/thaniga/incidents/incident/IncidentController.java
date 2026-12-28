package com.thaniga.incidents.incident;

import com.thaniga.incidents.incident.IncidentDtos.Dashboard;
import com.thaniga.incidents.incident.IncidentDtos.Detail;
import com.thaniga.incidents.incident.IncidentDtos.ReportRequest;
import com.thaniga.incidents.incident.IncidentDtos.ResolveRequest;
import com.thaniga.incidents.incident.IncidentDtos.Summary;
import com.thaniga.incidents.incident.IncidentDtos.TriageRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class IncidentController {

    private final IncidentService service;

    public IncidentController(IncidentService service) {
        this.service = service;
    }

    @PostMapping("/incidents")
    @ResponseStatus(HttpStatus.CREATED)
    Summary report(@Valid @RequestBody ReportRequest request, Authentication auth) {
        return service.report(userId(auth), request);
    }

    /** Engineers see every incident. Reporters see their own. */
    @GetMapping("/incidents")
    List<Summary> list(@RequestParam(name = "status", required = false) Status status, Authentication auth) {
        return service.list(userId(auth), isEngineer(auth), status);
    }

    @GetMapping("/incidents/{id}")
    Detail detail(@PathVariable("id") Long id, Authentication auth) {
        return service.detail(id, userId(auth), isEngineer(auth));
    }

    @PostMapping("/incidents/{id}/triage")
    @PreAuthorize("hasRole('ENGINEER')")
    Detail triage(@PathVariable("id") Long id, @Valid @RequestBody TriageRequest request, Authentication auth) {
        return service.triage(id, userId(auth), request);
    }

    @PostMapping("/incidents/{id}/resolve")
    @PreAuthorize("hasRole('ENGINEER')")
    Detail resolve(@PathVariable("id") Long id, @Valid @RequestBody ResolveRequest request) {
        return service.resolve(id, request.resolution());
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasRole('ENGINEER')")
    Dashboard dashboard() {
        return service.dashboard();
    }

    private static Long userId(Authentication auth) {
        return Long.valueOf(auth.getName());
    }

    private static boolean isEngineer(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> "ROLE_ENGINEER".equals(a.getAuthority()));
    }
}

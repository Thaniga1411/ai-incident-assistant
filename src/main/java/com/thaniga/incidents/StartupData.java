package com.thaniga.incidents;

import com.thaniga.incidents.incident.Category;
import com.thaniga.incidents.incident.Incident;
import com.thaniga.incidents.incident.IncidentRepository;
import com.thaniga.incidents.incident.Priority;
import com.thaniga.incidents.suggestion.RuleSuggester;
import com.thaniga.incidents.user.AuthController;
import com.thaniga.incidents.user.Role;
import com.thaniga.incidents.user.User;
import com.thaniga.incidents.user.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first engineer and, in demo mode, made-up sample incidents. */
@Component
public class StartupData implements ApplicationRunner {

    private final UserRepository users;
    private final IncidentRepository incidents;
    private final RuleSuggester rules;
    private final PasswordEncoder passwords;
    private final boolean demo;
    private final String email;
    private final String password;

    public StartupData(UserRepository users, IncidentRepository incidents, RuleSuggester rules, PasswordEncoder passwords,
                       @Value("${app.demo}") boolean demo, @Value("${app.engineer-email}") String email,
                       @Value("${app.engineer-password}") String password) {
        this.users = users;
        this.incidents = incidents;
        this.rules = rules;
        this.passwords = passwords;
        this.demo = demo;
        this.email = AuthController.normalise(email);
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!email.isBlank() && !password.isBlank() && !users.existsByEmail(email)) {
            users.save(new User("Support Engineer", email, passwords.encode(password), Role.ENGINEER));
        }
        if (demo && !users.existsByEmail(AuthController.demoEmail(Role.REPORTER))) {
            User reporter = demoUser("Demo Reporter", Role.REPORTER);
            demoUser("Demo Engineer", Role.ENGINEER);
            addSamples(reporter);
        }
    }

    /** The password is random and thrown away: demo users can only enter through the demo button. */
    private User demoUser(String name, Role role) {
        return users.save(new User(name, AuthController.demoEmail(role), passwords.encode(UUID.randomUUID().toString()), role));
    }

    private void addSamples(User reporter) {
        resolved(reporter, 200, 3, "Calls not reaching the billing queue", "Callers choose option 2 but nobody in the billing queue gets the call.",
                Category.ROUTING, Priority.P2, "The queue had lost its skill after a call flow change. Added the billing skill back and published the flow.");
        resolved(reporter, 170, 2, "Agent locked out after password reset", "An agent changed the password and now the login page says access denied.",
                Category.AGENT_LOGIN, Priority.P3, "The single sign-on session was stale. Cleared it and the agent signed in.");
        resolved(reporter, 150, 7, "Robotic audio on remote agents' calls", "Customers say the voice is choppy and robotic when agents work from home.",
                Category.AUDIO_QUALITY, Priority.P3, "Packet loss on the VPN. Moved voice traffic out of the VPN tunnel.");
        resolved(reporter, 120, 5, "CRM screen pop shows the wrong customer", "When a call arrives, the CRM opens a different customer's record.",
                Category.INTEGRATION, Priority.P2, "Phone numbers were matched without the country code. Corrected the lookup format.");
        resolved(reporter, 96, 1, "All calls going to voicemail", "All calls since 9 am go straight to voicemail, even though agents are available.",
                Category.ROUTING, Priority.P1, "The holiday schedule was active on the wrong date. Turned it off.");
        resolved(reporter, 72, 20, "Daily report shows zero calls", "The queue performance report for yesterday shows no data.",
                Category.REPORTING, Priority.P3, "The report used the wrong time zone. Changed the filter and ran it again.");
        resolved(reporter, 50, 30, "How to add a new wallboard metric", "Request: we would like average wait time on the team wallboard.",
                Category.REPORTING, Priority.P4, "Added the metric to the wallboard and shared the steps.");

        open(reporter, 30, "Customers hear an echo on every call", "Several agents report that customers hear their own voice as an echo.", true);
        open(reporter, 6, "Transfers to the support queue are dropped", "Calls drop when they are transferred from sales to the support queue.", true);
        open(reporter, 2, "CRM contacts are not syncing", "New contacts added today are missing. The integration page shows an error.", false);
        open(reporter, 1, "Agents cannot log in this morning", "Several agents get an error on the login page after entering their password.", false);
    }

    private void resolved(User reporter, int hoursAgo, int hoursToFix, String title, String description,
                          Category category, Priority priority, String fix) {
        Instant created = Instant.now().minus(Duration.ofHours(hoursAgo));
        Incident incident = new Incident(title, description, reporter, created);
        incident.suggest(rules.suggest(title, description));
        incident.triage(category, priority, "Demo Engineer");
        incident.resolve(fix, created.plus(Duration.ofHours(hoursToFix)));
        incidents.save(incident);
    }

    private void open(User reporter, int hoursAgo, String title, String description, boolean started) {
        Incident incident = new Incident(title, description, reporter, Instant.now().minus(Duration.ofHours(hoursAgo)));
        var suggestion = rules.suggest(title, description);
        incident.suggest(suggestion);
        if (started) {
            incident.triage(suggestion.category(), suggestion.priority(), "Demo Engineer");
        }
        incidents.save(incident);
    }
}

package com.thaniga.incidents.suggestion;

import com.thaniga.incidents.incident.Category;
import com.thaniga.incidents.incident.Priority;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Keyword rules. Used when there is no AI key, the daily limit is reached, or the AI call fails. */
@Component
public class RuleSuggester {

    private static final Map<Category, Pattern> CATEGORIES = new LinkedHashMap<>();
    static {
        CATEGORIES.put(Category.AUDIO_QUALITY, words("audio|echo|voice quality|robotic|choppy|static|one-way|hear|microphone|headset"));
        CATEGORIES.put(Category.AGENT_LOGIN, words("log ?in|login|sign ?in|password|locked out|sso|access denied"));
        CATEGORIES.put(Category.INTEGRATION, words("crm|api|webhook|integration|sync|salesforce|screen pop"));
        CATEGORIES.put(Category.REPORTING, words("reports?|dashboards?|metrics?|export|statistics|wallboard"));
        CATEGORIES.put(Category.ROUTING, words("queues?|rout(e|ed|ing)|transfer(s|red)?|ivr|calls?|voicemail"));
    }
    private static final Pattern P1 = words("outage|everyone|all (agents|users|calls|customers)|completely down|no calls");
    private static final Pattern P2 = words("urgent|many|several|cannot|can't|failing|not (working|reaching)|dropped");
    private static final Pattern P4 = words("how (do|to)|question|request|cosmetic|typo|minor");

    public Suggestion suggest(String title, String description) {
        String text = title + " " + description;
        Category category = CATEGORIES.entrySet().stream().filter(e -> e.getValue().matcher(text).find())
                .map(Map.Entry::getKey).findFirst().orElse(Category.OTHER);
        Priority priority = P1.matcher(text).find() ? Priority.P1
                : P2.matcher(text).find() ? Priority.P2
                : P4.matcher(text).find() ? Priority.P4 : Priority.P3;
        return new Suggestion(category, priority, "Matched on keywords in the report.", steps(category), Suggestion.Source.RULES);
    }

    private static List<String> steps(Category category) {
        return switch (category) {
            case ROUTING -> List.of("Check the queue's agents and skills", "Review recent call flow changes", "Place a test call");
            case AGENT_LOGIN -> List.of("Check the account's status and role", "Ask for the exact error message", "Try another browser or network");
            case AUDIO_QUALITY -> List.of("Check the headset and microphone settings", "Test the network for packet loss", "Compare with another agent");
            case INTEGRATION -> List.of("Check the integration's status and credentials", "Look for errors in the API logs", "Retry one failed record");
            case REPORTING -> List.of("Check the date range and filters", "Compare with the raw data", "Check when the data last refreshed");
            case OTHER -> List.of("Ask when it started and who is affected", "Ask for steps to reproduce it");
        };
    }

    private static Pattern words(String alternatives) {
        return Pattern.compile("\\b(" + alternatives + ")\\b", Pattern.CASE_INSENSITIVE);
    }
}

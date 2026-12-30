# AI Incident Assistant

**A support ticket system where AI suggests and an engineer decides. Built with Spring Boot, React and the Claude API.**

**[Live demo](https://ai-incident-assistant-42ki.onrender.com)** (free hosting: the first load can take a minute, and data resets on restart; it currently uses the keyword rules, not Claude)

![CI](https://github.com/Thaniga1411/ai-incident-assistant/actions/workflows/ci.yml/badge.svg)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-brightgreen)
![React](https://img.shields.io/badge/React-19-61DAFB)

L2 support engineers often sort incoming incidents by hand and search for how a similar problem was fixed before. This project helps with both.

1. A reporter describes a problem, such as "Calls are not reaching the sales queue".
2. The assistant suggests a category, a priority and first steps, and finds similar resolved incidents with their fixes.
3. An engineer accepts or changes the suggestion, does the work and records the fix.
4. A dashboard shows open and overdue incidents, average time to fix, and how often engineers accept the suggestions.

This is a learning project. All sample incidents are made up.

## Screenshots

| The app suggests, the engineer decides | Dashboard |
|---|---|
| ![Incident with a suggestion and a similar past fix](docs/suggestion.png) | ![Dashboard with open and overdue incidents](docs/dashboard.png) |

The suggestion shown comes from the keyword rules, as in the live demo.

## How it works

```mermaid
flowchart LR
  React --> API["Spring Boot API"] --> DB[(H2 or MySQL)]
  API -- "after saving, in the background" --> Similar["Similar incidents (TF-IDF)"]
  Similar --> Claude --> Suggestion
  Similar -- "no key, daily limit or error" --> Rules["Keyword rules"] --> Suggestion
  Suggestion --> Engineer["Engineer decides"]
```

## Run it

**You need:** Java 21, Maven and Node.js 22.

```powershell
git clone https://github.com/Thaniga1411/ai-incident-assistant.git
cd ai-incident-assistant
powershell -ExecutionPolicy Bypass -File run-local.ps1
```

Open http://localhost:8080 and use the demo buttons. Data is kept in memory and cleared when the app stops.

**With Docker and MySQL:** copy `.env.example` to `.env`, replace the values, then run `docker compose up --build`.

### Turn on Claude

The app works without AI: keyword rules make the suggestions, and the screen says so. To use Claude, set `ANTHROPIC_API_KEY` before starting. Calls are paid.

| Variable | Default | Purpose |
|---|---|---|
| `ANTHROPIC_API_KEY` | none | Turns on Claude |
| `AI_MODEL` | `claude-opus-5-6` | Which Claude model to use |
| `AI_DAILY_LIMIT` | `50` | Most AI calls a day; rules take over after that |
| `DEMO_MODE` | `false` | Sample data and one-click demo sign-in |
| `JWT_SECRET` | random | Signing key, 32 or more characters |
| `ENGINEER_EMAIL`, `ENGINEER_PASSWORD` | none | Creates the first engineer |

## API

| Method | Path | Who | Purpose |
|---|---|---|---|
| POST | `/api/auth/register`, `/api/auth/login` | Anyone | Get a token |
| POST | `/api/incidents` | Signed in | Report a problem |
| GET | `/api/incidents`, `/api/incidents/{id}` | Signed in | Engineers see all, reporters see their own |
| POST | `/api/incidents/{id}/triage` | Engineer | Set category and priority |
| POST | `/api/incidents/{id}/resolve` | Engineer | Record the fix |
| GET | `/api/dashboard` | Engineer | Numbers for the dashboard |

Swagger UI: http://localhost:8080/swagger-ui.html

## Design decisions

- **A person always decides.** The suggestion and the decision are stored separately, so the acceptance rate can be measured.
- **AI never blocks a report.** The report is saved first and the suggestion runs in the background, outside any database transaction.
- **AI failure is expected.** If a call fails, is declined or passes the daily limit, keyword rules answer instead.
- **Structured output.** Claude can only answer with this app's own categories and priorities.
- **Less personal data leaves the app.** Email addresses and long numbers are hidden before text is sent to Claude. Names are not detected, so the form asks people to leave out customer details.
- **Report text is untrusted.** Claude is told to treat it as information, has no tools, and can't change anything by itself.
- **Similar incidents use TF-IDF**, not AI. It is free, fast and easy to explain, but it matches words rather than meaning.
- **Optimistic locking** stops two engineers from taking the same incident.

## Tests

```bash
mvn verify                    # 9 tests; the Claude SDK runs against a local fake server
node scripts/smoke-test.mjs   # full flow against a running app in demo mode
```

CI also builds the Docker image, starts it with MySQL and runs the full flow.

## Possible next steps

- Embeddings, to match incidents that use different words
- Email or Slack alerts before an incident becomes overdue
- An evaluation set to compare AI suggestions with keyword rules

## License

MIT

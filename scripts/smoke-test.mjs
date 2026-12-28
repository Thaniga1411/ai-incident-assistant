// End-to-end check of a running app in demo mode: report, triage, resolve.
// Usage: node scripts/smoke-test.mjs [base-url]
import assert from "node:assert/strict";

const base = process.argv[2] ?? "http://localhost:8080";

async function call(method, path, token, body) {
  const res = await fetch(base + path, {
    method,
    headers: { "Content-Type": "application/json", ...(token && { Authorization: `Bearer ${token}` }) },
    body: body && JSON.stringify(body),
  });
  return { status: res.status, data: await res.json().catch(() => null) };
}
const until = async (what, seconds, check) => {
  for (const end = Date.now() + seconds * 1000; Date.now() < end; await new Promise((r) => setTimeout(r, 1000))) {
    const result = await check().catch(() => null);
    if (result) return result;
  }
  throw new Error(`Timed out waiting for ${what}`);
};

await until("the app to start", 120, async () => (await call("GET", "/actuator/health")).status === 200);
const page = await fetch(`${base}/dashboard`);
assert.match(await page.text(), /id="root"/, "the React app is served on its own page addresses");

const [reporter, engineer] = await Promise.all(["REPORTER", "ENGINEER"].map(async (role) =>
  (await call("POST", "/api/auth/demo", null, { role })).data.token));

const reported = await call("POST", "/api/incidents", reporter, {
  title: "Calls not reaching the sales queue", description: "Smoke test: nobody gets the call",
});
assert.equal(reported.status, 201);
const path = `/api/incidents/${reported.data.id}`;

const detail = await until("the suggestion", 60, async () => {
  const { data } = await call("GET", path, engineer);
  return data.suggestion && data;
});
assert(detail.similar.length > 0, "similar incidents found");

const { category, priority } = detail.suggestion;
assert.equal((await call("POST", `${path}/triage`, reporter, { category, priority })).status, 403);
// Two engineers act at the same moment: only one may win.
const both = await Promise.all([1, 2].map(() => call("POST", `${path}/triage`, engineer, { category, priority })));
assert.deepEqual(both.map((r) => r.status).sort(), [200, 409]);
assert.equal((await call("POST", `${path}/resolve`, engineer, { resolution: "Smoke test finished" })).status, 200);
assert.equal((await call("GET", path, reporter)).data.incident.status, "RESOLVED");
assert.equal((await call("GET", "/api/dashboard", engineer)).status, 200);

console.log(`Smoke test passed (suggestion from ${detail.suggestion.source}: ${category}, ${priority})`);

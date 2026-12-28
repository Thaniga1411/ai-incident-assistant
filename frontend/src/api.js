const KEY = "incident-session";

export const loadSession = () => JSON.parse(sessionStorage.getItem(KEY) ?? "null");
export const saveSession = (session) =>
  session ? sessionStorage.setItem(KEY, JSON.stringify(session)) : sessionStorage.removeItem(KEY);

export async function api(path, { method = "GET", body, signal } = {}) {
  const token = loadSession()?.token;
  const response = await fetch(`/api${path}`, {
    method,
    signal,
    headers: {
      ...(body && { "Content-Type": "application/json" }),
      ...(token && { Authorization: `Bearer ${token}` }),
    },
    body: body && JSON.stringify(body),
  });
  const data = await response.json().catch(() => null);
  if (response.status === 401 && token) {
    window.dispatchEvent(new Event("session-expired"));
  }
  if (!response.ok) {
    throw new Error(data?.detail ?? "Something went wrong. Please try again.");
  }
  return data;
}


export const time = (value) => new Date(value).toLocaleString("en-IN", { dateStyle: "medium", timeStyle: "short" });
export const label = (value) => (value[0] + value.slice(1).toLowerCase()).replace("_", " ");
export const CATEGORIES = ["ROUTING", "AGENT_LOGIN", "AUDIO_QUALITY", "INTEGRATION", "REPORTING", "OTHER"];
export const PRIORITIES = { P1: "P1 – fix in 4 hours", P2: "P2 – fix in 8 hours", P3: "P3 – fix in 24 hours", P4: "P4 – fix in 72 hours" };

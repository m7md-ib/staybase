// Load test (N1, N2, N4): registers and logs in guests, then lets all of them browse and book at the same time.
// Only for a throwaway database on this computer. See docs/quality/results.md.
// node src/test/load/load-test.mjs http://127.0.0.1:8081 500 45
import { randomBytes } from "node:crypto";
import { Agent, request } from "node:http";

const [base, users = "500", seconds = "45"] = process.argv.slice(2);
if (!/^http:\/\/(127\.0\.0\.1|localhost):\d+$/.test(base ?? "")) throw new Error("Local addresses only");
const password = randomBytes(12).toString("hex");
const run = Date.now() % 1e6;
const agent = new Agent({ keepAlive: true, maxSockets: Number(users) });
const times = {};
const failures = {};
let measuring = false;
const sleep = (ms) => new Promise((done) => setTimeout(done, ms));
const pick = (n) => Math.floor(Math.random() * n);
const day = (n) => new Date(Date.now() + n * 864e5).toISOString().slice(0, 10);

function call(user, name, method, path, form) {
  const started = performance.now();
  const body = form && new URLSearchParams(form).toString();
  return new Promise((done) => {
    const finish = (status, text, location) => {
      if (measuring) {
        (times[name] ??= []).push(performance.now() - started);
        if (status === 0 || status >= 400) failures[`${name} ${status}`] = (failures[`${name} ${status}`] ?? 0) + 1;
      }
      done({ status, text, location });
    };
    const headers = { cookie: user.cookie ?? "" };
    if (body) Object.assign(headers, { "content-type": "application/x-www-form-urlencoded", "content-length": Buffer.byteLength(body) });
    const sent = request(base + path, { method, agent, headers }, (reply) => {
      for (const cookie of reply.headers["set-cookie"] ?? []) if (cookie.startsWith("JSESSIONID")) user.cookie = cookie.split(";")[0];
      let text = "";
      reply.setEncoding("utf8").on("data", (part) => (text += part)).on("end", () => finish(reply.statusCode, text, reply.headers.location ?? ""));
    });
    sent.on("error", () => finish(0, "", ""));
    sent.end(body);
  });
}
const token = (page) => page.text.match(/name="_csrf"[^>]*value="([^"]+)"/)?.[1] ?? "";

async function enter(user) {
  let page = await call(user, "register page", "GET", "/register?lang=en");
  await call(user, "register", "POST", "/register", { _csrf: token(page), fullName: "Load Guest", email: user.email, phone: user.phone, password, confirmation: password });
  page = await call(user, "login page", "GET", "/login");
  const reply = await call(user, "login", "POST", "/login", { _csrf: token(page), username: user.email, password });
  return reply.status === 302 && !reply.location.includes("error");
}

const booked = { paid: 0, taken: 0, other: 0 };
async function visit(user, end) {
  await sleep(pick(3000));
  while (Date.now() < end) {
    const from = 1 + pick(500);
    const stay = `checkIn=${day(from)}&checkOut=${day(from + 1 + pick(3))}&guests=1`;
    await call(user, "home", "GET", "/");
    await sleep(1000 + pick(2000));
    await call(user, "search", "GET", "/search?" + stay);
    await sleep(1000 + pick(2000));
    await call(user, "my bookings", "GET", "/bookings");
    await call(user, "alerts", "GET", "/alerts");
    await sleep(1000 + pick(2000));
    if (pick(4) === 0 && !user.booked) {
      const page = await call(user, "booking page", "GET", "/bookings/new?" + stay);
      const room = page.text.match(/name="roomId"[^>]*value="(\d+)"/)?.[1];
      if (!room) continue;
      const reply = await call(user, "book", "POST", "/bookings/new", { ...Object.fromEntries(new URLSearchParams(stay)), roomId: room, _csrf: token(page) });
      if (!reply.location) {
        booked[reply.status === 200 ? "taken" : "other"]++;
        continue;
      }
      user.booked = true;
      const order = new URL(reply.location, base);
      const card = await call(user, "card page", "GET", order.pathname + order.search);
      const paid = await call(user, "pay", "POST", "/fake-gateway", { ...Object.fromEntries(order.searchParams), card: "4242", _csrf: token(card) });
      booked[paid.location.endsWith("?paid") ? "paid" : "other"]++;
    }
  }
}

const everyone = Array.from({ length: Number(users) }, (_, i) => ({ email: `load-${run}-${i}@example.com`, phone: `+1555${String(run).padStart(6, "0")}${String(i).padStart(4, "0")}` }));
let entered = 0;
const queue = [...everyone];
await Promise.all(Array.from({ length: 12 }, async () => { for (let user; (user = queue.pop()); ) if (await enter(user)) entered++; }));
console.log(`${entered} of ${users} guests logged in`);
measuring = true;
const start = Date.now();
await Promise.all(everyone.map((user) => visit(user, start + seconds * 1000)));
const took = (Date.now() - start) / 1000;
agent.destroy();
const show = (name, list) => {
  list.sort((a, b) => a - b);
  const at = (share) => Math.round(list[Math.min(list.length - 1, Math.floor(list.length * share))]);
  console.log(`${name.padEnd(13)} ${String(list.length).padStart(6)} requests  median ${at(0.5)} ms  95% ${at(0.95)} ms  slowest ${at(1)} ms`);
};
for (const [name, list] of Object.entries(times)) show(name, list);
const all = Object.values(times).flat();
show("ALL", all);
console.log(`${(all.length / took).toFixed(0)} requests per second; within 3 s: ${((all.filter((ms) => ms <= 3000).length / all.length) * 100).toFixed(2)}%`);
console.log("failures", JSON.stringify(failures), "bookings", JSON.stringify(booked));

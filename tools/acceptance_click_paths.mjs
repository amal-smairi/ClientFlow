/** Local-only browser acceptance for the Home, queue and shared-list changes. */
import assert from "node:assert/strict";
import { readFile, writeFile, mkdir } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import { resolve } from "node:path";
import { chromium } from "./rea/node_modules/rea-agents/node_modules/playwright-core/index.mjs";

const root = fileURLToPath(new URL("..", import.meta.url));
const namespace = process.argv[2] || "uniq_test_r_uniq_acceptance";
assert(
  /^uniq_(acceptance|test)[a-z0-9_]{0,20}$/.test(namespace),
  "Use an isolated test namespace.",
);
const fixture = JSON.parse(
  await readFile(
    resolve(root, ".runtime", namespace, "browser-fixture.json"),
    "utf8",
  ),
);
const apiOrigin = "http://127.0.0.1:18080";
const uiOrigin = "http://127.0.0.1:5173";
const evidence = resolve(root, "docs/implementation/evidence");
const privateDir = resolve(root, ".runtime", namespace, "click-path-browser");
await mkdir(privateDir, { recursive: true, mode: 0o700 });
const prefix = "Browser audit " + Date.now();
const checks = [];
const records = [];
const views = [];
const pages = [];
const pageErrors = [];
let token;
let originalPreferences;
let browser;
let page;
let failure;
async function api(method, path, data, allowed = [200, 201, 204]) {
  const response = await fetch(apiOrigin + path, {
    method,
    headers: {
      "Content-Type": "application/json",
      ...(token ? { Authorization: "Bearer " + token } : {}),
    },
    ...(data === undefined ? {} : { body: JSON.stringify(data) }),
  });
  const raw = await response.text();
  assert(
    allowed.includes(response.status),
    method +
      " " +
      path.split("?")[0] +
      " returned " +
      response.status +
      ": " +
      raw.slice(0, 300),
  );
  return raw ? JSON.parse(raw) : null;
}
async function step(name, action) {
  await action();
  checks.push({ name, passed: true });
  console.log("PASS " + name);
}
async function ready() {
  await page.locator("main h1").first().waitFor();
  await page.waitForFunction(() =>
    [...document.querySelectorAll('main [role="status"]')].every(
      (node) => !/Loading|Opening|Refreshing/i.test(node.textContent),
    ),
  );
}
async function go(path) {
  await page.goto(uiOrigin + path);
  await ready();
}
async function create(module, input) {
  const record = await api("POST", "/api/v1/" + module, input);
  records.push({ module, id: record.id });
  return record;
}
async function screenshot(name) {
  await page.screenshot({
    path: resolve(evidence, name + ".png"),
    fullPage: false,
  });
}
try {
  const auth = await api("POST", "/api/auth/login", {
    username: fixture.username,
    password: fixture.password,
  });
  token = auth.token;
  assert.equal(auth.companyId, fixture.companyId);
  originalPreferences = await api("GET", "/api/v1/platform/home-preferences");
  const today = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Kolkata",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(new Date());
  const task = await create("tasks", {
    subject: prefix + " task",
    status: "NOT_STARTED",
    priority: "HIGH",
    assignedTo: auth.id,
    dueDate: today,
  });
  const starts = new Date(Date.now() + 60 * 60 * 1000)
    .toISOString()
    .replace(/\.\d{3}Z$/, "");
  const ends = new Date(Date.now() + 90 * 60 * 1000)
    .toISOString()
    .replace(/\.\d{3}Z$/, "");
  await create("meetings", {
    subject: prefix + " meeting",
    status: "NOT_STARTED",
    assignedTo: auth.id,
    startTime: starts,
    endTime: ends,
  });
  await create("calls", {
    subject: prefix + " call",
    status: "NOT_STARTED",
    assignedTo: auth.id,
    startTime: starts,
    endTime: ends,
  });
  browser = await chromium.launch({
    executablePath:
      process.env.CRM_TEST_CHROME ||
      "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
    headless: true,
  });
  const context = await browser.newContext({
    viewport: { width: 1440, height: 1000 },
  });
  page = await context.newPage();
  page.on("pageerror", (error) => pageErrors.push(error.message));
  await step("Sign in through the CRM form", async () => {
    await page.goto(uiOrigin + "/login");
    await page.getByLabel("Username or email").fill(fixture.username);
    await page.getByLabel("Password", { exact: true }).fill(fixture.password);
    await page.getByRole("button", { name: "Sign in", exact: true }).click();
    await page.waitForURL("**/dashboard");
    await ready();
    assert.equal(await page.title(), "CRM");
  });
  await step("Home shows real personal activity records", async () => {
    await page.getByLabel("Home view").selectOption("CLASSIC");
    await page
      .getByRole("link", { name: task.subject, exact: false })
      .waitFor();
    await page
      .getByRole("link", { name: prefix + " meeting", exact: false })
      .waitFor();
    await page
      .getByRole("link", { name: prefix + " call", exact: false })
      .waitFor();
  });
  await step("Save and reload an ordered personal Home", async () => {
    await page
      .getByRole("button", { name: "Customize My Home", exact: true })
      .click();
    const editor = page.getByRole("dialog", { name: "Customize My Home" });
    await editor
      .getByRole("button", { name: "Move tasks up", exact: true })
      .click();
    await editor
      .getByRole("button", { name: "Remove calls component", exact: true })
      .click();
    await editor
      .getByRole("button", { name: "Save personal layout", exact: true })
      .click();
    await editor.waitFor({ state: "hidden" });
    await page.reload();
    await ready();
    assert.equal(await page.getByLabel("Home view").inputValue(), "PERSONAL");
    const saved = await api("GET", "/api/v1/platform/home-preferences");
    assert.deepEqual(saved.components, [
      "tasks",
      "overview",
      "meetings",
      "deals",
    ]);
    assert.equal(
      await page
        .getByRole("region", { name: "My upcoming calls component" })
        .count(),
      0,
    );
    await screenshot("click-path-home-personal-desktop");
  });
  await step("Expand and refresh a personal Home component", async () => {
    await page
      .getByRole("button", { name: "Expand My open tasks", exact: true })
      .click();
    const dialog = page.getByRole("dialog", {
      name: "My open tasks",
      exact: true,
    });
    await dialog
      .getByRole("link", { name: task.subject, exact: false })
      .waitFor();
    await dialog
      .getByRole("button", { name: "Close dialog", exact: true })
      .click();
    await page
      .getByRole("button", { name: "Refresh My open tasks", exact: true })
      .click();
    await page
      .getByRole("link", { name: task.subject, exact: false })
      .waitFor();
  });
  await step("Hide and restore the desktop menu with persistence", async () => {
    await page.getByRole("button", { name: "Hide menu", exact: true }).click();
    await page.reload();
    await ready();
    await page.getByRole("button", { name: "Show menu", exact: true }).click();
    await page
      .getByRole("navigation", { name: "Main navigation" })
      .getByRole("link", { name: "MCP", exact: true })
      .waitFor();
  });
  await go("/dashboard/workqueue");
  await step("Complete an actual task from Workqueue", async () => {
    const selected = page.getByRole("region", { name: "Selected workqueue" });
    const row = selected.getByRole("row").filter({ hasText: task.subject });
    await row.getByRole("button", { name: "Complete", exact: true }).click();
    await row.waitFor({ state: "hidden" });
    assert.equal(
      (await api("GET", "/api/v1/tasks/" + task.id)).status,
      "COMPLETED",
    );
  });
  await step("Create and customize a private Workqueue", async () => {
    await page
      .getByRole("complementary", { name: "Workqueue navigation" })
      .getByRole("button", { name: "Leads", exact: true })
      .click();
    await ready();
    await page.getByRole("button", { name: "Add queue", exact: true }).click();
    const editor = page.getByRole("dialog", {
      name: "Add a queue",
      exact: true,
    });
    await editor
      .getByLabel("Queue name", { exact: true })
      .fill(prefix + " queue");
    await editor
      .getByRole("button", { name: "Save queue", exact: true })
      .click();
    await editor.waitFor({ state: "hidden" });
    const saved = (await api("GET", "/api/v1/platform/views/leads")).find(
      (view) => view.name.endsWith(prefix + " queue"),
    );
    assert(saved);
    views.push({ module: "leads", id: saved.id });
    await page.reload();
    await ready();
    assert.equal(
      new URL(page.url()).searchParams.get("queue"),
      String(saved.id),
    );
    await page
      .getByRole("region", { name: "Selected workqueue" })
      .getByRole("button", { name: "View settings", exact: true })
      .click();
    const settings = page.getByRole("dialog", {
      name: "View settings",
      exact: true,
    });
    await settings.getByLabel("Compact rows").check();
    await settings.getByLabel("Rows per page").selectOption("20");
    await settings
      .getByRole("button", { name: "Apply settings", exact: true })
      .click();
    await settings.waitFor({ state: "hidden" });
    await page
      .getByRole("button", { name: "Customize queues", exact: true })
      .click();
    await page
      .getByRole("button", { name: "Edit " + prefix + " queue", exact: true })
      .click();
    const customize = page.getByRole("dialog", {
      name: "Customize saved queue",
      exact: true,
    });
    await customize
      .getByLabel("Queue name", { exact: true })
      .fill(prefix + " queue updated");
    await customize
      .getByRole("button", { name: "Save queue", exact: true })
      .click();
    await customize.waitFor({ state: "hidden" });
    const updated = (await api("GET", "/api/v1/platform/views/leads")).find(
      (view) => view.id === saved.id,
    );
    assert.equal(updated.configuration.compact, true);
    assert.equal(updated.configuration.size, 20);
    await ready();
    await page
      .getByRole("region", { name: "Selected workqueue" })
      .getByRole("table")
      .waitFor();
    await screenshot("click-path-workqueue-desktop");
  });
  await step(
    "Save and New persists one record and resets the next form",
    async () => {
      await go("/dashboard/leads/create");
      await page.getByLabel("First name", { exact: false }).fill(prefix);
      await page.getByLabel("Last name", { exact: false }).fill("Keep");
      await page
        .getByRole("button", { name: "Save and New", exact: true })
        .click();
      await page.waitForFunction(
        () =>
          document.querySelector('input[autocomplete="given-name"]')?.value ===
            "" ||
          [...document.querySelectorAll("input")].some(
            (input) => input.id.endsWith("firstName") && input.value === "",
          ),
      );
      assert(new URL(page.url()).pathname.endsWith("/leads/create"));
      assert.equal(
        await page.getByLabel("First name", { exact: false }).inputValue(),
        "",
      );
      const list = await api(
        "GET",
        "/api/v1/leads?search=" + encodeURIComponent(prefix),
      );
      const keep = list.content.find((row) => row.lastName === "Keep");
      assert(keep);
      records.push({ module: "leads", id: keep.id });
      await page.getByLabel("First name", { exact: false }).fill(prefix);
      await page
        .getByLabel("Last name", { exact: false })
        .fill("Delete selected");
      await page
        .getByRole("button", { name: "Save record", exact: true })
        .click();
      await page.waitForURL(/\/dashboard\/leads\/\d+$/);
      const removeId = Number(new URL(page.url()).pathname.split("/").at(-1));
      records.push({ module: "leads", id: removeId });
      await go("/dashboard/leads?search=" + encodeURIComponent(prefix));
      await page
        .locator("main")
        .locator(
          'a[href="/dashboard/leads/' +
            keep.id +
            '"],a[href^="/dashboard/leads/' +
            keep.id +
            '?"]',
        )
        .first()
        .click();
      await page.getByRole("link", { name: "All Leads", exact: true }).click();
      await page
        .getByRole("checkbox", {
          name: "Select " + prefix + " Delete selected",
          exact: true,
        })
        .check();
      await page
        .getByRole("button", { name: "Delete selected", exact: true })
        .click();
      await page
        .getByRole("dialog", { name: "Delete records", exact: true })
        .getByRole("button", { name: "Delete 1 record(s)", exact: true })
        .click();
      await page
        .getByRole("dialog", { name: "Delete records", exact: true })
        .waitFor({ state: "hidden" });
      assert.equal((await api("GET", "/api/v1/leads/" + keep.id)).id, keep.id);
      await api("GET", "/api/v1/leads/" + removeId, undefined, [404]);
    },
  );
  await step(
    "Shared typed filters and saved views survive refresh",
    async () => {
      await go("/dashboard/leads");
      await page.getByRole("button", { name: /^Filters/ }).click();
      await page
        .getByLabel("Filter field 1", { exact: true })
        .selectOption("firstName");
      await page
        .getByLabel("Filter operator 1", { exact: true })
        .selectOption("EQ");
      await page.getByLabel("Filter value 1", { exact: true }).fill(prefix);
      await page
        .getByRole("button", { name: "Apply filters", exact: true })
        .click();
      await ready();
      await page.getByLabel("Records per page").selectOption("10");
      await ready();
      await page
        .getByRole("button", { name: "Save view", exact: true })
        .click();
      const dialog = page.getByRole("dialog", { name: "Save current view" });
      await dialog.getByLabel("View name").fill(prefix + " filtered");
      await dialog
        .getByRole("button", { name: "Save view", exact: true })
        .click();
      await dialog.waitFor({ state: "hidden" });
      const saved = (await api("GET", "/api/v1/platform/views/leads")).find(
        (view) => view.name === prefix + " filtered",
      );
      assert(saved);
      views.push({ module: "leads", id: saved.id });
      await page.reload();
      await ready();
      assert.equal(
        await page.getByLabel("Saved views").inputValue(),
        String(saved.id),
      );
      assert.equal(
        await page.getByLabel("Records per page").inputValue(),
        "10",
      );
      assert.equal(
        saved.configuration.filter.conditions?.[0]?.value ??
          saved.configuration.filter.value,
        prefix,
      );
      await screenshot("click-path-leads-filters-desktop");
    },
  );
  await step(
    "Unsaved changes can be kept or explicitly discarded",
    async () => {
      await go("/dashboard/leads/create");
      await page
        .getByLabel("First name", { exact: false })
        .fill(prefix + " unsaved");
      const skip = page.getByRole("link", {
        name: "Skip to main content",
        exact: true,
      });
      await skip.focus();
      await skip.click();
      assert.equal(
        await page
          .getByRole("dialog", {
            name: "Discard unsaved changes?",
            exact: true,
          })
          .count(),
        0,
      );
      assert.equal(
        await page.getByLabel("First name", { exact: false }).inputValue(),
        prefix + " unsaved",
      );
      await page.getByRole("link", { name: "Cancel", exact: true }).click();
      const dialog = page.getByRole("dialog", {
        name: "Discard unsaved changes?",
        exact: true,
      });
      await dialog
        .getByRole("button", { name: "Keep editing", exact: true })
        .click();
      assert.equal(
        await page.getByLabel("First name", { exact: false }).inputValue(),
        prefix + " unsaved",
      );
      await page
        .getByRole("navigation", { name: "Main navigation" })
        .getByRole("link", { name: "Home", exact: true })
        .click();
      await dialog
        .getByRole("button", { name: "Discard changes", exact: true })
        .click();
      await page.waitForURL("**/dashboard");
      await ready();
      assert.equal(
        (
          await api(
            "GET",
            "/api/v1/leads?search=" + encodeURIComponent(prefix + " unsaved"),
          )
        ).totalElements,
        0,
      );
    },
  );
  await step(
    "Every visible sidebar destination opens with its controls inventoried",
    async () => {
      await go("/dashboard");
      const links = await page
        .getByRole("navigation", { name: "Main navigation" })
        .getByRole("link")
        .evaluateAll((nodes) =>
          nodes.map((node) => ({
            path: node.getAttribute("href"),
            label: node.innerText.trim(),
          })),
        );
      for (const link of links) {
        if (!link.path?.startsWith("/dashboard")) continue;
        await go(link.path);
        const main = page.locator("main");
        const body = await main.innerText();
        pages.push({
          label: link.label,
          path: link.path,
          finalPath: new URL(page.url()).pathname,
          headings: await main.locator("h1,h2").allTextContents(),
          buttons: await main.getByRole("button").allTextContents(),
          alerts: await main.getByRole("alert").allTextContents(),
          planned:
            /Planned capability|CONFIGURATION_ONLY|Configuration only/.test(
              body,
            ),
        });
      }
    },
  );
  await step("Mobile and tablet navigation remains usable", async () => {
    await page.setViewportSize({ width: 390, height: 844 });
    await go("/dashboard/workqueue");
    await page
      .getByRole("button", { name: "Open navigation", exact: true })
      .click();
    const drawer = page.getByRole("dialog", { name: "CRM navigation" });
    await drawer
      .getByRole("textbox", { name: "Search modules" })
      .fill("Contacts");
    await drawer.getByRole("link", { name: "Contacts", exact: true }).click();
    await drawer.waitFor({ state: "hidden" });
    await ready();
    await screenshot("click-path-contacts-mobile");
    await page.setViewportSize({ width: 820, height: 1180 });
    await go("/dashboard");
    await screenshot("click-path-home-tablet");
  });
  assert.deepEqual(pageErrors, [], "The application emitted browser errors.");
} catch (error) {
  failure = error;
  if (page)
    await page
      .screenshot({ path: resolve(privateDir, "failure.png"), fullPage: true })
      .catch(() => {});
} finally {
  for (const view of views.reverse())
    await api(
      "DELETE",
      "/api/v1/platform/views/" + view.module + "/" + view.id,
      undefined,
      [200, 204, 404],
    ).catch((error) => {
      failure ||= error;
    });
  for (const record of records.reverse())
    await api(
      "DELETE",
      "/api/v1/" + record.module + "/" + record.id,
      undefined,
      [200, 204, 404],
    ).catch((error) => {
      failure ||= error;
    });
  if (originalPreferences) {
    const current = await api("GET", "/api/v1/platform/home-preferences");
    await api("PUT", "/api/v1/platform/home-preferences", {
      ...originalPreferences,
      version: current.version,
    }).catch((error) => {
      failure ||= error;
    });
  }
  if (browser) await browser.close();
  const result = {
    checkedAt: new Date().toISOString(),
    checks,
    pages,
    pageErrors,
    temporaryRecordsRemoved: records.length,
    temporaryViewsRemoved: views.length,
    originalPreferencesRestored: Boolean(originalPreferences),
    result: failure ? "failed" : "passed",
    ...(failure ? { failure: failure.message } : {}),
  };
  await writeFile(
    resolve(evidence, "click-path-browser-acceptance.json"),
    JSON.stringify(result, null, 2) + "\n",
  );
  console.log(
    JSON.stringify({
      checks: checks.length,
      sidebarPages: pages.length,
      result: result.result,
    }),
  );
}
if (failure) throw failure;

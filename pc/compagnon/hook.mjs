// Traduit un événement de hook (Antigravity, Claude Code…) en ligne pour le relais local Bercail.
// Exécuté par Node.js (déjà présent sur le poste) : zéro lancement d'exécutable à chaque hook.
// Si le relais n'est pas lancé, tente un démarrage unique et détaché (avec délai de 5 min entre essais).
import { spawn } from "node:child_process";
import crypto from "node:crypto";
import fs from "node:fs";
import net from "node:net";
import os from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";

const BASE_DIR = path.dirname(fileURLToPath(import.meta.url));
const UNKNOWN_FILE = "compagnon.inconnus.txt";
const TRACE_FLAG_FILE = "compagnon.trace";
const TRACE_FILE = "compagnon.trace.txt";
const RELAY_COOLDOWN_FILE = "compagnon.relais.ts";
const RELAY_COOLDOWN_MS = 5 * 60 * 1000;
const MAX_LOG_BYTES = 64 * 1024;
const PIPE_TIMEOUT_MS = 350;

const FAILURE_REASONS = new Set([
  "ERROR",
  "MAX_INVOCATIONS",
  "MAX_FORCED_INVOCATIONS",
  "MAX_TOKEN_BUDGET_EXCEEDED",
]);

const WAITING_NOTIFICATIONS = new Set([
  "elicitation_dialog",
  "elicitation_url_dialog",
]);

function nonEmpty(value) {
  return typeof value === "string" && value.trim().length > 0 ? value : null;
}

function idOf(session) {
  return crypto.createHash("sha256").update(session, "utf8").digest("hex").slice(0, 8);
}

function folderName(p) {
  const trimmed = p.replace(/[\\/]+$/, "");
  const idx = Math.max(trimmed.lastIndexOf("\\"), trimmed.lastIndexOf("/"));
  return idx >= 0 ? trimmed.slice(idx + 1) : trimmed;
}

function folderOrDefault(p, fallback) {
  if (!p) return fallback;
  const folder = folderName(p);
  return folder ? folder : fallback;
}

function firstString(list) {
  if (!Array.isArray(list)) return null;
  for (const item of list) {
    if (typeof item === "string" && item.trim().length > 0) return item;
  }
  return null;
}

function cleanTab(value) {
  return value.replace(/[\t\r\n]/g, " ");
}

function dashIfEmpty(value) {
  return typeof value === "string" && value.trim().length > 0 ? cleanTab(value) : "-";
}

function hashOrDash(value) {
  return typeof value === "string" && value.trim().length > 0 ? idOf(value) : "-";
}

function isAntigravitySubagent(obj) {
  if (nonEmpty(obj.parentConversationId) !== null) return true;
  const conv = nonEmpty(obj.conversationId);
  const root = nonEmpty(obj.rootConversationId);
  return root !== null && conv !== null && root !== conv;
}

function antigravityStopState(obj) {
  if (isAntigravitySubagent(obj)) return null;
  const reason = typeof obj.terminationReason === "string" ? obj.terminationReason : null;
  if (typeof obj.error === "string" && obj.error.length > 0) return "fail";
  if (reason !== null && FAILURE_REASONS.has(reason)) return "fail";
  if (reason === "USER_CANCELED") return "done";
  if (obj.fullyIdle === false) return "work";
  return "done";
}

const ANTIGRAVITY = {
  agent: "antigravity",
  recognizes: (obj) => Object.hasOwn(obj, "hookEventName") || Object.hasOwn(obj, "conversationId"),
  eventName: (obj) => (typeof obj.hookEventName === "string" ? obj.hookEventName : null),
  sessionId: (obj) => nonEmpty(obj.rootConversationId) ?? nonEmpty(obj.conversationId),
  folder: (obj) => nonEmpty(obj.cwd) ?? firstString(obj.workspacePaths),
  isSubagent: isAntigravitySubagent,
  events: {
    PreInvocation: () => "work",
    PreToolUse: (obj) => (obj?.toolCall?.name === "ask_question" ? "wait" : "work"),
    PostToolUse: (obj) => (obj?.toolCall?.name === "ask_question" ? "work" : null),
    Stop: antigravityStopState,
    SessionStart: () => null,
    PostInvocation: () => null,
  },
};

const CLAUDE = {
  agent: "claude",
  recognizes: (obj) => Object.hasOwn(obj, "hook_event_name") || Object.hasOwn(obj, "session_id"),
  eventName: (obj) => (typeof obj.hook_event_name === "string" ? obj.hook_event_name : null),
  sessionId: (obj) => nonEmpty(obj.session_id),
  folder: (obj) => nonEmpty(obj.cwd),
  isSubagent: () => false,
  events: {
    UserPromptSubmit: () => "work",
    PreToolUse: (obj) => (obj.tool_name === "AskUserQuestion" ? "wait" : "work"),
    PostToolUse: () => "work",
    PostToolUseFailure: () => "work",
    PermissionRequest: () => "wait",
    Notification: (obj) => (WAITING_NOTIFICATIONS.has(obj.notification_type) ? "wait" : null),
    Stop: () => "done",
    StopFailure: () => "fail",
    Interrupt: () => "done",
    SessionEnd: () => "off",
    SessionStart: () => null,
    SubagentStart: () => null,
    SubagentStop: () => null,
  },
};

const ADAPTERS = [ANTIGRAVITY, CLAUDE];

function describeForTrace(obj, adapter, eventName, message) {
  const convRaw = typeof obj.conversationId === "string"
    ? obj.conversationId
    : typeof obj.session_id === "string"
      ? obj.session_id
      : null;
  const tool = typeof obj?.toolCall?.name === "string"
    ? obj.toolCall.name
    : typeof obj.tool_name === "string"
      ? obj.tool_name
      : null;
  const reason = typeof obj.terminationReason === "string"
    ? obj.terminationReason
    : typeof obj.notification_type === "string"
      ? obj.notification_type
      : null;
  const idle = typeof obj.fullyIdle === "boolean" ? String(obj.fullyIdle) : "-";
  const cont = typeof obj.continuationActive === "boolean" ? String(obj.continuationActive) : "-";
  const err = typeof obj.error === "string" && obj.error.length > 0 ? "1" : "0";
  const cwd = typeof obj.cwd === "string" && obj.cwd.trim().length > 0 ? "1" : "0";
  const ws = Array.isArray(obj.workspacePaths) ? String(obj.workspacePaths.length) : "0";
  const keys = Object.keys(obj).sort().join(",");
  const sub = adapter && adapter.isSubagent(obj) ? "1" : "0";

  return [
    `agent=${adapter ? adapter.agent : "?"}`,
    `event=${dashIfEmpty(eventName)}`,
    `conv=${hashOrDash(convRaw)}`,
    `root=${hashOrDash(obj.rootConversationId)}`,
    `parent=${hashOrDash(obj.parentConversationId)}`,
    `agentId=${hashOrDash(obj.agent_id)}`,
    `sub=${sub}`,
    `tool=${dashIfEmpty(tool)}`,
    `reason=${dashIfEmpty(reason)}`,
    `idle=${idle}`,
    `cont=${cont}`,
    `err=${err}`,
    `cwd=${cwd}`,
    `ws=${ws}`,
    `folder=${message ? message.name : "-"}`,
    `out=${message ? message.state : "null"}`,
    `keys=${keys}`,
  ].join("\t");
}

function report(callback, line) {
  if (typeof callback === "function") {
    callback(line.replace(/[\r\n]/g, " "));
  }
}

export function translate(jsonText, unknown, trace) {
  if (typeof jsonText !== "string" || jsonText.trim().length === 0) return null;
  let obj;
  try {
    obj = JSON.parse(jsonText);
  } catch {
    report(unknown, "?\tJSON illisible");
    if (trace) report(trace, "agent=?\tevent=?\tparse=error");
    return null;
  }
  if (!obj || typeof obj !== "object" || Array.isArray(obj)) {
    report(unknown, "?\tJSON illisible");
    if (trace) report(trace, "agent=?\tevent=?\tparse=error");
    return null;
  }

  const adapter = ADAPTERS.find((a) => a.recognizes(obj));
  if (!adapter) {
    const keys = Object.keys(obj).sort().join(",");
    report(unknown, `?\tclés : ${keys}`);
    if (trace) report(trace, describeForTrace(obj, null, null, null));
    return null;
  }

  const eventName = adapter.eventName(obj);
  if (!eventName || !Object.hasOwn(adapter.events, eventName)) {
    report(unknown, `${adapter.agent}\t${eventName || "(sans nom)"}`);
    if (trace) report(trace, describeForTrace(obj, adapter, eventName, null));
    return null;
  }

  const state = adapter.events[eventName](obj);
  if (state === null) {
    if (trace) report(trace, describeForTrace(obj, adapter, eventName, null));
    return null;
  }

  const sessionId = adapter.sessionId(obj) ?? adapter.agent;
  const name = folderOrDefault(adapter.folder(obj), adapter.agent);
  const isSubagent = adapter.isSubagent(obj) && state === "work";
  const message = { id: idOf(sessionId), name, state, isSubagent };
  if (trace) report(trace, describeForTrace(obj, adapter, eventName, message));
  return message;
}

export function toPipeLine(message) {
  const line = `${message.id}\t${cleanTab(message.name)}\t${message.state}`;
  return message.isSubagent ? `${line}\tsub` : line;
}

function nowStamp() {
  const d = new Date();
  const pad = (n, len = 2) => String(n).padStart(len, "0");
  return (
    `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ` +
    `${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}.${pad(d.getMilliseconds(), 3)}`
  );
}

function appendLog(fileName, line) {
  try {
    const file = path.join(BASE_DIR, fileName);
    if (fs.existsSync(file) && fs.statSync(file).size > MAX_LOG_BYTES) {
      fs.unlinkSync(file);
    }
    fs.appendFileSync(file, `${nowStamp()}\t${line}\r\n`, "utf8");
  } catch {
    // Le journal ne doit jamais faire échouer un hook.
  }
}

function traceEnabled() {
  try {
    return fs.existsSync(path.join(BASE_DIR, TRACE_FLAG_FILE));
  } catch {
    return false;
  }
}

function pipePath() {
  const user = os.userInfo().username;
  return `\\\\.\\pipe\\bercail-compagnon-${user}`;
}

export function canAttemptRelayStart(lastAttemptMs, nowMs) {
  return lastAttemptMs === null || (nowMs - lastAttemptMs) >= RELAY_COOLDOWN_MS;
}

function readLastRelayAttempt() {
  try {
    const file = path.join(BASE_DIR, RELAY_COOLDOWN_FILE);
    if (!fs.existsSync(file)) return null;
    const value = Number.parseInt(fs.readFileSync(file, "utf8").trim(), 10);
    return Number.isFinite(value) ? value : null;
  } catch {
    return null;
  }
}

function tryStartRelayOnce(nowMs = Date.now()) {
  try {
    const exePath = path.join(BASE_DIR, "envoyer.exe");
    if (!fs.existsSync(exePath)) return false;
    if (!canAttemptRelayStart(readLastRelayAttempt(), nowMs)) return false;
    fs.writeFileSync(path.join(BASE_DIR, RELAY_COOLDOWN_FILE), String(nowMs), "utf8");
    const child = spawn(exePath, ["relais"], {
      cwd: BASE_DIR,
      detached: true,
      stdio: "ignore",
      windowsHide: true,
    });
    child.on("error", () => {});
    child.unref();
    return true;
  } catch {
    return false;
  }
}

function trySendOnce(line) {
  return new Promise((resolve) => {
    let settled = false;
    const finish = (status) => {
      if (settled) return;
      settled = true;
      resolve(status);
    };
    let socket;
    const timer = setTimeout(() => {
      if (socket) socket.destroy();
      finish("err");
    }, PIPE_TIMEOUT_MS);
    try {
      socket = net.createConnection(pipePath());
      socket.on("connect", () => {
        socket.end(`${line}\n`, "utf8", () => {
          clearTimeout(timer);
          finish("ok");
        });
      });
      socket.on("error", (err) => {
        clearTimeout(timer);
        finish(err && err.code === "ENOENT" ? "enoent" : "err");
      });
    } catch {
      clearTimeout(timer);
      finish("err");
    }
  });
}

function delay(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

async function sendToRelay(line) {
  const first = await trySendOnce(line);
  if (first === "ok") return;
  if (first !== "enoent" || !tryStartRelayOnce()) return;
  for (let i = 0; i < 6; i++) {
    await delay(80);
    if ((await trySendOnce(line)) === "ok") return;
  }
}

function readStdin() {
  return new Promise((resolve) => {
    const chunks = [];
    process.stdin.on("data", (chunk) => chunks.push(chunk));
    process.stdin.on("end", () => resolve(Buffer.concat(chunks).toString("utf8")));
    process.stdin.on("error", () => resolve(""));
  });
}

function runTests() {
  let failures = 0;
  const check = (name, actual, expected) => {
    if (actual === expected) {
      console.log(`ok   ${name}`);
      return;
    }
    failures++;
    console.log(`ÉCHEC ${name}\n     attendu : ${expected}\n     obtenu  : ${actual}`);
  };

  check("idOf reprend les 8 premiers caractères hex du SHA-256", idOf("abc"), "ba7816bf");
  check("folderName extrait le dernier segment", folderName("C:\\projets\\Bercail-launcher\\"), "Bercail-launcher");

  const agWork = translate(
    JSON.stringify({ hookEventName: "PreInvocation", conversationId: "conv-1", cwd: "C:\\projets\\Bercail-launcher" }),
  );
  check("Antigravity PreInvocation donne work et le dossier", `${agWork.id} ${agWork.name} ${agWork.state}`, `${idOf("conv-1")} Bercail-launcher work`);
  check("Antigravity ask_question donne wait", translate(JSON.stringify({ hookEventName: "PreToolUse", conversationId: "conv-1", toolCall: { name: "ask_question" } })).state, "wait");
  check("Antigravity autre outil donne work", translate(JSON.stringify({ hookEventName: "PreToolUse", conversationId: "conv-1", toolCall: { name: "run_command" } })).state, "work");
  check("Antigravity après ask_question repasse à work", translate(JSON.stringify({ hookEventName: "PostToolUse", conversationId: "conv-1", toolCall: { name: "ask_question" } })).state, "work");
  check("Antigravity après outil ordinaire est ignoré", String(translate(JSON.stringify({ hookEventName: "PostToolUse", conversationId: "conv-1", toolCall: { name: "run_command" } })) === null), "true");
  check("Antigravity Stop normal donne done et lit workspacePaths", translate(JSON.stringify({ hookEventName: "Stop", conversationId: "conv-1", workspacePaths: ["C:\\ws\\mon-app"], terminationReason: "NO_TOOL_CALL" })).name, "mon-app");
  check("Antigravity Stop avec fullyIdle=false reste work", translate(JSON.stringify({ hookEventName: "Stop", conversationId: "conv-1", rootConversationId: "conv-1", terminationReason: "NO_TOOL_CALL", fullyIdle: false })).state, "work");
  check("Antigravity Stop annulé avec fullyIdle=false donne done", translate(JSON.stringify({ hookEventName: "Stop", conversationId: "conv-1", rootConversationId: "conv-1", terminationReason: "USER_CANCELED", fullyIdle: false })).state, "done");
  check("Antigravity Stop en erreur donne fail", translate(JSON.stringify({ hookEventName: "Stop", conversationId: "conv-1", terminationReason: "ERROR", error: "boom" })).state, "fail");

  const agChild = translate(
    JSON.stringify({ hookEventName: "PreInvocation", conversationId: "enfant-7", rootConversationId: "conv-1", cwd: "C:\\ws\\mon-app" }),
  );
  check("Antigravity sous-agent pointe sur root avec suffixe sub", `${agChild.id} ${agChild.state} ${agChild.isSubagent} ${toPipeLine(agChild).endsWith("\tsub")}`, `${idOf("conv-1")} work true true`);
  check("Antigravity Stop d'un sous-agent est ignoré", String(translate(JSON.stringify({ hookEventName: "Stop", conversationId: "enfant-7", rootConversationId: "conv-1", terminationReason: "NO_TOOL_CALL", fullyIdle: true })) === null), "true");
  check("Antigravity Stop d'un sous-agent en erreur est ignoré", String(translate(JSON.stringify({ hookEventName: "Stop", conversationId: "enfant-7", rootConversationId: "conv-1", terminationReason: "ERROR", error: "boom" })) === null), "true");

  check("Claude UserPromptSubmit donne work", translate(JSON.stringify({ hook_event_name: "UserPromptSubmit", session_id: "s1", cwd: "D:\\code\\bercail" })).state, "work");
  check("Claude AskUserQuestion donne wait", translate(JSON.stringify({ hook_event_name: "PreToolUse", session_id: "s1", tool_name: "AskUserQuestion" })).state, "wait");
  check("Claude PermissionRequest donne wait", translate(JSON.stringify({ hook_event_name: "PermissionRequest", session_id: "s1" })).state, "wait");
  check("Claude Notification elicitation donne wait", translate(JSON.stringify({ hook_event_name: "Notification", session_id: "s1", notification_type: "elicitation_dialog" })).state, "wait");
  check("Claude Notification idle_prompt ignorée", String(translate(JSON.stringify({ hook_event_name: "Notification", session_id: "s1", notification_type: "idle_prompt" })) === null), "true");
  check("Claude PostToolUse donne work", translate(JSON.stringify({ hook_event_name: "PostToolUse", session_id: "s1", tool_name: "Bash" })).state, "work");
  check("Claude PostToolUseFailure donne work", translate(JSON.stringify({ hook_event_name: "PostToolUseFailure", session_id: "s1", tool_name: "Bash" })).state, "work");
  check("Claude Interrupt donne done", translate(JSON.stringify({ hook_event_name: "Interrupt", session_id: "s1" })).state, "done");
  check("Claude Stop donne done", translate(JSON.stringify({ hook_event_name: "Stop", session_id: "s1" })).state, "done");
  check("Claude StopFailure donne fail", translate(JSON.stringify({ hook_event_name: "StopFailure", session_id: "s1" })).state, "fail");
  check("Claude SessionEnd donne off", translate(JSON.stringify({ hook_event_name: "SessionEnd", session_id: "s1" })).state, "off");

  const unknown = [];
  const resUnknown = translate(JSON.stringify({ hook_event_name: "BrandNewEvent", session_id: "s1", prompt: "secret" }), (l) => unknown.push(l));
  check("événement inconnu journalisé sans valeur", `${resUnknown === null} ${unknown.join("|")}`, "true claude\tBrandNewEvent");

  const unknownTool = [];
  translate(JSON.stringify({ event: "start", thread: "secret", dir: "C:\\x" }), (l) => unknownTool.push(l));
  check("outil inconnu : clés seules", unknownTool.join("|"), "?\tclés : dir,event,thread");

  const trace = [];
  translate(
    JSON.stringify({ hookEventName: "Stop", conversationId: "enfant-7", rootConversationId: "conv-1", cwd: "C:\\secret-path\\proj", lastUserInput: "TOP_SECRET", terminationReason: "NO_TOOL_CALL", fullyIdle: false }),
    null,
    (l) => trace.push(l),
  );
  const t = trace[0] ?? "";
  check(
    "trace contient métadonnées sans valeur sensible ni chemin",
    String(t.includes("event=Stop") && t.includes("sub=1") && t.includes("idle=false") && t.includes("keys=") && !t.includes("TOP_SECRET") && !t.includes("secret-path")),
    "true",
  );

  const t0 = 1_700_000_000_000;
  check("canAttemptRelayStart autorise le tout premier démarrage", String(canAttemptRelayStart(null, t0)), "true");
  check("canAttemptRelayStart bloque avant 5 min", String(canAttemptRelayStart(t0, t0 + 299_999)), "false");
  check("canAttemptRelayStart autorise après 5 min", String(canAttemptRelayStart(t0, t0 + 300_000)), "true");

  console.log(failures === 0 ? "Tous les tests hook.mjs passent." : `${failures} test(s) hook.mjs en échec.`);
  return failures === 0 ? 0 : 1;
}

async function main() {
  if (process.argv[2] === "--test") {
    process.exitCode = runTests();
    return;
  }
  try {
    const input = await readStdin();
    const trace = traceEnabled() ? (line) => appendLog(TRACE_FILE, line) : null;
    const message = translate(input, (line) => appendLog(UNKNOWN_FILE, line), trace);
    if (message) {
      await sendToRelay(toPipeLine(message));
    }
  } catch {
    // Un hook ne doit jamais bloquer ou faire échouer l'agent.
  }
  process.stdout.write("{}\n");
}

const isEntrypoint = process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url);
if (isEntrypoint) {
  main();
}

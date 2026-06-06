import type { CurrentUser } from "../types/auth";

type TelegramStartParamSource = "query-startapp" | "query-tgWebAppStartParam" | "initData" | "unsafe";

export type TelegramStartParam =
  | { raw: string; source: TelegramStartParamSource; kind: "lead"; value: string; route: string }
  | { raw: string; source: TelegramStartParamSource; kind: "reminder"; value: string; route: string }
  | { raw: string; source: TelegramStartParamSource; kind: "repair-status"; value: string; route: string }
  | { raw: string; source: TelegramStartParamSource; kind: "telegram-invite"; value: string; route: string }
  | { raw: string; source: TelegramStartParamSource; kind: "dashboard"; value: null; route: string }
  | { raw: string; source: TelegramStartParamSource; kind: "leads"; value: null; route: string }
  | { raw: string; source: TelegramStartParamSource; kind: "reminders"; value: null; route: string }
  | { raw: string; source: TelegramStartParamSource; kind: "unknown"; value: null; route: null };

type ExtractedTelegramStartParam = {
  raw: string;
  source: TelegramStartParamSource;
} | null;

export function extractTelegramStartParam(initData?: string | null, unsafeStartParam?: string | null): ExtractedTelegramStartParam {
  const fromStartAppQuery = readTelegramRawStartAppQueryParam();
  if (fromStartAppQuery) {
    return {
      raw: fromStartAppQuery,
      source: "query-startapp"
    };
  }

  const fromTelegramQuery = readTelegramWebAppStartParamQueryParam();
  if (fromTelegramQuery) {
    return {
      raw: fromTelegramQuery,
      source: "query-tgWebAppStartParam"
    };
  }

  const fromInitData = readTelegramInitDataStartParam(initData);
  if (fromInitData) {
    return {
      raw: fromInitData,
      source: "initData"
    };
  }

  const fallback = unsafeStartParam?.trim();
  if (fallback) {
    return {
      raw: fallback,
      source: "unsafe"
    };
  }

  return null;
}

export function parseTelegramStartParam(startParam?: ExtractedTelegramStartParam): TelegramStartParam | null {
  const raw = startParam?.raw?.trim();
  if (!raw) {
    return null;
  }
  const source = startParam?.source ?? "unsafe";

  const leadId = parseEntityId(raw, "lead_");
  if (leadId) {
    return { raw, source, kind: "lead", value: leadId, route: `/leads/${leadId}` };
  }

  const reminderId = parseEntityId(raw, "reminder_");
  if (reminderId) {
    return { raw, source, kind: "reminder", value: reminderId, route: `/reminders?highlight=${reminderId}` };
  }

  const repairToken = parseRepairToken(raw);
  if (repairToken) {
    return { raw, source, kind: "repair-status", value: repairToken, route: `/repair-status/${encodeURIComponent(repairToken)}` };
  }

  const inviteToken = parseInviteToken(raw);
  if (inviteToken) {
    return { raw, source, kind: "telegram-invite", value: inviteToken, route: "/profile" };
  }

  if (raw === "dashboard") {
    return { raw, source, kind: "dashboard", value: null, route: "/dashboard" };
  }

  if (raw === "leads") {
    return { raw, source, kind: "leads", value: null, route: "/leads" };
  }

  if (raw === "reminders") {
    return { raw, source, kind: "reminders", value: null, route: "/reminders" };
  }

  return { raw, source, kind: "unknown", value: null, route: null };
}

export function resolveTelegramDeepLinkRoute(startParam: TelegramStartParam | null, role?: CurrentUser["role"] | null) {
  if (startParam?.route) {
    return startParam.route;
  }

  return defaultTelegramRoute(role);
}

export function defaultTelegramRoute(role?: CurrentUser["role"] | null) {
  return role === "TECHNICIAN" ? "/leads" : "/dashboard";
}

export function isTechnicianForbiddenRoute(route: string) {
  const pathname = route.split("?")[0];
  return pathname === "/dashboard" || pathname.startsWith("/clients") || pathname.startsWith("/activities") || pathname.startsWith("/team");
}

export function readTelegramInitDataStartParam(initData?: string | null) {
  if (!initData) {
    return null;
  }

  try {
    return new URLSearchParams(initData).get("start_param")?.trim() || null;
  } catch {
    return null;
  }
}

export function readTelegramRawStartAppQueryParam() {
  if (typeof window === "undefined") {
    return null;
  }

  try {
    return new URLSearchParams(window.location.search).get("startapp")?.trim() || null;
  } catch {
    return null;
  }
}

export function readTelegramWebAppStartParamQueryParam() {
  if (typeof window === "undefined") {
    return null;
  }

  try {
    return new URLSearchParams(window.location.search).get("tgWebAppStartParam")?.trim() || null;
  } catch {
    return null;
  }
}

function parseEntityId(raw: string, prefix: string) {
  if (!raw.startsWith(prefix)) {
    return null;
  }

  const value = raw.slice(prefix.length);
  return /^[1-9]\d*$/.test(value) ? value : null;
}

function parseRepairToken(raw: string) {
  if (!raw.startsWith("repair_")) {
    return null;
  }

  const value = raw.slice("repair_".length);
  return /^[A-Za-z0-9_-]{1,128}$/.test(value) ? value : null;
}

function parseInviteToken(raw: string) {
  if (!raw.startsWith("link_")) {
    return null;
  }

  const value = raw.slice("link_".length);
  return /^[A-Za-z0-9_-]{16,128}$/.test(value) ? value : null;
}

import { useEffect, useRef, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { activitiesApi } from "../../shared/api/activities";
import { ApiError } from "../../shared/api/client";
import { clientsApi } from "../../shared/api/clients";
import { leadsApi } from "../../shared/api/leads";
import { usersApi } from "../../shared/api/users";
import { EmptyState } from "../../shared/components/EmptyState";
import { SearchableSelect } from "../../shared/components/SearchableSelect";
import { Spinner } from "../../shared/components/Spinner";
import { formatDisplayDate, getActivityMessage, getActivityTypeLabel, getStatusLabel } from "../../shared/i18n/display";
import { useLanguage } from "../../shared/i18n/LanguageContext";
import type { Activity, ActivityPage, ActivityType } from "../../shared/types/activity";
import type { Client } from "../../shared/types/client";
import type { Lead } from "../../shared/types/lead";
import type { TeamUser } from "../../shared/types/user";

const pageSize = 10;
const defaultActivitySort = "createdAt,desc";

const activityTypes: ActivityType[] = [
  "LEAD_CREATED",
  "LEAD_UPDATED",
  "LEAD_STATUS_CHANGED",
  "LEAD_DELETED",
  "NOTE_CREATED",
  "NOTE_UPDATED",
  "NOTE_DELETED",
  "CLIENT_CREATED",
  "CLIENT_UPDATED",
  "CLIENT_DELETED",
  "CLIENT_ARCHIVED",
  "CLIENT_RESTORED",
  "REMINDER_CREATED",
  "REMINDER_UPDATED",
  "REMINDER_COMPLETED",
  "REMINDER_CANCELLED",
  "REMINDER_REOPENED",
  "REMINDER_DELETED",
  "REMINDER_NOTIFICATION_SENT",
  "REMINDER_NOTIFICATION_FAILED",
  "ATTACHMENT_UPLOADED",
  "ATTACHMENT_DELETED",
  "DEVICE_CREATED",
  "DEVICE_UPDATED",
  "DEVICE_DELETED",
  "REPAIR_EVENT_ADDED"
];

const activitySortOptions = [
  { value: "createdAt,desc", labelKey: "common.sortNewestFirst" },
  { value: "createdAt,asc", labelKey: "common.sortOldestFirst" }
] as const;

// ── Localized chip labels ─────────────────────────────────
const activityChipLabels = {
  en: {
    note: "Note", from: "From", to: "To", phone: "Phone",
    clientPhone: "Client phone", file: "File", fileType: "Type",
    size: "Size", due: "Due",
    lead: (id: number) => `Lead #${id}`,
    client: (id: number) => `Client #${id}`,
    reminder: (id: number) => `Reminder #${id}`,
    user: (id: number) => `User #${id}`
  },
  ru: {
    note: "Заметка", from: "С", to: "До", phone: "Телефон",
    clientPhone: "Телефон клиента", file: "Файл", fileType: "Тип",
    size: "Размер", due: "Срок",
    lead: (id: number) => `Заявка #${id}`,
    client: (id: number) => `Клиент #${id}`,
    reminder: (id: number) => `Напоминание #${id}`,
    user: (id: number) => `Пользователь #${id}`
  }
} as const;

export function ActivitiesPage() {
  const { language, t } = useLanguage();
  const [searchParams, setSearchParams] = useSearchParams();
  const [activitiesPage, setActivitiesPage] = useState<ActivityPage | null>(null);
  const [typeFilter, setTypeFilter] = useState<ActivityType | "">("");
  const [filterLead, setFilterLead] = useState<Lead | null>(null);
  const [filterClient, setFilterClient] = useState<Client | null>(null);
  const [filterActor, setFilterActor] = useState<TeamUser | null>(null);
  const [createdFrom, setCreatedFrom] = useState("");
  const [createdTo, setCreatedTo] = useState("");
  const [sortOption, setSortOption] = useState(defaultActivitySort);
  const [activeLeadId, setActiveLeadId] = useState<number | undefined>();
  const [activeClientId, setActiveClientId] = useState<number | undefined>();
  const [activeActorId, setActiveActorId] = useState<number | undefined>();
  const [page, setPage] = useState(0);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const ownUpdateRef = useRef(false);

  async function loadActivities(
    nextPage = page,
    params: {
      type?: ActivityType;
      leadId?: number;
      clientId?: number;
      actorUserId?: number;
      createdFrom?: string;
      createdTo?: string;
      sort: string;
    }
  ) {
    setIsLoading(true);
    setError(null);
    try {
      const response = await activitiesApi.list({
        type: params.type,
        leadId: params.leadId,
        clientId: params.clientId,
        actorUserId: params.actorUserId,
        createdFrom: params.createdFrom,
        createdTo: params.createdTo,
        sort: params.sort,
        page: nextPage,
        size: pageSize
      });
      setActivitiesPage(response);
      setPage(response.page);
    } catch (loadError) {
      setError(toErrorMessage(loadError));
    } finally {
      setIsLoading(false);
    }
  }

  useEffect(() => {
    if (ownUpdateRef.current) {
      ownUpdateRef.current = false;
      return;
    }
    const nextType = parseActivityType(searchParams.get("type"));
    const nextLeadId = parseOptionalPositiveInteger(searchParams.get("leadId"));
    const nextClientId = parseOptionalPositiveInteger(searchParams.get("clientId"));
    const nextActorId = parseOptionalPositiveInteger(searchParams.get("actorUserId"));
    const nextFrom = searchParams.get("from") ?? "";
    const nextTo = searchParams.get("to") ?? "";
    const nextSort = parseActivitySort(searchParams.get("sort"));

    setTypeFilter(nextType);
    setCreatedFrom(nextFrom);
    setCreatedTo(nextTo);
    setSortOption(nextSort);
    setActiveLeadId(nextLeadId);
    setActiveClientId(nextClientId);
    setActiveActorId(nextActorId);
    setPage(0);

    void loadActivities(0, {
      type: nextType || undefined,
      leadId: nextLeadId,
      clientId: nextClientId,
      actorUserId: nextActorId,
      createdFrom: dateStartIso(nextFrom),
      createdTo: dateEndIso(nextTo),
      sort: nextSort
    });
    void hydrateFilterLead(nextLeadId);
    void hydrateFilterClient(nextClientId);
    void hydrateFilterActor(nextActorId);
  }, [searchParams]);

  async function hydrateFilterLead(leadId?: number) {
    if (!leadId) { setFilterLead(null); return; }
    try { setFilterLead(await leadsApi.get(leadId)); } catch { setFilterLead(null); }
  }

  async function hydrateFilterClient(clientId?: number) {
    if (!clientId) { setFilterClient(null); return; }
    try { setFilterClient(await clientsApi.get(clientId)); } catch { setFilterClient(null); }
  }

  async function hydrateFilterActor(actorId?: number) {
    if (!actorId) { setFilterActor(null); return; }
    try {
      const users = await usersApi.list();
      setFilterActor(users.find((u) => u.id === actorId) ?? null);
    } catch { setFilterActor(null); }
  }

  function buildCurrentParams(overrides?: Partial<{
    type: ActivityType | "";
    leadId: number | undefined;
    clientId: number | undefined;
    actorUserId: number | undefined;
    from: string;
    to: string;
    sort: string;
  }>) {
    return {
      type: overrides?.type !== undefined ? overrides.type : typeFilter,
      leadId: overrides?.leadId !== undefined ? overrides.leadId : activeLeadId,
      clientId: overrides?.clientId !== undefined ? overrides.clientId : activeClientId,
      actorUserId: overrides?.actorUserId !== undefined ? overrides.actorUserId : activeActorId,
      from: overrides?.from !== undefined ? overrides.from : createdFrom,
      to: overrides?.to !== undefined ? overrides.to : createdTo,
      sort: overrides?.sort !== undefined ? overrides.sort : sortOption
    };
  }

  function applyFilter(params: ReturnType<typeof buildCurrentParams>) {
    ownUpdateRef.current = true;
    const nextParams = new URLSearchParams();
    if (params.type) nextParams.set("type", params.type);
    if (params.leadId) nextParams.set("leadId", String(params.leadId));
    if (params.clientId) nextParams.set("clientId", String(params.clientId));
    if (params.actorUserId) nextParams.set("actorUserId", String(params.actorUserId));
    if (params.from) nextParams.set("from", params.from);
    if (params.to) nextParams.set("to", params.to);
    if (params.sort !== defaultActivitySort) nextParams.set("sort", params.sort);
    setSearchParams(nextParams);
    void loadActivities(0, {
      type: params.type || undefined,
      leadId: params.leadId,
      clientId: params.clientId,
      actorUserId: params.actorUserId,
      createdFrom: dateStartIso(params.from),
      createdTo: dateEndIso(params.to),
      sort: params.sort
    });
    setPage(0);
  }

  function handleTypeChange(nextType: ActivityType | "") {
    setTypeFilter(nextType);
    applyFilter(buildCurrentParams({ type: nextType }));
  }

  function handleLeadSelect(lead: Lead) {
    setFilterLead(lead);
    setActiveLeadId(lead.id);
    applyFilter(buildCurrentParams({ leadId: lead.id }));
  }

  function handleLeadClear() {
    setFilterLead(null);
    setActiveLeadId(undefined);
    applyFilter(buildCurrentParams({ leadId: undefined }));
  }

  function handleClientSelect(client: Client) {
    setFilterClient(client);
    setActiveClientId(client.id);
    applyFilter(buildCurrentParams({ clientId: client.id }));
  }

  function handleClientClear() {
    setFilterClient(null);
    setActiveClientId(undefined);
    applyFilter(buildCurrentParams({ clientId: undefined }));
  }

  function handleActorSelect(actor: TeamUser) {
    setFilterActor(actor);
    setActiveActorId(actor.id);
    applyFilter(buildCurrentParams({ actorUserId: actor.id }));
  }

  function handleActorClear() {
    setFilterActor(null);
    setActiveActorId(undefined);
    applyFilter(buildCurrentParams({ actorUserId: undefined }));
  }

  function handleSortChange(nextSort: string) {
    setSortOption(nextSort);
    applyFilter(buildCurrentParams({ sort: nextSort }));
  }

  function handleFromChange(value: string) {
    setCreatedFrom(value);
    if (isValidOrEmptyDate(value)) applyFilter(buildCurrentParams({ from: value }));
  }

  function handleFromBlur(value: string) {
    applyFilter(buildCurrentParams({ from: value }));
  }

  function handleToChange(value: string) {
    setCreatedTo(value);
    if (isValidOrEmptyDate(value)) applyFilter(buildCurrentParams({ to: value }));
  }

  function handleToBlur(value: string) {
    applyFilter(buildCurrentParams({ to: value }));
  }

  function clearFilters() {
    setTypeFilter("");
    setFilterLead(null);
    setFilterClient(null);
    setFilterActor(null);
    setCreatedFrom("");
    setCreatedTo("");
    setSortOption(defaultActivitySort);
    setActiveLeadId(undefined);
    setActiveClientId(undefined);
    setActiveActorId(undefined);
    applyFilter({ type: "", leadId: undefined, clientId: undefined, actorUserId: undefined, from: "", to: "", sort: defaultActivitySort });
  }

  function clearSingleFilter(field: "type" | "lead" | "client" | "actor" | "createdFrom" | "createdTo") {
    switch (field) {
      case "type": setTypeFilter(""); applyFilter(buildCurrentParams({ type: "" })); break;
      case "lead": setFilterLead(null); setActiveLeadId(undefined); applyFilter(buildCurrentParams({ leadId: undefined })); break;
      case "client": setFilterClient(null); setActiveClientId(undefined); applyFilter(buildCurrentParams({ clientId: undefined })); break;
      case "actor": setFilterActor(null); setActiveActorId(undefined); applyFilter(buildCurrentParams({ actorUserId: undefined })); break;
      case "createdFrom": setCreatedFrom(""); applyFilter(buildCurrentParams({ from: "" })); break;
      case "createdTo": setCreatedTo(""); applyFilter(buildCurrentParams({ to: "" })); break;
    }
  }

  const hasActivities = Boolean(activitiesPage?.content.length);
  const hasActiveFilters = Boolean(
    typeFilter || filterLead || filterClient || filterActor || createdFrom || createdTo || sortOption !== defaultActivitySort
  );
  const activeFilterChips = getActiveFilterChips(
    { type: typeFilter, lead: filterLead, client: filterClient, actor: filterActor, createdFrom, createdTo },
    language, t, clearSingleFilter
  );
  const loadParams = { type: typeFilter || undefined, leadId: activeLeadId, clientId: activeClientId, actorUserId: activeActorId, createdFrom: dateStartIso(createdFrom), createdTo: dateEndIso(createdTo), sort: sortOption };

  return (
    <section className="pageStack">
      {/* ── Header ── */}
      <div className="pageHeader">
        <div>
          <p className="eyebrow">{t("activities.eyebrow")}</p>
          <h2>{t("activities.title")}</h2>
          <p className="activitiesSubtitle">{t("activities.subtitle")}</p>
        </div>
      </div>

      <section className="tablePanel">
        {/* ── Filters ── */}
        <div className="activityFilters filterToolbar">
          <div className="activityFilterRow activityFilterRowPrimary">
            <label className="compactField activityTypeFilter">
              {t("activities.type")}
              <select value={typeFilter} onChange={(event) => handleTypeChange(event.target.value as ActivityType | "")}>
                <option value="">{t("activities.all")}</option>
                {activityTypes.map((type) => (
                  <option key={type} value={type}>{getActivityTypeLabel(type, language)}</option>
                ))}
              </select>
            </label>
            <div className="compactField activityEntityFilter">
              <SearchableSelect<Lead>
                label={t("activities.lead")}
                selectedItem={filterLead}
                getKey={(lead) => lead.id}
                renderItem={formatLeadOption}
                loadOptions={searchLeads}
                onSelect={handleLeadSelect}
                onClear={handleLeadClear}
                placeholder={t("activities.leadPlaceholder")}
                helperText={t("activities.leadHelper")}
              />
            </div>
            <div className="compactField activityEntityFilter">
              <SearchableSelect<Client>
                label={t("activities.client")}
                selectedItem={filterClient}
                getKey={(client) => client.id}
                renderItem={formatClientOption}
                loadOptions={searchClients}
                onSelect={handleClientSelect}
                onClear={handleClientClear}
                placeholder={t("activities.clientPlaceholder")}
                helperText={t("activities.clientHelper")}
              />
            </div>
            <div className="compactField activityEntityFilter">
              <SearchableSelect<TeamUser>
                label={t("activities.actor")}
                selectedItem={filterActor}
                getKey={(actor) => actor.id}
                renderItem={formatUserOption}
                loadOptions={searchUsers}
                onSelect={handleActorSelect}
                onClear={handleActorClear}
                placeholder={t("activities.actorPlaceholder")}
                helperText={t("activities.actorHelper")}
              />
            </div>
          </div>
          <div className="activityFilterRow activityFilterRowSecondary">
            <label className="compactField activityDateField">
              {t("activities.from")}
              <input className="activityDateInput" type="date" value={createdFrom} onChange={(event) => handleFromChange(event.target.value)} onBlur={(event) => handleFromBlur(event.target.value)} />
            </label>
            <label className="compactField activityDateField">
              {t("activities.to")}
              <input className="activityDateInput" type="date" value={createdTo} onChange={(event) => handleToChange(event.target.value)} onBlur={(event) => handleToBlur(event.target.value)} />
            </label>
            <label className="compactField">
              {t("common.sort")}
              <select value={sortOption} onChange={(event) => handleSortChange(event.target.value)}>
                {activitySortOptions.map((option) => (
                  <option key={option.value} value={option.value}>{t(option.labelKey)}</option>
                ))}
              </select>
            </label>
            {hasActiveFilters ? (
              <div className="activityFilterActions">
                <button className="ghostButton" type="button" onClick={clearFilters}>{t("common.clear")}</button>
              </div>
            ) : null}
          </div>
        </div>

        {activeFilterChips.length > 0 ? (
          <div className="filterChips" aria-label="Active activity filters">
            {activeFilterChips.map((chip) => (
              <button key={chip.key} type="button" className="filterChip" onClick={chip.onClear}>
                <span>{chip.label}</span>
                <span className="filterChipClose" aria-hidden="true">×</span>
              </button>
            ))}
          </div>
        ) : null}

        {error ? (
          <div className="dashboardError tableError" role="alert">
            <div>
              <h3>{t("activities.loadError")}</h3>
              <p>{error}</p>
            </div>
            <button className="secondaryButton" type="button" onClick={() => loadActivities(page, loadParams)}>
              {t("common.tryAgain")}
            </button>
          </div>
        ) : null}

        {isLoading ? (
          <div className="dashboardLoading">
            <Spinner label={t("activities.loading")} />
          </div>
        ) : !hasActivities ? (
          <EmptyState
            title={hasActiveFilters ? t("activities.emptyFilteredTitle") : t("activities.emptyTitle")}
            description={hasActiveFilters ? t("activities.emptyFilteredDescription") : t("activities.emptyDescription")}
          />
        ) : (
          <>
            <ol className="globalActivityList">
              {buildFeedItems(activitiesPage?.content ?? [], language)}
            </ol>

            <div className="paginationBar">
              <span>
                {t("common.pageOf", { page: (activitiesPage?.page ?? 0) + 1, total: activitiesPage?.totalPages || 1 })} — {t("common.resultsCount", { count: activitiesPage?.totalElements ?? 0 })} {t("activities.totalLabel")}
              </span>
              <div className="paginationActions">
                <button className="secondaryButton" type="button" disabled={activitiesPage?.first || isLoading} onClick={() => loadActivities(page - 1, loadParams)}>
                  {t("common.previous")}
                </button>
                <button className="secondaryButton" type="button" disabled={activitiesPage?.last || isLoading} onClick={() => loadActivities(page + 1, loadParams)}>
                  {t("common.next")}
                </button>
              </div>
            </div>
          </>
        )}
      </section>
    </section>
  );
}

// ── Feed items with date separators ──────────────────────
function buildFeedItems(activities: Activity[], language: "en" | "ru") {
  const items: React.ReactNode[] = [];
  let lastDay = "";
  for (const activity of activities) {
    const dayKey = new Date(activity.createdAt).toDateString();
    if (dayKey !== lastDay) {
      lastDay = dayKey;
      items.push(
        <li key={`sep-${dayKey}`} className="activityDateSeparator">
          <time>{formatDisplayDate(activity.createdAt, language, { dateStyle: "long" })}</time>
        </li>
      );
    }
    items.push(<ActivityItem key={activity.id} activity={activity} />);
  }
  return items;
}

// ── ActivityItem ──────────────────────────────────────────
function ActivityItem({ activity }: { activity: Activity }) {
  const { language } = useLanguage();
  const metadata = parseMetadata(activity.metadataJson);
  const actor = getActorText(activity, language);
  const entityChips = getEntityChips(activity, metadata, language);
  const metaChips = getMetadataChips(activity, metadata, language);
  const message = getActivityMessage(activity.type, activity.metadataJson, activity.message, language);
  const category = getActivityCategory(activity.type);

  return (
    <li className="globalActivityItem">
      <div className="activityItemTopRow">
        <div className="activityItemLeft">
          <span className={`activityType activityType--${category}`}>
            {getActivityTypeLabel(activity.type, language)}
          </span>
          {actor ? <span className="activityActor">{actor}</span> : null}
        </div>
        <time className="activityItemTime" dateTime={activity.createdAt}>
          {formatDisplayDate(activity.createdAt, language)}
        </time>
      </div>
      <div className="activityItemBody">
        <p className="activityItemMessage">{message}</p>
        {entityChips.length > 0 ? (
          <div className="activityLinks">
            {entityChips.map((chip) => <span key={chip}>{chip}</span>)}
          </div>
        ) : null}
        {metaChips.length > 0 ? (
          <div className="metadataChips">
            {metaChips.map((chip) => <span key={chip}>{chip}</span>)}
          </div>
        ) : null}
      </div>
    </li>
  );
}

// ── Activity category ─────────────────────────────────────
function getActivityCategory(type: ActivityType): string {
  if (type.startsWith("LEAD_")) return "lead";
  if (type.startsWith("CLIENT_")) return "client";
  if (type.startsWith("REMINDER_")) return "reminder";
  if (type.startsWith("NOTE_")) return "note";
  if (type.startsWith("ATTACHMENT_")) return "attachment";
  if (type.startsWith("DEVICE_")) return "device";
  return "repair";
}

// ── Actor text (localized) ────────────────────────────────
function getActorText(activity: Activity, language: "en" | "ru"): string | null {
  const labels = activityChipLabels[language];
  return activity.actorName ?? activity.actorEmail
    ?? (activity.actorUserId ? labels.user(activity.actorUserId) : null);
}

// ── Entity chips (lead, client, reminder, due) ────────────
function getEntityChips(activity: Activity, metadata: Record<string, unknown> | null, language: "en" | "ru"): string[] {
  const labels = activityChipLabels[language];
  const reminderId = chipId(metadata, "reminderId");
  return [
    activity.leadTitle ?? activity.leadCustomerName ?? fallbackLead(metadata, activity.leadId, language),
    activity.clientName ?? fallbackClient(metadata, activity.clientId, language),
    activity.reminderTitle ?? fallbackReminder(metadata, reminderId, language),
    activity.reminderDueAt
      ? `${labels.due}: ${formatDisplayDate(activity.reminderDueAt, language)}`
      : metadata ? chipFromDate(metadata, "dueAt", labels.due, language) : null
  ].filter(Boolean) as string[];
}

// ── Metadata chips (status, file, phone, etc.) ───────────
function getMetadataChips(activity: Activity, metadata: Record<string, unknown> | null, language: "en" | "ru"): string[] {
  if (!metadata) return [];
  const labels = activityChipLabels[language];
  const chips = [
    chipFromNumber(metadata, "noteId", labels.note),
    chipFromText(metadata, "oldStatus", labels.from, (v) => formatStatus(v, language)),
    chipFromText(metadata, "from", labels.from, (v) => formatStatus(v, language)),
    chipFromText(metadata, "newStatus", labels.to, (v) => formatStatus(v, language)),
    chipFromText(metadata, "to", labels.to, (v) => formatStatus(v, language)),
    activity.leadCustomerPhone
      ? `${labels.phone}: ${activity.leadCustomerPhone}`
      : chipFromText(metadata, "customerPhone", labels.phone),
    activity.clientPhone
      ? `${labels.clientPhone}: ${activity.clientPhone}`
      : chipFromText(metadata, "phone", labels.phone),
    chipFromText(metadata, "fileName", labels.file),
    chipFromText(metadata, "contentType", labels.fileType, (v) => formatContentType(v, language)),
    chipFromText(metadata, "sizeBytes", labels.size, formatFileSizeValue)
  ].filter(Boolean) as string[];
  return Array.from(new Set(chips));
}

// ── Filter chips ──────────────────────────────────────────
type ActivityFilterChip = { key: string; label: string; onClear: () => void };

function getActiveFilterChips(
  filters: { type: ActivityType | ""; lead: Lead | null; client: Client | null; actor: TeamUser | null; createdFrom: string; createdTo: string },
  language: "en" | "ru",
  t: (key: string) => string,
  clearField: (field: "type" | "lead" | "client" | "actor" | "createdFrom" | "createdTo") => void
) {
  const chips: Array<ActivityFilterChip | null> = [
    filters.type ? { key: "type", label: `${t("activities.chipType")}: ${getActivityTypeLabel(filters.type, language)}`, onClear: () => clearField("type") } : null,
    filters.lead ? { key: "lead", label: `${t("activities.chipLead")}: ${formatLeadOption(filters.lead)}`, onClear: () => clearField("lead") } : null,
    filters.client ? { key: "client", label: `${t("activities.chipClient")}: ${formatClientOption(filters.client)}`, onClear: () => clearField("client") } : null,
    filters.actor ? { key: "actor", label: `${t("activities.chipActor")}: ${formatUserOption(filters.actor)}`, onClear: () => clearField("actor") } : null,
    filters.createdFrom ? { key: "createdFrom", label: `${t("activities.from")}: ${formatFilterDate(filters.createdFrom)}`, onClear: () => clearField("createdFrom") } : null,
    filters.createdTo ? { key: "createdTo", label: `${t("activities.to")}: ${formatFilterDate(filters.createdTo)}`, onClear: () => clearField("createdTo") } : null
  ];
  return chips.filter(Boolean) as ActivityFilterChip[];
}

// ── Fallback formatters ───────────────────────────────────
function fallbackLead(metadata: Record<string, unknown> | null, leadId: number | null, language: "en" | "ru") {
  const labels = activityChipLabels[language];
  const customerName = metadataText(metadata, "customerName") ?? metadataText(metadata, "leadCustomerName");
  const deviceType = metadataText(metadata, "deviceType");
  if (customerName && deviceType) return `${customerName} — ${deviceType}`;
  if (customerName) return customerName;
  return leadId ? labels.lead(leadId) : null;
}

function fallbackClient(metadata: Record<string, unknown> | null, clientId: number | null, language: "en" | "ru") {
  const labels = activityChipLabels[language];
  return metadataText(metadata, "fullName") ?? metadataText(metadata, "clientName")
    ?? (clientId ? labels.client(clientId) : null);
}

function fallbackReminder(metadata: Record<string, unknown> | null, reminderId: string | null, language: "en" | "ru") {
  const labels = activityChipLabels[language];
  return metadataText(metadata, "title") ?? metadataText(metadata, "reminderTitle")
    ?? (reminderId ? labels.reminder(Number(reminderId)) : null);
}

// ── Chip helpers ──────────────────────────────────────────
function parseMetadata(value: string | null): Record<string, unknown> | null {
  if (!value) return null;
  try {
    const parsed = JSON.parse(value) as unknown;
    if (!parsed || Array.isArray(parsed) || typeof parsed !== "object") return null;
    return parsed as Record<string, unknown>;
  } catch { return null; }
}

function metadataText(metadata: Record<string, unknown> | null, key: string) {
  const value = metadata?.[key];
  return typeof value === "string" && value.trim() ? value : null;
}

function chipId(metadata: Record<string, unknown> | null, key: string) {
  const value = metadata?.[key];
  if (typeof value === "number") return String(value);
  if (typeof value === "string" && value.trim()) return value;
  return null;
}

function chipFromNumber(metadata: Record<string, unknown>, key: string, label: string) {
  const value = metadata[key];
  if (typeof value === "number" || (typeof value === "string" && value.trim())) return `${label} #${value}`;
  return null;
}

function chipFromText(
  metadata: Record<string, unknown>,
  key: string,
  label: string,
  formatValue: (value: string) => string = (v) => v
) {
  const value = metadata[key];
  if (typeof value !== "string" || !value.trim()) return null;
  return `${label}: ${formatValue(value)}`;
}

function chipFromDate(metadata: Record<string, unknown>, key: string, label: string, language: "en" | "ru") {
  const value = metadata[key];
  if (typeof value !== "string" || !value.trim()) return null;
  return `${label}: ${formatDisplayDate(value, language)}`;
}

function formatContentType(value: string, language: "en" | "ru") {
  const labels = language === "ru"
    ? { "image/jpeg": "Изображение JPEG", "image/png": "Изображение PNG", "image/webp": "Изображение WebP", "application/pdf": "PDF" }
    : { "image/jpeg": "JPEG image", "image/png": "PNG image", "image/webp": "WebP image", "application/pdf": "PDF" };
  return (labels as Record<string, string>)[value] ?? value;
}

function formatFileSizeValue(value: string) {
  const bytes = Number.parseInt(value, 10);
  if (Number.isNaN(bytes)) return value;
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`;
}

function formatStatus(value: string, language: "en" | "ru") {
  return getStatusLabel(value, language);
}

function formatFilterDate(value: string) {
  const date = new Date(`${value}T00:00:00`);
  if (Number.isNaN(date.getTime())) return value;
  return new Intl.DateTimeFormat(undefined, { dateStyle: "medium" }).format(date);
}

// ── Search helpers ────────────────────────────────────────
async function searchLeads(query: string) {
  const response = await leadsApi.list({ search: query, page: 0, size: 10, sort: "updatedAt,desc" });
  return response.content;
}

async function searchClients(query: string) {
  const response = await clientsApi.list({ search: query, page: 0, size: 10, sort: "fullName,asc" });
  return response.content;
}

async function searchUsers(query: string) {
  const normalizedQuery = query.trim().toLowerCase();
  const users = await usersApi.list();
  return users
    .filter((user) => user.role === "OWNER" || user.role === "MANAGER")
    .filter((user) => {
      if (!normalizedQuery) return true;
      return [user.fullName, user.email, user.role].some((v) => v.toLowerCase().includes(normalizedQuery));
    })
    .slice(0, 10);
}

function formatLeadOption(lead: Lead) {
  return [lead.customerName, lead.deviceModel || lead.deviceType, lead.customerPhone].filter(Boolean).join(" · ");
}

function formatClientOption(client: Client) {
  return [client.fullName, client.phone, client.email].filter(Boolean).join(" · ");
}

function formatUserOption(user: TeamUser) {
  return [user.fullName, user.email].filter(Boolean).join(" · ");
}

// ── Misc helpers ──────────────────────────────────────────
function isValidOrEmptyDate(value: string) {
  if (!value) return true;
  return /^\d{4}-\d{2}-\d{2}$/.test(value) && !Number.isNaN(new Date(`${value}T00:00:00`).getTime());
}

function dateStartIso(value: string) {
  if (!value) return undefined;
  const date = new Date(`${value}T00:00:00`);
  return Number.isNaN(date.getTime()) ? undefined : date.toISOString();
}

function dateEndIso(value: string) {
  if (!value) return undefined;
  const date = new Date(`${value}T23:59:59.999`);
  return Number.isNaN(date.getTime()) ? undefined : date.toISOString();
}

function parseActivityType(value: string | null): ActivityType | "" {
  if (!value) return "";
  return activityTypes.includes(value as ActivityType) ? (value as ActivityType) : "";
}

function parseActivitySort(value: string | null) {
  return activitySortOptions.some((o) => o.value === value) ? value! : defaultActivitySort;
}

function parseOptionalPositiveInteger(value: string | null) {
  if (!value) return undefined;
  const parsed = Number.parseInt(value, 10);
  if (Number.isNaN(parsed) || parsed <= 0) return undefined;
  return parsed;
}

function toErrorMessage(error: unknown) {
  if (error instanceof ApiError) {
    if (error.details?.length) return error.details.map((d) => `${d.field}: ${d.message}`).join(" ");
    return error.message;
  }
  if (error instanceof Error) return error.message;
  return "Something went wrong. Please try again.";
}

// ── React type for JSX in helper ─────────────────────────
import type React from "react";

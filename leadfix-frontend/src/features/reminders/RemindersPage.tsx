import { FormEvent, useCallback, useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { clientsApi } from "../../shared/api/clients";
import { ApiError } from "../../shared/api/client";
import { leadsApi } from "../../shared/api/leads";
import { remindersApi } from "../../shared/api/reminders";
import { usersApi } from "../../shared/api/users";
import { EmptyState } from "../../shared/components/EmptyState";
import { EmployeeMultiSelect } from "../../shared/components/EmployeeMultiSelect";
import { FormError } from "../../shared/components/FormError";
import { SearchableSelect } from "../../shared/components/SearchableSelect";
import { Spinner } from "../../shared/components/Spinner";
import { useAuth } from "../../shared/hooks/useAuth";
import { formatDisplayDate, getStatusLabel } from "../../shared/i18n/display";
import { useLanguage } from "../../shared/i18n/LanguageContext";
import { useTelegramActionFeedback } from "../../shared/telegram/useTelegramActionFeedback";
import type { Client } from "../../shared/types/client";
import type { Lead } from "../../shared/types/lead";
import type {
  Reminder,
  ReminderPage,
  ReminderRequest,
  ReminderStatus
} from "../../shared/types/reminder";
import type { TeamUser } from "../../shared/types/user";
import { downloadBlob } from "../../shared/utils/download";

type FormMode = "create" | "edit";
type DueFilter = "" | "true" | "false" | "today";

type ReminderFormState = {
  leadId: string;
  clientId: string;
  assignedToUserId: string;
  title: string;
  description: string;
  dueAt: string;
};

const pageSize = 10;
const defaultReminderSort = "dueAt,asc";
const statuses: ReminderStatus[] = ["OPEN", "COMPLETED", "CANCELLED"];

const emptyForm: ReminderFormState = {
  leadId: "",
  clientId: "",
  assignedToUserId: "",
  title: "",
  description: "",
  dueAt: ""
};

const emptyReminderStatusCounts = Object.fromEntries(statuses.map((status) => [status, 0])) as Record<ReminderStatus, number>;
const reminderSortOptions = [
  { value: "dueAt,asc", labelKey: "common.sortDueSoonest" },
  { value: "dueAt,desc", labelKey: "common.sortDueLatest" },
  { value: "createdAt,desc", labelKey: "common.sortNewestFirst" },
  { value: "createdAt,asc", labelKey: "common.sortOldestFirst" },
  { value: "updatedAt,desc", labelKey: "common.sortUpdatedNewest" },
  { value: "updatedAt,asc", labelKey: "common.sortUpdatedOldest" }
] as const;

export function RemindersPage() {
  const { user } = useAuth();
  const { language, t } = useLanguage();
  const { impact, success } = useTelegramActionFeedback();
  const canManageReminders = user?.role === "OWNER" || user?.role === "MANAGER";
  const [searchParams, setSearchParams] = useSearchParams();
  const [remindersPage, setRemindersPage] = useState<ReminderPage | null>(null);
  const [statusFilter, setStatusFilter] = useState<ReminderStatus | "">("");
  const [dueFilter, setDueFilter] = useState<DueFilter>("");
  const [summaryCounts, setSummaryCounts] = useState<Record<ReminderStatus, number>>(emptyReminderStatusCounts);
  const [overdueCount, setOverdueCount] = useState(0);
  const [filterLead, setFilterLead] = useState<Lead | null>(null);
  const [filterClient, setFilterClient] = useState<Client | null>(null);
  const [activeStatus, setActiveStatus] = useState<ReminderStatus | "">("");
  const [activeOverdue, setActiveOverdue] = useState<boolean | undefined>();
  const [activeLeadId, setActiveLeadId] = useState<number | undefined>();
  const [activeClientId, setActiveClientId] = useState<number | undefined>();
  const [activeDueFrom, setActiveDueFrom] = useState<string | undefined>();
  const [activeDueTo, setActiveDueTo] = useState<string | undefined>();
  const [activeHighlightId, setActiveHighlightId] = useState<number | undefined>();
  const [activeSort, setActiveSort] = useState(defaultReminderSort);
  const [page, setPage] = useState(0);
  const [isLoading, setIsLoading] = useState(true);
  const [isSaving, setIsSaving] = useState(false);
  const [isDeletingId, setIsDeletingId] = useState<number | null>(null);
  const [statusUpdatingId, setStatusUpdatingId] = useState<number | null>(null);
  const [isExporting, setIsExporting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [formMode, setFormMode] = useState<FormMode>("create");
  const [editingReminder, setEditingReminder] = useState<Reminder | null>(null);
  const [isFormOpen, setIsFormOpen] = useState(false);
  const [form, setForm] = useState<ReminderFormState>(emptyForm);
  const [selectedLead, setSelectedLead] = useState<Lead | null>(null);
  const [selectedClient, setSelectedClient] = useState<Client | null>(null);
  const [selectedAssignees, setSelectedAssignees] = useState<TeamUser[]>([]);
  const loadFormClientOptions = useCallback(
    (query: string) => (selectedAssignees.length > 0 ? searchEmployeeClients(selectedAssignees.map((employee) => employee.id), query) : Promise.resolve([])),
    [selectedAssignees]
  );
  const loadFormLeadOptions = useCallback(
    (query: string) => (selectedAssignees.length > 0 && selectedClient ? searchEmployeeLeads(selectedAssignees.map((employee) => employee.id), selectedClient.id, query) : Promise.resolve([])),
    [selectedAssignees, selectedClient]
  );

  async function loadReminders(
    nextPage = page,
    filters = {
      status: activeStatus,
      overdue: activeOverdue,
      leadId: activeLeadId,
      clientId: activeClientId,
      dueFrom: activeDueFrom,
      dueTo: activeDueTo,
      sort: activeSort
    }
  ) {
    setIsLoading(true);
    setError(null);
    try {
      const response = await remindersApi.list({
        status: filters.status,
        overdue: filters.overdue,
        leadId: filters.leadId,
        clientId: filters.clientId,
        dueFrom: filters.dueFrom,
        dueTo: filters.dueTo,
        sort: filters.sort,
        page: nextPage,
        size: pageSize
      });
      setRemindersPage(response);
      setPage(response.page);
    } catch (loadError) {
      setError(toErrorMessage(loadError));
    } finally {
      setIsLoading(false);
    }
  }

  async function loadReminderSummaryCounts(filters: { leadId?: number; clientId?: number }) {
    try {
      const [statusCountResults, overdueResponse] = await Promise.all([
        Promise.all(
          statuses.map(async (status) => {
            const response = await remindersApi.list({
              status,
              leadId: filters.leadId,
              clientId: filters.clientId,
              page: 0,
              size: 1
            });
            return [status, response.totalElements] as const;
          })
        ),
        remindersApi.list({ status: "OPEN", overdue: true, leadId: filters.leadId, clientId: filters.clientId, page: 0, size: 1 })
      ]);
      setSummaryCounts(Object.fromEntries(statusCountResults) as Record<ReminderStatus, number>);
      setOverdueCount(overdueResponse.totalElements);
    } catch {
      setSummaryCounts(emptyReminderStatusCounts);
      setOverdueCount(0);
    }
  }

  async function refreshRemindersData(
    nextPage = page,
    filters = {
      status: activeStatus,
      overdue: activeOverdue,
      leadId: activeLeadId,
      clientId: activeClientId,
      dueFrom: activeDueFrom,
      dueTo: activeDueTo,
      sort: activeSort
    }
  ) {
    await Promise.all([
      loadReminders(nextPage, filters),
      loadReminderSummaryCounts({ leadId: filters.leadId, clientId: filters.clientId })
    ]);
  }

  useEffect(() => {
    const nextStatus = parseReminderStatus(searchParams.get("status"));
    const nextDueFilter = parseDueFilter(searchParams.get("overdue"), searchParams.get("due"));
    const nextLeadId = parseOptionalPositiveInteger(searchParams.get("leadId"));
    const nextClientId = parseOptionalPositiveInteger(searchParams.get("clientId"));
    const nextHighlightId = parseOptionalPositiveInteger(searchParams.get("highlight"));
    const nextSort = parseReminderSort(searchParams.get("sort"));
    const dueRange = buildDueRange(nextDueFilter);

    setStatusFilter(nextStatus);
    setDueFilter(nextDueFilter);
    setActiveStatus(nextStatus);
    setActiveOverdue(dueRange.overdue);
    setActiveLeadId(nextLeadId);
    setActiveClientId(nextClientId);
    setActiveDueFrom(dueRange.dueFrom);
    setActiveDueTo(dueRange.dueTo);
    setActiveHighlightId(nextHighlightId);
    setActiveSort(nextSort);
    setPage(0);
    void refreshRemindersData(0, {
      status: nextStatus,
      overdue: dueRange.overdue,
      leadId: nextLeadId,
      clientId: nextClientId,
      dueFrom: dueRange.dueFrom,
      dueTo: dueRange.dueTo,
      sort: nextSort
    });
    void hydrateFilterLead(nextLeadId);
    void hydrateFilterClient(nextClientId);
  }, [searchParams]);

  useEffect(() => {
    if (!activeHighlightId || isLoading) return;
    const highlightedRow = document.querySelector<HTMLElement>(`[data-reminder-id="${activeHighlightId}"]`);
    if (!highlightedRow) return;
    highlightedRow.scrollIntoView({ behavior: "smooth", block: "center" });
    const timeoutId = window.setTimeout(() => setActiveHighlightId(undefined), 6000);
    return () => window.clearTimeout(timeoutId);
  }, [activeHighlightId, isLoading, remindersPage]);

  function buildCurrentFilters(overrides?: Partial<{
    status: ReminderStatus | "";
    due: DueFilter;
    leadId: number | undefined;
    clientId: number | undefined;
    sort: string;
  }>) {
    const nextDue = overrides?.due !== undefined ? overrides.due : dueFilter;
    const dueRange = buildDueRange(nextDue);
    return {
      status: overrides?.status !== undefined ? overrides.status : activeStatus,
      overdue: dueRange.overdue,
      leadId: overrides?.leadId !== undefined ? overrides.leadId : activeLeadId,
      clientId: overrides?.clientId !== undefined ? overrides.clientId : activeClientId,
      dueFrom: dueRange.dueFrom,
      dueTo: dueRange.dueTo,
      due: nextDue,
      sort: overrides?.sort !== undefined ? overrides.sort : activeSort
    };
  }

  function handleStatusFilterChange(nextStatus: ReminderStatus | "") {
    setStatusFilter(nextStatus);
    setActiveStatus(nextStatus);
    updateReminderFilters(buildCurrentFilters({ status: nextStatus }));
  }

  function handleDueFilterChange(nextDue: DueFilter) {
    const dueRange = buildDueRange(nextDue);
    setDueFilter(nextDue);
    setActiveOverdue(dueRange.overdue);
    setActiveDueFrom(dueRange.dueFrom);
    setActiveDueTo(dueRange.dueTo);
    updateReminderFilters(buildCurrentFilters({ due: nextDue }));
  }

  function handleSortChange(nextSort: string) {
    setActiveSort(nextSort);
    updateReminderFilters(buildCurrentFilters({ sort: nextSort }));
  }

  function handleFilterLeadSelect(lead: Lead) {
    setFilterLead(lead);
    updateReminderFilters(buildCurrentFilters({ leadId: lead.id }));
  }

  function handleFilterLeadClear() {
    setFilterLead(null);
    updateReminderFilters(buildCurrentFilters({ leadId: undefined }));
  }

  function handleFilterClientSelect(client: Client) {
    setFilterClient(client);
    updateReminderFilters(buildCurrentFilters({ clientId: client.id }));
  }

  function handleFilterClientClear() {
    setFilterClient(null);
    updateReminderFilters(buildCurrentFilters({ clientId: undefined }));
  }

  function clearFilters() {
    setStatusFilter("");
    setDueFilter("");
    setFilterLead(null);
    setFilterClient(null);
    setActiveSort(defaultReminderSort);
    updateReminderFilters({
      status: "",
      overdue: undefined,
      leadId: undefined,
      clientId: undefined,
      dueFrom: undefined,
      dueTo: undefined,
      due: "",
      sort: defaultReminderSort
    });
  }

  async function handleExportCsv() {
    setIsExporting(true);
    setError(null);
    try {
      const blob = await remindersApi.exportCsv({
        status: activeStatus,
        overdue: activeOverdue,
        leadId: activeLeadId,
        clientId: activeClientId,
        dueFrom: activeDueFrom,
        dueTo: activeDueTo,
        sort: activeSort
      });
      downloadBlob(blob, "leadfix-reminders.csv");
    } catch (exportError) {
      setError(toErrorMessage(exportError));
    } finally {
      setIsExporting(false);
    }
  }

  function openCreateForm() {
    setFormMode("create");
    setEditingReminder(null);
    setForm(emptyForm);
    setSelectedLead(null);
    setSelectedClient(null);
    setSelectedAssignees([]);
    setFormError(null);
    setIsFormOpen(true);
  }

  function openEditForm(reminder: Reminder) {
    setFormMode("edit");
    setEditingReminder(reminder);
    setForm({
      leadId: reminder.leadId ? String(reminder.leadId) : "",
      clientId: reminder.clientId ? String(reminder.clientId) : "",
      assignedToUserId: reminder.assignedToUserId ? String(reminder.assignedToUserId) : "",
      title: reminder.title,
      description: reminder.description ?? "",
      dueAt: toDateTimeLocalValue(reminder.dueAt)
    });
    setSelectedLead(null);
    setSelectedClient(null);
    setSelectedAssignees(toAssignedUsers(reminder));
    if (reminder.leadId) void hydrateSelectedLead(reminder.leadId, !reminder.clientId);
    if (reminder.clientId) void hydrateSelectedClient(reminder.clientId);
    setFormError(null);
    setIsFormOpen(true);
  }

  async function hydrateSelectedLead(leadId: number, syncClientFromLead = false) {
    try {
      const lead = await leadsApi.get(leadId);
      setSelectedLead(lead);
      if (syncClientFromLead && lead.clientId) {
        setForm((current) => (current.clientId ? current : { ...current, clientId: String(lead.clientId) }));
        void hydrateSelectedClient(lead.clientId);
      }
    } catch {
      setSelectedLead(null);
    }
  }

  async function hydrateSelectedClient(clientId: number) {
    try {
      setSelectedClient(await clientsApi.get(clientId));
    } catch {
      setSelectedClient(null);
    }
  }

  function handleClientSelect(client: Client) {
    const keepLead = selectedLead?.clientId === client.id;
    setSelectedClient(client);
    if (!keepLead) setSelectedLead(null);
    setForm((current) => ({
      ...current,
      clientId: String(client.id),
      leadId: keepLead ? current.leadId : ""
    }));
  }

  function handleClientClear() {
    setSelectedClient(null);
    setSelectedLead(null);
    setForm((current) => ({ ...current, clientId: "", leadId: "" }));
  }

  function handleLeadSelect(lead: Lead) {
    setSelectedLead(lead);
    setFormValue("leadId", String(lead.id));
  }

  function handleLeadClear() {
    setSelectedLead(null);
    setFormValue("leadId", "");
  }

  function handleAssigneesChange(employees: TeamUser[]) {
    setSelectedAssignees(employees);
    setSelectedClient(null);
    setSelectedLead(null);
    setForm((current) => ({
      ...current,
      assignedToUserId: employees[0] ? String(employees[0].id) : "",
      clientId: "",
      leadId: ""
    }));
  }

  async function hydrateFilterLead(leadId?: number) {
    if (!leadId) { setFilterLead(null); return; }
    try { setFilterLead(await leadsApi.get(leadId)); } catch { setFilterLead(null); }
  }

  async function hydrateFilterClient(clientId?: number) {
    if (!clientId) { setFilterClient(null); return; }
    try { setFilterClient(await clientsApi.get(clientId)); } catch { setFilterClient(null); }
  }

  function updateReminderFilters(filters: {
    status: ReminderStatus | "";
    overdue?: boolean;
    leadId?: number;
    clientId?: number;
    dueFrom?: string;
    dueTo?: string;
    due: DueFilter;
    sort: string;
  }) {
    const nextParams = new URLSearchParams();
    if (filters.status) nextParams.set("status", filters.status);
    if (filters.overdue !== undefined) nextParams.set("overdue", String(filters.overdue));
    if (filters.due === "today") nextParams.set("due", "today");
    if (filters.leadId) nextParams.set("leadId", String(filters.leadId));
    if (filters.clientId) nextParams.set("clientId", String(filters.clientId));
    if (filters.sort !== defaultReminderSort) nextParams.set("sort", filters.sort);
    setSearchParams(nextParams);
  }

  function handleStatusSummaryClick(status: ReminderStatus) {
    updateReminderFilters(buildCurrentFilters({ status }));
  }

  function handleOverdueSummaryClick() {
    handleDueFilterChange("true");
  }

  function closeForm() {
    if (isSaving) return;
    setIsFormOpen(false);
    setEditingReminder(null);
    setForm(emptyForm);
    setSelectedLead(null);
    setSelectedClient(null);
    setSelectedAssignees([]);
    setFormError(null);
  }

  async function handleFormSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setFormError(null);
    const validationError = validateForm(form, t);
    if (validationError) { setFormError(validationError); return; }
    setIsSaving(true);
    try {
      const request = toReminderRequest(form, selectedAssignees);
      if (formMode === "edit" && editingReminder) {
        await remindersApi.update(editingReminder.id, request);
      } else {
        await remindersApi.create(request);
      }
      success();
      closeForm();
      await refreshRemindersData(formMode === "create" ? 0 : page);
    } catch (saveError) {
      setFormError(toErrorMessage(saveError));
    } finally {
      setIsSaving(false);
    }
  }

  async function handleStatusChange(reminder: Reminder, status: ReminderStatus) {
    if (reminder.status === status) return;
    setStatusUpdatingId(reminder.id);
    setError(null);
    try {
      await remindersApi.updateStatus(reminder.id, status);
      if (status === "COMPLETED") { success(); } else { impact("light"); }
      await refreshRemindersData(page);
    } catch (statusError) {
      setError(toErrorMessage(statusError));
    } finally {
      setStatusUpdatingId(null);
    }
  }

  async function handleDelete(reminder: Reminder) {
    const confirmed = window.confirm(t("reminders.confirmDelete", { title: reminder.title }));
    if (!confirmed) return;
    setIsDeletingId(reminder.id);
    setError(null);
    try {
      await remindersApi.delete(reminder.id);
      const nextPage = remindersPage && remindersPage.content.length === 1 && page > 0 ? page - 1 : page;
      await refreshRemindersData(nextPage);
    } catch (deleteError) {
      setError(toErrorMessage(deleteError));
    } finally {
      setIsDeletingId(null);
    }
  }

  const hasReminders = Boolean(remindersPage?.content.length);
  const hasActiveFilters = Boolean(
    activeStatus || activeOverdue !== undefined || activeLeadId || activeClientId || activeDueFrom || activeDueTo || activeSort !== defaultReminderSort
  );
  const statusLabel = (status: ReminderStatus) => getStatusLabel(status, language);

  return (
    <section className="pageStack">
      {/* ── Header ── */}
      <div className="pageHeader">
        <div>
          <p className="eyebrow">{t("reminders.eyebrow")}</p>
          <h2>{t("reminders.title")}</h2>
          <p className="remindersSubtitle">{t("reminders.subtitle")}</p>
        </div>
        {canManageReminders ? (
          <div className="pageHeaderActions">
            <button className="secondaryButton" type="button" onClick={handleExportCsv} disabled={isExporting}>
              {isExporting ? t("common.exporting") : t("common.exportCsv")}
            </button>
            <button className="primaryButton" type="button" onClick={openCreateForm}>
              {t("reminders.addReminder")}
            </button>
          </div>
        ) : null}
      </div>

      {/* ── Summary strip ── */}
      <section className="statusSummaryGrid" aria-label="Reminder status summary">
        <button
          className={`statusSummaryCard statusSummaryCardButton${dueFilter === "true" ? " statusSummaryCardButton--active" : ""}`}
          type="button"
          onClick={handleOverdueSummaryClick}
          style={overdueCount > 0 ? { borderColor: "var(--danger-border)", background: "var(--danger-soft)" } : undefined}
        >
          <span style={overdueCount > 0 ? { color: "var(--danger)" } : undefined}>{t("reminders.overdue")}</span>
          <strong style={overdueCount > 0 ? { color: "var(--danger)" } : undefined}>{overdueCount}</strong>
        </button>
        {statuses.map((status) => (
          <button
            className="statusSummaryCard statusSummaryCardButton"
            key={status}
            type="button"
            onClick={() => handleStatusSummaryClick(status)}
          >
            <span>{statusLabel(status)}</span>
            <strong>{summaryCounts[status]}</strong>
          </button>
        ))}
      </section>

      {/* ── Reminder list ── */}
      <section className="tablePanel">
        <div className="toolbar leadsToolbar filterToolbar">
          <label className="compactField">
            {t("reminders.status")}
            <select value={statusFilter} onChange={(event) => handleStatusFilterChange(event.target.value as ReminderStatus | "")}>
              <option value="">{t("common.all")}</option>
              {statuses.map((status) => (
                <option key={status} value={status}>{statusLabel(status)}</option>
              ))}
            </select>
          </label>
          <label className="compactField">
            {t("reminders.due")}
            <select value={dueFilter} onChange={(event) => handleDueFilterChange(event.target.value as DueFilter)}>
              <option value="">{t("common.all")}</option>
              <option value="true">{t("reminders.overdue")}</option>
              <option value="false">{t("reminders.notOverdue")}</option>
              <option value="today">{t("reminders.dueToday")}</option>
            </select>
          </label>
          <label className="compactField">
            {t("common.sort")}
            <select value={activeSort} onChange={(event) => handleSortChange(event.target.value)}>
              {reminderSortOptions.map((option) => (
                <option key={option.value} value={option.value}>{t(option.labelKey)}</option>
              ))}
            </select>
          </label>
          <div className="compactField compactField--selector">
            <SearchableSelect<Lead>
              label={t("reminders.lead")}
              selectedItem={filterLead}
              getKey={(lead) => lead.id}
              renderItem={formatLeadOption}
              loadOptions={searchLeads}
              onSelect={handleFilterLeadSelect}
              onClear={handleFilterLeadClear}
              placeholder={t("activities.leadPlaceholder")}
            />
          </div>
          <div className="compactField compactField--selector">
            <SearchableSelect<Client>
              label={t("reminders.client")}
              selectedItem={filterClient}
              getKey={(client) => client.id}
              renderItem={formatClientOption}
              loadOptions={searchClients}
              onSelect={handleFilterClientSelect}
              onClear={handleFilterClientClear}
              placeholder={t("activities.clientPlaceholder")}
            />
          </div>
          {hasActiveFilters ? (
            <button className="ghostButton" type="button" onClick={clearFilters}>
              {t("common.clear")}
            </button>
          ) : null}
        </div>

        {error ? (
          <div className="dashboardError tableError" role="alert">
            <div>
              <h3>{t("reminders.loadError")}</h3>
              <p>{error}</p>
            </div>
            <button className="secondaryButton" type="button" onClick={() => loadReminders(page)}>
              {t("common.tryAgain")}
            </button>
          </div>
        ) : null}

        {isLoading ? (
          <div className="dashboardLoading">
            <Spinner label={t("reminders.loading")} />
          </div>
        ) : !hasReminders ? (
          <EmptyState
            title={hasActiveFilters ? t("reminders.emptyFilteredTitle") : t("reminders.emptyTitle")}
            description={hasActiveFilters ? t("reminders.emptyFilteredDescription") : t("reminders.emptyDescription")}
          />
        ) : (
          <>
            <div className="reminderRowList">
              {remindersPage?.content.map((reminder) => {
                const overdue = isOverdue(reminder);
                const today = isDueTodayNotOverdue(reminder);
                const rowClass = [
                  "reminderRow",
                  overdue ? "reminderRow--overdue" : "",
                  today ? "reminderRow--today" : "",
                  reminder.status === "COMPLETED" ? "reminderRow--completed" : "",
                  reminder.status === "CANCELLED" ? "reminderRow--cancelled" : "",
                  activeHighlightId === reminder.id ? "reminderRow--highlight" : ""
                ].filter(Boolean).join(" ");
                const assigneeDisplay = reminder.assignees?.length
                  ? reminder.assignees.map((a) => a.fullName).join(", ")
                  : reminder.assignedToUserName ?? null;
                return (
                  <article key={reminder.id} className={rowClass} data-reminder-id={reminder.id}>
                    <div className="reminderRowMain">
                      <div className="reminderRowContent">
                        <div className="reminderRowTitleRow">
                          <span className="reminderRowTitle">{reminder.title}</span>
                          <span className={`statusBadge statusBadge--${reminder.status.toLowerCase()}`}>
                            {statusLabel(reminder.status)}
                          </span>
                          {overdue ? <span className="reminderOverdueBadge">{t("reminders.overdue")}</span> : null}
                          {today ? <span className="reminderTodayBadge">{t("reminders.dueToday")}</span> : null}
                        </div>
                        {reminder.description ? (
                          <p className="reminderRowDesc">{reminder.description}</p>
                        ) : null}
                        <div className="reminderRowMeta">
                          <span className={`reminderRowDue${overdue ? " reminderRowDue--overdue" : ""}${today ? " reminderRowDue--today" : ""}`}>
                            {formatDisplayDate(reminder.dueAt, language)}
                          </span>
                          {reminder.leadId ? (
                            <Link className="reminderRowLink" to={`/leads/${reminder.leadId}`}>
                              {t("reminders.linkedRepair")} #{reminder.leadId}
                            </Link>
                          ) : null}
                          {reminder.clientId ? (
                            <Link className="reminderRowLink" to={`/clients/${reminder.clientId}`}>
                              {t("reminders.client")} #{reminder.clientId}
                            </Link>
                          ) : null}
                          {assigneeDisplay ? (
                            <span className="reminderRowAssignees">{assigneeDisplay}</span>
                          ) : (
                            <span className="reminderRowAssignees">{t("reminders.unassigned")}</span>
                          )}
                        </div>
                      </div>
                      <div className="reminderRowActions">
                        {reminder.status === "OPEN" && canManageReminders ? (
                          <button
                            className="secondaryButton"
                            type="button"
                            onClick={() => handleStatusChange(reminder, "COMPLETED")}
                            disabled={statusUpdatingId === reminder.id}
                          >
                            {statusUpdatingId === reminder.id ? <Spinner label={t("common.saving")} /> : t("reminders.complete")}
                          </button>
                        ) : null}
                        {reminder.status === "COMPLETED" && canManageReminders ? (
                          <button
                            className="ghostButton"
                            type="button"
                            onClick={() => handleStatusChange(reminder, "OPEN")}
                            disabled={statusUpdatingId === reminder.id}
                          >
                            {t("reminders.reopen")}
                          </button>
                        ) : null}
                        {canManageReminders ? (
                          <button className="ghostButton" type="button" onClick={() => openEditForm(reminder)}>
                            {t("common.edit")}
                          </button>
                        ) : null}
                        {reminder.status === "OPEN" && canManageReminders ? (
                          <button
                            className="ghostButton"
                            type="button"
                            onClick={() => handleStatusChange(reminder, "CANCELLED")}
                            disabled={statusUpdatingId === reminder.id}
                          >
                            {t("reminders.cancelStatus")}
                          </button>
                        ) : null}
                        {canManageReminders ? (
                          <button
                            className="dangerButton"
                            type="button"
                            onClick={() => handleDelete(reminder)}
                            disabled={isDeletingId === reminder.id}
                          >
                            {isDeletingId === reminder.id ? t("common.deleting") : t("common.delete")}
                          </button>
                        ) : null}
                      </div>
                    </div>
                  </article>
                );
              })}
            </div>

            <div className="paginationBar">
              <span>
                {t("common.pageOf", {
                  page: (remindersPage?.page ?? 0) + 1,
                  total: remindersPage?.totalPages || 1
                })} — {t("common.resultsCount", { count: remindersPage?.totalElements ?? 0 })} {t("reminders.totalLabel")}
              </span>
              <div className="paginationActions">
                <button className="secondaryButton" type="button" disabled={remindersPage?.first || isLoading} onClick={() => loadReminders(page - 1)}>
                  {t("common.previous")}
                </button>
                <button className="secondaryButton" type="button" disabled={remindersPage?.last || isLoading} onClick={() => loadReminders(page + 1)}>
                  {t("common.next")}
                </button>
              </div>
            </div>
          </>
        )}
      </section>

      {/* ── Reminder form modal ── */}
      {isFormOpen ? (
        <div className="modalBackdrop" role="presentation" onMouseDown={closeForm}>
          <section
            className="modalPanel"
            role="dialog"
            aria-modal="true"
            aria-labelledby="reminder-form-title"
            onMouseDown={(event) => event.stopPropagation()}
          >
            <div className="modalHeader">
              <div>
                <p className="eyebrow">{formMode === "edit" ? t("reminders.editReminder") : t("reminders.newReminder")}</p>
                <h3 id="reminder-form-title">{formMode === "edit" ? t("reminders.editReminder") : t("reminders.addReminderTitle")}</h3>
              </div>
              <button className="iconButton" type="button" onClick={closeForm} aria-label={t("common.close")}>×</button>
            </div>
            <form className="entityForm" onSubmit={handleFormSubmit}>
              <FormError message={formError} />
              <EmployeeMultiSelect
                label={t("reminders.assignedEmployees")}
                selectedEmployees={selectedAssignees}
                loadOptions={searchEmployees}
                loadAllOptions={loadAllEmployees}
                onChange={handleAssigneesChange}
                placeholder={t("reminders.employeePlaceholder")}
                helperText={t("reminders.employeeHelper")}
              />
              <SearchableSelect<Client>
                label={t("reminders.client")}
                selectedItem={selectedClient}
                getKey={(client) => client.id}
                renderItem={formatClientOption}
                loadOptions={loadFormClientOptions}
                onSelect={handleClientSelect}
                onClear={handleClientClear}
                disabled={selectedAssignees.length === 0}
                placeholder={selectedAssignees.length > 0 ? t("leads.clientPlaceholder") : t("reminders.employeeFirstPlaceholder")}
                helperText={selectedAssignees.length > 0 ? t("reminders.clientHelper") : t("reminders.clientHelperDisabled")}
              />
              <SearchableSelect<Lead>
                label={t("reminders.lead")}
                selectedItem={selectedLead}
                getKey={(lead) => lead.id}
                renderItem={formatLeadOption}
                loadOptions={loadFormLeadOptions}
                onSelect={handleLeadSelect}
                onClear={handleLeadClear}
                disabled={selectedAssignees.length === 0 || !selectedClient}
                placeholder={selectedAssignees.length > 0 && selectedClient ? t("activities.leadPlaceholder") : t("reminders.client")}
                helperText={selectedAssignees.length > 0 && selectedClient ? t("reminders.leadHelperEnabled") : t("reminders.leadHelperDisabled")}
              />
              <label>
                <span>{t("reminders.titleLabel")} <span className="requiredMark">*</span></span>
                <input value={form.title} onChange={(event) => setFormValue("title", event.target.value)} required minLength={2} maxLength={160} />
              </label>
              <label className="fullSpan">
                {t("reminders.description")}
                <textarea value={form.description} onChange={(event) => setFormValue("description", event.target.value)} maxLength={2000} rows={5} />
              </label>
              <label>
                <span>{t("reminders.dueAt")} <span className="requiredMark">*</span></span>
                <input type="datetime-local" value={form.dueAt} onChange={(event) => setFormValue("dueAt", event.target.value)} required />
              </label>
              <div className="formActions">
                <button className="secondaryButton" type="button" onClick={closeForm} disabled={isSaving}>{t("common.cancel")}</button>
                <button className="primaryButton" type="submit" disabled={isSaving}>
                  {isSaving ? <Spinner label={t("common.saving")} /> : t("reminders.saveReminder")}
                </button>
              </div>
            </form>
          </section>
        </div>
      ) : null}
    </section>
  );

  function setFormValue(field: keyof ReminderFormState, value: string) {
    setForm((current) => ({ ...current, [field]: value }));
  }
}

// ── Helpers ───────────────────────────────────────────────
function isOverdue(reminder: Reminder) {
  return reminder.status === "OPEN" && new Date(reminder.dueAt).getTime() < Date.now();
}

function isDueTodayNotOverdue(reminder: Reminder) {
  if (reminder.status !== "OPEN") return false;
  const due = new Date(reminder.dueAt);
  if (due.getTime() < Date.now()) return false;
  const now = new Date();
  return due.getDate() === now.getDate() && due.getMonth() === now.getMonth() && due.getFullYear() === now.getFullYear();
}

function toReminderRequest(form: ReminderFormState, assignees: TeamUser[]): ReminderRequest {
  return {
    leadId: parseOptionalInteger(form.leadId),
    clientId: parseOptionalInteger(form.clientId),
    assignedToUserId: assignees[0]?.id ?? parseOptionalInteger(form.assignedToUserId),
    assigneeIds: assignees.map((employee) => employee.id),
    title: form.title,
    description: form.description,
    dueAt: new Date(form.dueAt).toISOString()
  };
}

function validateForm(form: ReminderFormState, t: (key: string) => string) {
  if (form.title.trim().length < 2) return t("reminders.titleValidation");
  if (!form.dueAt) return t("reminders.dueValidation");
  if (Number.isNaN(new Date(form.dueAt).getTime())) return t("reminders.dueValidation");
  if (!parseOptionalInteger(form.assignedToUserId)) return t("reminders.employeeValidation");
  if (!parseOptionalInteger(form.leadId) && !parseOptionalInteger(form.clientId)) return t("reminders.targetValidation");
  if (form.description.length > 2000) return t("reminders.descriptionTooLong");
  return null;
}

function parseOptionalInteger(value: string) {
  const trimmed = value.trim();
  if (!trimmed) return undefined;
  const parsed = Number.parseInt(trimmed, 10);
  return Number.isNaN(parsed) ? undefined : parsed;
}

function toDateTimeLocalValue(value: string) {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "";
  const offsetDate = new Date(date.getTime() - date.getTimezoneOffset() * 60_000);
  return offsetDate.toISOString().slice(0, 16);
}

function parseOptionalPositiveInteger(value: string | null) {
  if (!value) return undefined;
  const parsed = Number.parseInt(value, 10);
  if (Number.isNaN(parsed) || parsed <= 0) return undefined;
  return parsed;
}

function parseReminderStatus(value: string | null): ReminderStatus | "" {
  if (!value) return "";
  return statuses.includes(value as ReminderStatus) ? (value as ReminderStatus) : "";
}

function parseDueFilter(overdueValue: string | null, dueValue: string | null): DueFilter {
  if (dueValue === "today") return "today";
  if (overdueValue === "true") return "true";
  if (overdueValue === "false") return "false";
  return "";
}

function buildDueRange(filter: DueFilter) {
  if (filter === "true") return { overdue: true, dueFrom: undefined, dueTo: undefined };
  if (filter === "false") return { overdue: false, dueFrom: undefined, dueTo: undefined };
  if (filter === "today") {
    const now = new Date();
    const start = new Date(now.getFullYear(), now.getMonth(), now.getDate());
    const end = new Date(start);
    end.setDate(end.getDate() + 1);
    return { overdue: undefined, dueFrom: start.toISOString(), dueTo: end.toISOString() };
  }
  return { overdue: undefined, dueFrom: undefined, dueTo: undefined };
}

async function searchLeads(query: string, clientId?: number) {
  const response = await leadsApi.list({ search: query, clientId, page: 0, size: 10, sort: "updatedAt,desc" });
  return response.content;
}

async function searchClients(query: string) {
  const response = await clientsApi.list({ search: query, page: 0, size: 10, sort: "fullName,asc" });
  return response.content;
}

async function searchEmployeeClients(employeeIds: number[], query: string) {
  const pages = await Promise.all(
    employeeIds.map((employeeId) => usersApi.accessibleClients(employeeId, { search: query, page: 0, size: 10 }))
  );
  return uniqueById(pages.flatMap((page) => page.content)).slice(0, 10);
}

async function searchEmployeeLeads(employeeIds: number[], clientId: number, query: string) {
  const pages = await Promise.all(
    employeeIds.map((employeeId) => usersApi.accessibleLeads(employeeId, { clientId, search: query, page: 0, size: 10 }))
  );
  return uniqueById(pages.flatMap((page) => page.content)).slice(0, 10);
}

function formatLeadOption(lead: Lead) {
  return [lead.customerName, lead.deviceModel || lead.deviceType, lead.customerPhone].filter(Boolean).join(" · ");
}

function formatClientOption(client: Client) {
  return [client.fullName, client.phone, client.email].filter(Boolean).join(" · ");
}

async function searchEmployees(query: string) {
  const normalizedQuery = query.trim().toLowerCase();
  const users = await usersApi.list();
  return users
    .filter(isAssignableEmployee)
    .filter((employee) => {
      if (!normalizedQuery) return true;
      return [employee.fullName, employee.email, employee.role].some((value) => value.toLowerCase().includes(normalizedQuery));
    })
    .slice(0, 10);
}

async function loadAllEmployees() {
  const users = await usersApi.list();
  return users.filter(isAssignableEmployee);
}

function isAssignableEmployee(employee: TeamUser) {
  return employee.enabled && (employee.role === "OWNER" || employee.role === "MANAGER" || employee.role === "TECHNICIAN");
}

function parseReminderSort(value: string | null) {
  return reminderSortOptions.some((option) => option.value === value) ? value! : defaultReminderSort;
}

function toAssignedUsers(reminder: Reminder): TeamUser[] {
  if (reminder.assignees?.length) {
    return reminder.assignees.map((assignee) => ({
      id: assignee.id,
      fullName: assignee.fullName,
      email: assignee.email,
      role: assignee.role as TeamUser["role"],
      enabled: true,
      telegramLinked: assignee.telegramLinked,
      telegramInvitePending: false,
      createdAt: "",
      updatedAt: ""
    }));
  }
  if (!reminder.assignedToUserId || !reminder.assignedToUserName || !reminder.assignedToUserEmail || !reminder.assignedToUserRole) {
    return [];
  }
  return [{
    id: reminder.assignedToUserId,
    fullName: reminder.assignedToUserName,
    email: reminder.assignedToUserEmail,
    role: reminder.assignedToUserRole as TeamUser["role"],
    enabled: true,
    telegramLinked: false,
    telegramInvitePending: false,
    createdAt: "",
    updatedAt: ""
  }];
}

function uniqueById<T extends { id: number }>(items: T[]) {
  return Array.from(new Map(items.map((item) => [item.id, item])).values());
}

function toErrorMessage(error: unknown) {
  if (error instanceof ApiError) {
    if (error.details?.length) return error.details.map((detail) => `${detail.field}: ${detail.message}`).join(" ");
    return error.message;
  }
  if (error instanceof Error) return error.message;
  return "Something went wrong. Please try again.";
}

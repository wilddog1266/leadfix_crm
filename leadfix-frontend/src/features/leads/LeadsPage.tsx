import { FormEvent, useEffect, useMemo, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { useSearchParams } from "react-router-dom";
import { clientsApi } from "../../shared/api/clients";
import { ApiError } from "../../shared/api/client";
import { devicesApi } from "../../shared/api/devices";
import { leadsApi } from "../../shared/api/leads";
import { usersApi } from "../../shared/api/users";
import { EmployeeMultiSelect } from "../../shared/components/EmployeeMultiSelect";
import { FormError } from "../../shared/components/FormError";
import { SearchableSelect } from "../../shared/components/SearchableSelect";
import { Spinner } from "../../shared/components/Spinner";
import { useAuth } from "../../shared/hooks/useAuth";
import { formatDisplayCurrency, formatDisplayDate, getStatusLabel } from "../../shared/i18n/display";
import { useLanguage } from "../../shared/i18n/LanguageContext";
import { useTelegramActionFeedback } from "../../shared/telegram/useTelegramActionFeedback";
import type { Client } from "../../shared/types/client";
import type { Device } from "../../shared/types/device";
import type { Lead, LeadPage, LeadRequest, LeadStatus } from "../../shared/types/lead";
import type { TeamUser } from "../../shared/types/user";
import { downloadBlob } from "../../shared/utils/download";

type FormMode = "create" | "edit";
type ViewMode = "list" | "board";

type LeadFormState = {
  clientId: string;
  deviceId: string;
  assignedToUserId: string;
  customerName: string;
  customerPhone: string;
  deviceType: string;
  deviceModel: string;
  problemDescription: string;
  source: string;
  estimatedPrice: string;
  finalPrice: string;
  diagnosis: string;
  workPerformed: string;
  technicianNotes: string;
};

const pageSize = 10;
const boardPageSize = 100;
const defaultLeadSort = "createdAt,desc";

const statuses: LeadStatus[] = [
  "NEW",
  "RECEIVED",
  "DIAGNOSIS",
  "IN_PROGRESS",
  "WAITING_PARTS",
  "READY",
  "COMPLETED",
  "CANCELLED"
];

const emptyForm: LeadFormState = {
  clientId: "",
  deviceId: "",
  assignedToUserId: "",
  customerName: "",
  customerPhone: "",
  deviceType: "",
  deviceModel: "",
  problemDescription: "",
  source: "",
  estimatedPrice: "",
  finalPrice: "",
  diagnosis: "",
  workPerformed: "",
  technicianNotes: ""
};

const emptyStatusCounts = Object.fromEntries(statuses.map((status) => [status, 0])) as Record<LeadStatus, number>;
const leadSortOptions = [
  { value: "createdAt,desc", labelKey: "common.sortNewestFirst" },
  { value: "createdAt,asc", labelKey: "common.sortOldestFirst" },
  { value: "updatedAt,desc", labelKey: "common.sortUpdatedNewest" },
  { value: "updatedAt,asc", labelKey: "common.sortUpdatedOldest" }
] as const;

export function LeadsPage() {
  const { user } = useAuth();
  const { language, t } = useLanguage();
  const { impact, success } = useTelegramActionFeedback();
  const canManageLeads = user?.role === "OWNER" || user?.role === "MANAGER";
  const [searchParams, setSearchParams] = useSearchParams();
  const [leadsPage, setLeadsPage] = useState<LeadPage | null>(null);
  const [searchInput, setSearchInput] = useState("");
  const [sourceInput, setSourceInput] = useState("");
  const [filterClient, setFilterClient] = useState<Client | null>(null);
  const [activeSearch, setActiveSearch] = useState("");
  const [activeSource, setActiveSource] = useState("");
  const [activeClientId, setActiveClientId] = useState<number | undefined>();
  const [statusFilter, setStatusFilter] = useState<LeadStatus | "">("");
  const [activeSort, setActiveSort] = useState(defaultLeadSort);
  const [summaryCounts, setSummaryCounts] = useState<Record<LeadStatus, number>>(emptyStatusCounts);
  const [viewMode, setViewMode] = useState<ViewMode>("list");
  const [page, setPage] = useState(0);
  const [isLoading, setIsLoading] = useState(true);
  const [isSaving, setIsSaving] = useState(false);
  const [isDeletingId, setIsDeletingId] = useState<number | null>(null);
  const [statusUpdatingId, setStatusUpdatingId] = useState<number | null>(null);
  const [isExporting, setIsExporting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [formMode, setFormMode] = useState<FormMode>("create");
  const [editingLead, setEditingLead] = useState<Lead | null>(null);
  const [isFormOpen, setIsFormOpen] = useState(false);
  const [form, setForm] = useState<LeadFormState>(emptyForm);
  const [selectedClient, setSelectedClient] = useState<Client | null>(null);
  const [selectedDevice, setSelectedDevice] = useState<Device | null>(null);
  const [clientDevices, setClientDevices] = useState<Device[]>([]);
  const [selectedAssignees, setSelectedAssignees] = useState<TeamUser[]>([]);

  const debounceRef = useRef<ReturnType<typeof setTimeout>>();
  const latestFiltersRef = useRef({
    search: "",
    source: "",
    clientId: undefined as number | undefined,
    status: "" as LeadStatus | "",
    sort: defaultLeadSort
  });
  latestFiltersRef.current = {
    search: searchInput,
    source: sourceInput,
    clientId: filterClient?.id,
    status: statusFilter,
    sort: activeSort
  };

  async function loadLeads(
    nextPage = page,
    nextViewMode = viewMode,
    filters = {
      search: activeSearch,
      source: activeSource,
      clientId: activeClientId,
      status: statusFilter,
      sort: activeSort
    }
  ) {
    setIsLoading(true);
    setError(null);

    try {
      const response = await leadsApi.list({
        search: filters.search,
        source: filters.source,
        clientId: filters.clientId,
        status: filters.status,
        sort: filters.sort,
        page: nextPage,
        size: nextViewMode === "board" ? boardPageSize : pageSize
      });
      setLeadsPage(response);
      setPage(response.page);
    } catch (loadError) {
      setError(toErrorMessage(loadError));
    } finally {
      setIsLoading(false);
    }
  }

  async function loadLeadSummaryCounts(filters: {
    search: string;
    source: string;
    clientId?: number;
  }) {
    try {
      const counts = await Promise.all(
        statuses.map(async (status) => {
          const response = await leadsApi.list({
            search: filters.search,
            source: filters.source,
            clientId: filters.clientId,
            status,
            page: 0,
            size: 1
          });

          return [status, response.totalElements] as const;
        })
      );

      setSummaryCounts(Object.fromEntries(counts) as Record<LeadStatus, number>);
    } catch {
      setSummaryCounts(emptyStatusCounts);
    }
  }

  async function refreshLeadsData(
    nextPage = page,
    nextViewMode = viewMode,
    filters = {
      search: activeSearch,
      source: activeSource,
      clientId: activeClientId,
      status: statusFilter,
      sort: activeSort
    }
  ) {
    await Promise.all([
      loadLeads(nextPage, nextViewMode, filters),
      loadLeadSummaryCounts({
        search: filters.search,
        source: filters.source,
        clientId: filters.clientId
      })
    ]);
  }

  useEffect(() => {
    clearTimeout(debounceRef.current);
    const nextSearch = searchParams.get("search")?.trim() ?? "";
    const nextSource = searchParams.get("source")?.trim() ?? "";
    const nextStatus = parseLeadStatus(searchParams.get("status"));
    const nextClientId = parseOptionalPositiveInteger(searchParams.get("clientId"));
    const nextSort = parseLeadSort(searchParams.get("sort"));

    setSearchInput(nextSearch);
    setSourceInput(nextSource);
    setActiveSearch(nextSearch);
    setActiveSource(nextSource);
    setActiveClientId(nextClientId);
    setStatusFilter(nextStatus);
    setActiveSort(nextSort);
    setPage(0);
    void refreshLeadsData(0, viewMode, {
      search: nextSearch,
      source: nextSource,
      clientId: nextClientId,
      status: nextStatus,
      sort: nextSort
    });
    void hydrateFilterClient(nextClientId);
  }, [searchParams]);

  const leadsByStatus = useMemo(() => {
    const groups = statuses.reduce(
      (accumulator, status) => ({
        ...accumulator,
        [status]: []
      }),
      {} as Record<LeadStatus, Lead[]>
    );

    leadsPage?.content.forEach((lead) => {
      groups[lead.status].push(lead);
    });
    return groups;
  }, [leadsPage]);

  function handleSearchChange(value: string) {
    setSearchInput(value);
    clearTimeout(debounceRef.current);
    debounceRef.current = setTimeout(() => {
      const f = latestFiltersRef.current;
      updateLeadFilters({
        search: f.search.trim(),
        source: f.source.trim(),
        clientId: f.clientId,
        status: f.status,
        sort: f.sort
      });
    }, 400);
  }

  function handleSourceChange(value: string) {
    setSourceInput(value);
    clearTimeout(debounceRef.current);
    debounceRef.current = setTimeout(() => {
      const f = latestFiltersRef.current;
      updateLeadFilters({
        search: f.search.trim(),
        source: f.source.trim(),
        clientId: f.clientId,
        status: f.status,
        sort: f.sort
      });
    }, 400);
  }

  function handleStatusFilterChange(nextStatus: LeadStatus | "") {
    clearTimeout(debounceRef.current);
    setStatusFilter(nextStatus);
    const f = latestFiltersRef.current;
    updateLeadFilters({
      search: f.search.trim(),
      source: f.source.trim(),
      clientId: f.clientId,
      status: nextStatus,
      sort: f.sort
    });
  }

  function handleSortChange(nextSort: string) {
    clearTimeout(debounceRef.current);
    setActiveSort(nextSort);
    const f = latestFiltersRef.current;
    updateLeadFilters({
      search: f.search.trim(),
      source: f.source.trim(),
      clientId: f.clientId,
      status: f.status,
      sort: nextSort
    });
  }

  function clearFilters() {
    clearTimeout(debounceRef.current);
    setSearchInput("");
    setSourceInput("");
    setFilterClient(null);
    setStatusFilter("");
    setActiveSort(defaultLeadSort);
    updateLeadFilters({ search: "", source: "", clientId: undefined, status: "", sort: defaultLeadSort });
  }

  async function hydrateFilterClient(clientId?: number) {
    if (!clientId) {
      setFilterClient(null);
      return;
    }

    try {
      setFilterClient(await clientsApi.get(clientId));
    } catch {
      setFilterClient(null);
    }
  }

  function updateLeadFilters(filters: {
    search: string;
    source: string;
    clientId?: number;
    status: LeadStatus | "";
    sort: string;
  }) {
    const nextParams = new URLSearchParams();

    if (filters.search) {
      nextParams.set("search", filters.search);
    }
    if (filters.source) {
      nextParams.set("source", filters.source);
    }
    if (filters.clientId) {
      nextParams.set("clientId", String(filters.clientId));
    }
    if (filters.status) {
      nextParams.set("status", filters.status);
    }
    if (filters.sort !== defaultLeadSort) {
      nextParams.set("sort", filters.sort);
    }

    setSearchParams(nextParams);
  }

  function handleStatusSummaryClick(status: LeadStatus) {
    clearTimeout(debounceRef.current);
    const f = latestFiltersRef.current;
    updateLeadFilters({
      search: f.search.trim(),
      source: f.source.trim(),
      clientId: f.clientId,
      status,
      sort: f.sort
    });
  }

  function handleViewModeChange(nextMode: ViewMode) {
    if (nextMode === viewMode) {
      return;
    }

    setViewMode(nextMode);
    setPage(0);
    loadLeads(0, nextMode);
  }

  async function handleExportCsv() {
    setIsExporting(true);
    setError(null);

    try {
      const blob = await leadsApi.exportCsv({
        search: activeSearch,
        source: activeSource,
        clientId: activeClientId,
        status: statusFilter,
        sort: activeSort
      });
      downloadBlob(blob, "leadfix-leads.csv");
    } catch (exportError) {
      setError(toErrorMessage(exportError));
    } finally {
      setIsExporting(false);
    }
  }

  async function loadClientDevices(clientId: number) {
    try {
      setClientDevices(await devicesApi.listForClient(clientId));
    } catch {
      setClientDevices([]);
    }
  }

  function openCreateForm() {
    setFormMode("create");
    setEditingLead(null);
    setForm(emptyForm);
    setSelectedClient(null);
    setSelectedDevice(null);
    setClientDevices([]);
    setSelectedAssignees([]);
    setFormError(null);
    setIsFormOpen(true);
  }

  function openEditForm(lead: Lead) {
    setFormMode("edit");
    setEditingLead(lead);
    setForm({
      clientId: lead.clientId ? String(lead.clientId) : "",
      deviceId: lead.deviceId ? String(lead.deviceId) : "",
      assignedToUserId: lead.assignedToUserId ? String(lead.assignedToUserId) : "",
      customerName: lead.customerName,
      customerPhone: lead.customerPhone,
      deviceType: lead.deviceType,
      deviceModel: lead.deviceModel ?? "",
      problemDescription: lead.problemDescription,
      source: lead.source ?? "",
      estimatedPrice: lead.estimatedPrice === null ? "" : String(lead.estimatedPrice),
      finalPrice: lead.finalPrice === null ? "" : String(lead.finalPrice),
      diagnosis: lead.diagnosis ?? "",
      workPerformed: lead.workPerformed ?? "",
      technicianNotes: lead.technicianNotes ?? ""
    });
    setSelectedClient(null);
    setSelectedDevice(null);
    setClientDevices([]);
    setSelectedAssignees(toAssignedUsers(lead));
    if (lead.clientId) {
      void hydrateSelectedClient(lead.clientId);
      void hydrateEditDevices(lead.clientId, lead.deviceId ?? null);
    }
    setFormError(null);
    setIsFormOpen(true);
  }

  async function hydrateSelectedClient(clientId: number) {
    try {
      setSelectedClient(await clientsApi.get(clientId));
    } catch {
      setSelectedClient(null);
    }
  }

  async function hydrateEditDevices(clientId: number, deviceId: number | null) {
    try {
      const devices = await devicesApi.listForClient(clientId);
      setClientDevices(devices);
      if (deviceId) {
        const found = devices.find((d) => d.id === deviceId);
        if (found) setSelectedDevice(found);
      }
    } catch {
      setClientDevices([]);
    }
  }

  function handleClientSelect(client: Client) {
    setSelectedClient(client);
    setSelectedDevice(null);
    setClientDevices([]);
    setForm((current) => ({
      ...current,
      clientId: String(client.id),
      deviceId: "",
      customerName: client.fullName,
      customerPhone: client.phone
    }));
    void loadClientDevices(client.id);
  }

  function handleClientClear() {
    setSelectedClient(null);
    setSelectedDevice(null);
    setClientDevices([]);
    setForm((current) => ({
      ...current,
      clientId: "",
      deviceId: "",
      customerName: "",
      customerPhone: ""
    }));
  }

  function handleDeviceSelect(deviceId: string) {
    const device = clientDevices.find((d) => String(d.id) === deviceId) ?? null;
    setSelectedDevice(device);
    setForm((current) => ({
      ...current,
      deviceId,
      deviceType: device ? device.displayName : current.deviceType
    }));
  }

  function closeForm() {
    if (isSaving) {
      return;
    }

    setIsFormOpen(false);
    setEditingLead(null);
    setForm(emptyForm);
    setSelectedClient(null);
    setSelectedDevice(null);
    setClientDevices([]);
    setSelectedAssignees([]);
    setFormError(null);
  }

  async function handleFormSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setFormError(null);

    const validationError = validateForm(form, t);
    if (validationError) {
      setFormError(validationError);
      return;
    }

    setIsSaving(true);
    try {
      const request = toLeadRequest(form, selectedAssignees);

      if (formMode === "edit" && editingLead) {
        await leadsApi.update(editingLead.id, request);
      } else {
        await leadsApi.create(request);
      }

      success();
      closeForm();
      await refreshLeadsData(formMode === "create" ? 0 : page);
    } catch (saveError) {
      setFormError(toErrorMessage(saveError));
    } finally {
      setIsSaving(false);
    }
  }

  async function handleStatusChange(lead: Lead, status: LeadStatus) {
    if (lead.status === status) {
      return;
    }

    setStatusUpdatingId(lead.id);
    setError(null);

    try {
      await leadsApi.updateStatus(lead.id, status);
      impact("light");
      await refreshLeadsData(page);
    } catch (statusError) {
      setError(toErrorMessage(statusError));
    } finally {
      setStatusUpdatingId(null);
    }
  }

  async function handleDelete(lead: Lead) {
    const confirmed = window.confirm(t("leads.confirmDelete", { name: lead.customerName }));
    if (!confirmed) {
      return;
    }

    setIsDeletingId(lead.id);
    setError(null);

    try {
      await leadsApi.delete(lead.id);
      const nextPage = leadsPage && leadsPage.content.length === 1 && page > 0 ? page - 1 : page;
      await refreshLeadsData(nextPage);
    } catch (deleteError) {
      setError(toErrorMessage(deleteError));
    } finally {
      setIsDeletingId(null);
    }
  }

  const hasLeads = Boolean(leadsPage?.content.length);
  const hasActiveFilters = Boolean(
    searchInput.trim() || sourceInput.trim() || filterClient || statusFilter || activeSort !== defaultLeadSort
  );
  const statusLabel = (status: LeadStatus) => getStatusLabel(status, language);

  return (
    <section className="pageStack">
      {/* ── Header ── */}
      <div className="cockpitHeader">
        <div className="cockpitHeaderLeft">
          <p className="eyebrow">{t("leads.repairOrder")}</p>
          <h2 className="cockpitGreeting">{t("leads.title")}</h2>
        </div>
        {canManageLeads ? (
          <div className="pageHeaderActions">
            <button className="secondaryButton" type="button" onClick={handleExportCsv} disabled={isExporting}>
              {isExporting ? t("common.exporting") : t("common.exportCsv")}
            </button>
            <button className="primaryButton" type="button" onClick={openCreateForm}>
              {t("leads.addLead")}
            </button>
          </div>
        ) : null}
      </div>

      {/* ── Status strip ── */}
      <div className="cockpitStatusGrid" aria-label="Lead status summary">
        {statuses.map((status) => (
          <button
            className={`cockpitStatusCard cockpitStatusCard--${status.toLowerCase()}${statusFilter === status ? " cockpitStatusCard--active" : ""}`}
            key={status}
            type="button"
            onClick={() => handleStatusSummaryClick(status)}
          >
            <span className="cockpitStatusCount">{summaryCounts[status]}</span>
            <span className="cockpitStatusLabel">{statusLabel(status)}</span>
          </button>
        ))}
      </div>

      {/* ── Workspace panel ── */}
      <section className="cockpitPanel">
        {/* View toggle + toolbar */}
        <div className="roWorkspaceHeader">
          <div className="viewToggle" aria-label="Lead view mode">
            <button
              type="button"
              className={viewMode === "list" ? "active" : ""}
              onClick={() => handleViewModeChange("list")}
              aria-pressed={viewMode === "list"}
            >
              {t("leads.list")}
            </button>
            <button
              type="button"
              className={viewMode === "board" ? "active" : ""}
              onClick={() => handleViewModeChange("board")}
              aria-pressed={viewMode === "board"}
            >
              {t("leads.board")}
            </button>
          </div>
          {hasActiveFilters ? (
            <button className="ghostButton" type="button" onClick={clearFilters}>
              {t("common.clear")}
            </button>
          ) : null}
        </div>

        <div className="toolbar leadsToolbar filterToolbar">
          <label className="searchField">
            {t("common.search")}
            <input
              value={searchInput}
              onChange={(event) => handleSearchChange(event.target.value)}
              placeholder={t("leads.filterSearchPlaceholder")}
            />
          </label>
          <label className="compactField">
            {t("leads.status")}
            <select value={statusFilter} onChange={(event) => handleStatusFilterChange(event.target.value as LeadStatus | "")}>
              <option value="">{t("common.all")}</option>
              {statuses.map((status) => (
                <option key={status} value={status}>
                  {statusLabel(status)}
                </option>
              ))}
            </select>
          </label>
          <label className="compactField">
            {t("leads.source")}
            <input value={sourceInput} onChange={(event) => handleSourceChange(event.target.value)} placeholder={t("leads.filterSourcePlaceholder")} />
          </label>
          <div className="compactField compactField--selector">
            <SearchableSelect<Client>
              label={t("leads.client")}
              selectedItem={filterClient}
              getKey={(client) => client.id}
              renderItem={formatClientOption}
              loadOptions={searchClients}
              onSelect={(client) => {
                clearTimeout(debounceRef.current);
                setFilterClient(client);
                const f = latestFiltersRef.current;
                updateLeadFilters({
                  search: f.search.trim(),
                  source: f.source.trim(),
                  clientId: client.id,
                  status: f.status,
                  sort: f.sort
                });
              }}
              onClear={() => {
                clearTimeout(debounceRef.current);
                setFilterClient(null);
                const f = latestFiltersRef.current;
                updateLeadFilters({
                  search: f.search.trim(),
                  source: f.source.trim(),
                  clientId: undefined,
                  status: f.status,
                  sort: f.sort
                });
              }}
              placeholder={t("clients.searchPlaceholder")}
            />
          </div>
          <label className="compactField">
            {t("common.sort")}
            <select value={activeSort} onChange={(event) => handleSortChange(event.target.value)}>
              {leadSortOptions.map((option) => (
                <option key={option.value} value={option.value}>
                  {t(option.labelKey)}
                </option>
              ))}
            </select>
          </label>
        </div>

        {error ? (
          <div className="dashboardError tableError" role="alert">
            <div>
              <h3>{t("leads.loadError")}</h3>
              <p>{error}</p>
            </div>
            <button className="secondaryButton" type="button" onClick={() => loadLeads(page)}>
              {t("common.tryAgain")}
            </button>
          </div>
        ) : null}

        {isLoading ? (
          <div className="dashboardLoading">
            <Spinner label={t("leads.loading")} />
          </div>
        ) : !hasLeads ? (
          <div className="roEmptyState">
            <div className="roEmptyIcon">{hasActiveFilters ? "?" : "+"}</div>
            <h3>{hasActiveFilters ? t("leads.emptyFilteredTitle") : t("leads.emptyTitle")}</h3>
            <p>{hasActiveFilters ? t("leads.emptyFilteredDescription") : t("leads.emptyDescription")}</p>
          </div>
        ) : viewMode === "board" ? (
          <div className="roBoardWrap">
            <div className="roBoard" aria-label="Lead status board">
              {statuses.map((status) => {
                const statusLeads = leadsByStatus[status];
                return (
                  <section className="roBoardCol" key={status}>
                    <div className={`roBoardColHeader roBoardColHeader--${status.toLowerCase()}`}>
                      <span>{statusLabel(status)}</span>
                      <span className="roBoardColHeaderCount">{statusLeads.length}</span>
                    </div>

                    {statusLeads.length === 0 ? (
                      <div className="roBoardEmpty">{t("leads.noLeadsInStage")}</div>
                    ) : (
                      <div className="roBoardCards">
                        {statusLeads.map((lead) => (
                          <article className="roBoardCard" key={lead.id}>
                            <Link className="roBoardCardLink" to={`/leads/${lead.id}`}>
                              <span className="roBoardCardDevice">{formatDevice(lead)}</span>
                              <span className="roBoardCardClient">{lead.customerName}</span>
                              {lead.problemDescription ? (
                                <span className="roBoardCardProblem">{lead.problemDescription}</span>
                              ) : null}
                            </Link>
                            <div className="roBoardCardFooter">
                              <span className="roBoardCardPrice">
                                {formatBoardPrice(lead, language, t)}
                              </span>
                              <Link className="detailsLinkButton detailsLinkButton--compact" to={`/leads/${lead.id}`}>
                                <span>{t("common.open")}</span>
                                <span aria-hidden="true">→</span>
                              </Link>
                            </div>
                            <span className="roBoardCardDate">
                              {formatDisplayDate(lead.updatedAt, language, { dateStyle: "short" })}
                            </span>
                            {lead.assignees?.length ? (
                              <div className="roBoardCardAssignees">
                                {lead.assignees.map((a) => (
                                  <span key={a.id} className="roBoardCardAssignee">{a.fullName.split(" ")[0]}</span>
                                ))}
                              </div>
                            ) : null}
                            <label className="kanbanMoveControl">
                              {t("leads.moveTo")}
                              <select
                                value={lead.status}
                                disabled={statusUpdatingId === lead.id}
                                onChange={(event) => handleStatusChange(lead, event.target.value as LeadStatus)}
                                aria-label={`Move ${lead.customerName}`}
                              >
                                {statuses.map((nextStatus) => (
                                  <option key={nextStatus} value={nextStatus}>
                                    {statusLabel(nextStatus)}
                                  </option>
                                ))}
                              </select>
                            </label>
                          </article>
                        ))}
                      </div>
                    )}
                  </section>
                );
              })}
            </div>
          </div>
        ) : (
          <>
            <div className="roListItems">
              {leadsPage?.content.map((lead) => {
                const urgency = getUrgencyIndicator(lead);
                return (
                  <article className={`roListItem roListItem--${lead.status.toLowerCase()}`} key={lead.id}>
                    <div className="roListItemMain">
                      <div className="roListItemTop">
                        <span className="roListItemDeviceStrong">{formatDevice(lead)}</span>
                        <span className={`statusBadge statusBadge--${lead.status.toLowerCase()}`}>
                          {statusLabel(lead.status)}
                        </span>
                        {urgency ? (
                          <span className={`roListItemUrgency roListItemUrgency--${urgency.type}`}>
                            {urgency.label}
                          </span>
                        ) : null}
                      </div>
                      <div className="roListItemCustomer">
                        <Link className="roListItemName" to={`/leads/${lead.id}`}>
                          {lead.customerName}
                        </Link>
                        <span className="roListItemPhone">{lead.customerPhone}</span>
                      </div>
                      {lead.problemDescription ? (
                        <div className="roListItemMeta">
                          <span className="roListItemProblem">{lead.problemDescription}</span>
                        </div>
                      ) : null}
                      <div className="roListItemBottom">
                        {lead.assignees?.length ? (
                          <span className="roListItemAssignees">
                            {lead.assignees.map((a) => a.fullName.split(" ")[0]).join(", ")}
                          </span>
                        ) : null}
                        {lead.effectivePrice !== null ? (
                          <span className="roListItemPrice">{formatCurrency(lead.effectivePrice, language)}</span>
                        ) : null}
                        <span className="roListItemDate">{formatDisplayDate(lead.updatedAt, language, { dateStyle: "short" })}</span>
                      </div>
                    </div>
                    <div className="roListItemActions">
                      <Link className="detailsLinkButton" to={`/leads/${lead.id}`}>
                        <span>{t("leads.openOrder")}</span>
                        <span aria-hidden="true">→</span>
                      </Link>
                      <select
                        className="roListItemStatusSelect"
                        value={lead.status}
                        disabled={statusUpdatingId === lead.id}
                        onChange={(event) => handleStatusChange(lead, event.target.value as LeadStatus)}
                        aria-label={`Change status for ${lead.customerName}`}
                      >
                        {statuses.map((status) => (
                          <option key={status} value={status}>
                            {statusLabel(status)}
                          </option>
                        ))}
                      </select>
                      {canManageLeads ? (
                        <div className="roListItemButtons">
                          <button className="ghostButton" type="button" onClick={() => openEditForm(lead)}>
                            {t("common.edit")}
                          </button>
                          <button
                            className="dangerButton"
                            type="button"
                            onClick={() => handleDelete(lead)}
                            disabled={isDeletingId === lead.id}
                          >
                            {isDeletingId === lead.id ? t("common.deleting") : t("common.delete")}
                          </button>
                        </div>
                      ) : null}
                    </div>
                  </article>
                );
              })}
            </div>

            <div className="paginationBar">
              <span>
                {t("common.pageOf", {
                  page: (leadsPage?.page ?? 0) + 1,
                  total: leadsPage?.totalPages || 1
                })} - {t("common.resultsCount", { count: leadsPage?.totalElements ?? 0 })} {t("leads.totalLabel")}
              </span>
              <div className="paginationActions">
                <button
                  className="secondaryButton"
                  type="button"
                  disabled={leadsPage?.first || isLoading}
                  onClick={() => loadLeads(page - 1)}
                >
                  {t("common.previous")}
                </button>
                <button
                  className="secondaryButton"
                  type="button"
                  disabled={leadsPage?.last || isLoading}
                  onClick={() => loadLeads(page + 1)}
                >
                  {t("common.next")}
                </button>
              </div>
            </div>
          </>
        )}
      </section>

      {isFormOpen ? (
        <div className="modalBackdrop" role="presentation" onMouseDown={closeForm}>
          <section
            className="modalPanel"
            role="dialog"
            aria-modal="true"
            aria-labelledby="lead-form-title"
            onMouseDown={(event) => event.stopPropagation()}
          >
            <div className="modalHeader">
              <div>
                <p className="eyebrow">{formMode === "edit" ? t("leads.editOrder") : t("leads.newOrder")}</p>
                <h3 id="lead-form-title">{formMode === "edit" ? t("leads.editLead") : t("leads.addLeadTitle")}</h3>
              </div>
              <button className="iconButton" type="button" onClick={closeForm} aria-label={t("common.close")}>
                x
              </button>
            </div>

            <form className="entityForm" onSubmit={handleFormSubmit}>
              <FormError message={formError} />

              <SearchableSelect<Client>
                label={t("leads.client")}
                selectedItem={selectedClient}
                getKey={(client) => client.id}
                renderItem={formatClientOption}
                loadOptions={searchClients}
                onSelect={handleClientSelect}
                onClear={handleClientClear}
                placeholder={t("leads.clientPlaceholder")}
                helperText={t("leads.clientHelper")}
              />

              {selectedClient && clientDevices.length > 0 ? (
                <label>
                  {t("clients.selectDevice")}
                  <select value={form.deviceId} onChange={(e) => handleDeviceSelect(e.target.value)}>
                    <option value="">{t("clients.noDevice")}</option>
                    {clientDevices.map((device) => (
                      <option key={device.id} value={String(device.id)}>
                        {device.displayName}
                        {device.serialNumber ? ` (SN: ${device.serialNumber})` : ""}
                        {device.imei ? ` (IMEI: ${device.imei})` : ""}
                      </option>
                    ))}
                  </select>
                  {selectedDevice ? (
                    <span className="helperText">
                      {[selectedDevice.category, selectedDevice.color].filter(Boolean).join(" · ")}
                      {" "}· {t("clients.deviceRepairs", { count: selectedDevice.repairCount })}
                    </span>
                  ) : null}
                </label>
              ) : null}

              <label>
                <span>{t("leads.customerName")} <span className="requiredMark">*</span></span>
                <input
                  value={form.customerName}
                  onChange={(event) => setFormValue("customerName", event.target.value)}
                  required
                  minLength={2}
                  maxLength={120}
                />
              </label>

              <label>
                <span>{t("leads.customerPhone")} <span className="requiredMark">*</span></span>
                <input
                  value={form.customerPhone}
                  onChange={(event) => setFormValue("customerPhone", event.target.value)}
                  required
                  minLength={5}
                  maxLength={30}
                />
              </label>

              <label>
                <span>{t("leads.deviceType")} <span className="requiredMark">*</span></span>
                <input
                  value={form.deviceType}
                  onChange={(event) => setFormValue("deviceType", event.target.value)}
                  required
                  minLength={2}
                  maxLength={80}
                />
                {selectedClient && !form.deviceId ? (
                  <span className="helperText">{t("leads.deviceAutoHint")}</span>
                ) : null}
              </label>

              <label>
                {t("leads.deviceModel")}
                <input
                  value={form.deviceModel}
                  onChange={(event) => setFormValue("deviceModel", event.target.value)}
                  maxLength={120}
                />
              </label>

              <label>
                {t("leads.source")}
                <input value={form.source} onChange={(event) => setFormValue("source", event.target.value)} maxLength={80} />
              </label>

              <EmployeeMultiSelect
                label={t("leads.assignedEmployees")}
                selectedEmployees={selectedAssignees}
                loadOptions={searchEmployees}
                loadAllOptions={loadAllEmployees}
                onChange={(employees) => {
                  setSelectedAssignees(employees);
                  setFormValue("assignedToUserId", employees[0] ? String(employees[0].id) : "");
                }}
                placeholder={t("leads.assignedEmployeePlaceholder")}
                helperText={t("leads.assignedEmployeeHelper")}
              />

              <label>
                {t("leads.estimatedPrice")}
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  value={form.estimatedPrice}
                  onChange={(event) => setFormValue("estimatedPrice", event.target.value)}
                />
              </label>

              <label>
                {t("leads.finalPrice")}
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  value={form.finalPrice}
                  onChange={(event) => setFormValue("finalPrice", event.target.value)}
                />
              </label>

              <label className="fullSpan">
                <span>{t("leads.problemDescription")} <span className="requiredMark">*</span></span>
                <textarea
                  value={form.problemDescription}
                  onChange={(event) => setFormValue("problemDescription", event.target.value)}
                  required
                  minLength={5}
                  maxLength={2000}
                  rows={5}
                />
                <span className="helperText">{t("leads.problemHelper")}</span>
              </label>

              <div className="formActions">
                <button className="secondaryButton" type="button" onClick={closeForm} disabled={isSaving}>
                  {t("common.cancel")}
                </button>
                <button className="primaryButton" type="submit" disabled={isSaving}>
                  {isSaving ? <Spinner label={t("common.saving")} /> : t("leads.saveLead")}
                </button>
              </div>
            </form>
          </section>
        </div>
      ) : null}
    </section>
  );

  function setFormValue(field: keyof LeadFormState, value: string) {
    setForm((current) => ({ ...current, [field]: value }));
  }
}

function toLeadRequest(form: LeadFormState, assignees: TeamUser[]): LeadRequest {
  return {
    clientId: parseOptionalInteger(form.clientId),
    deviceId: parseOptionalInteger(form.deviceId),
    assignedToUserId: assignees[0]?.id ?? parseOptionalInteger(form.assignedToUserId),
    assigneeIds: assignees.map((employee) => employee.id),
    customerName: form.customerName,
    customerPhone: form.customerPhone,
    deviceType: form.deviceType,
    deviceModel: form.deviceModel,
    problemDescription: form.problemDescription,
    source: form.source,
    estimatedPrice: parseOptionalPrice(form.estimatedPrice),
    finalPrice: parseOptionalPrice(form.finalPrice),
    diagnosis: form.diagnosis,
    workPerformed: form.workPerformed,
    technicianNotes: form.technicianNotes
  };
}

function validateForm(form: LeadFormState, t: (key: string) => string) {
  if (form.customerName.trim().length < 2) {
    return t("leads.customerNameValidation");
  }

  if (form.customerPhone.trim().length < 5) {
    return t("leads.customerPhoneValidation");
  }

  if (form.deviceType.trim().length < 2) {
    return t("leads.deviceTypeValidation");
  }

  if (form.problemDescription.trim().length < 5) {
    return t("leads.problemValidation");
  }

  if (hasNegativeValue(form.estimatedPrice) || hasNegativeValue(form.finalPrice)) {
    return t("leads.negativePriceValidation");
  }

  return null;
}

function parseOptionalInteger(value: string) {
  const trimmed = value.trim();
  if (!trimmed) {
    return undefined;
  }

  const parsed = Number.parseInt(trimmed, 10);
  return Number.isNaN(parsed) ? undefined : parsed;
}

function parseOptionalPrice(value: string) {
  const trimmed = value.trim();
  if (!trimmed) {
    return undefined;
  }

  const parsed = Number.parseFloat(trimmed);
  return Number.isNaN(parsed) ? undefined : parsed;
}

function hasNegativeValue(value: string) {
  const parsed = parseOptionalPrice(value);
  return parsed !== undefined && parsed < 0;
}

function formatCurrency(value: number | null, language: "en" | "ru") {
  if (value === null) {
    return "-";
  }

  return formatDisplayCurrency(value, language);
}

function formatEffectiveFinalPrice(lead: Lead, language: "en" | "ru", t: (key: string) => string) {
  if (lead.finalPrice !== null) {
    return `${t("leads.final")}: ${formatCurrency(lead.effectivePrice, language)}`;
  }

  if (lead.effectivePrice !== null) {
    return `${t("leads.final")}: ${formatCurrency(lead.effectivePrice, language)} ${t("leads.estimatedSuffix")}`;
  }

  return `${t("leads.final")}: -`;
}

function formatBoardPrice(lead: Lead, language: "en" | "ru", t: (key: string) => string) {
  if (lead.finalPrice !== null) {
    return formatCurrency(lead.effectivePrice, language);
  }

  if (lead.effectivePrice !== null) {
    return `${formatCurrency(lead.effectivePrice, language)} ${t("leads.estimatedSuffix")}`;
  }

  return "-";
}

function formatDevice(lead: Lead) {
  return [lead.deviceType, lead.deviceModel].filter(Boolean).join(" · ");
}

function parseOptionalPositiveInteger(value: string | null) {
  if (!value) {
    return undefined;
  }

  const parsed = Number.parseInt(value, 10);
  if (Number.isNaN(parsed) || parsed <= 0) {
    return undefined;
  }

  return parsed;
}

function parseLeadStatus(value: string | null): LeadStatus | "" {
  if (!value) {
    return "";
  }

  return statuses.includes(value as LeadStatus) ? (value as LeadStatus) : "";
}

function parseLeadSort(value: string | null) {
  return leadSortOptions.some((option) => option.value === value) ? value! : defaultLeadSort;
}

async function searchClients(query: string) {
  const response = await clientsApi.list({
    search: query,
    page: 0,
    size: 10,
    sort: "fullName,asc"
  });
  return response.content;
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
      if (!normalizedQuery) {
        return true;
      }
      return [employee.fullName, employee.email, employee.role].some((value) =>
        value.toLowerCase().includes(normalizedQuery)
      );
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

function toAssignedUsers(lead: Lead): TeamUser[] {
  if (lead.assignees?.length) {
    return lead.assignees.map((assignee) => ({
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

  if (!lead.assignedToUserId || !lead.assignedToUserName || !lead.assignedToUserEmail || !lead.assignedToUserRole) {
    return [];
  }

  return [{
    id: lead.assignedToUserId,
    fullName: lead.assignedToUserName,
    email: lead.assignedToUserEmail,
    role: lead.assignedToUserRole as TeamUser["role"],
    enabled: true,
    telegramLinked: false,
    telegramInvitePending: false,
    createdAt: "",
    updatedAt: ""
  }];
}

function toErrorMessage(error: unknown) {
  if (error instanceof ApiError) {
    if (error.details?.length) {
      return error.details.map((detail) => `${detail.field}: ${detail.message}`).join(" ");
    }

    return error.message;
  }

  if (error instanceof Error) {
    return error.message;
  }

  return "Something went wrong. Please try again.";
}

type UrgencyIndicator = { type: "waiting" | "ready" | "new"; label: string };

function getUrgencyIndicator(lead: Lead): UrgencyIndicator | null {
  const daysSince = Math.floor(
    (Date.now() - new Date(lead.updatedAt).getTime()) / (1000 * 60 * 60 * 24)
  );

  if (lead.status === "WAITING_PARTS" && daysSince >= 3) {
    return { type: "waiting", label: `${daysSince}d` };
  }

  if (lead.status === "READY" && daysSince >= 2) {
    return { type: "ready", label: `${daysSince}d` };
  }

  return null;
}

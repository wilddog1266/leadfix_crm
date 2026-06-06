import { FormEvent, useEffect, useRef, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { clientsApi } from "../../shared/api/clients";
import { ApiError } from "../../shared/api/client";
import { EmptyState } from "../../shared/components/EmptyState";
import { FormError } from "../../shared/components/FormError";
import { Spinner } from "../../shared/components/Spinner";
import { formatDisplayDate } from "../../shared/i18n/display";
import { useLanguage } from "../../shared/i18n/LanguageContext";
import type { Client, ClientPage, ClientRequest } from "../../shared/types/client";
import { downloadBlob } from "../../shared/utils/download";

type FormMode = "create" | "edit";
type ClientStatus = "active" | "archived" | "all";

type ClientFormState = {
  fullName: string;
  phone: string;
  email: string;
  source: string;
  notes: string;
};

const emptyForm: ClientFormState = {
  fullName: "",
  phone: "",
  email: "",
  source: "",
  notes: ""
};

const pageSize = 10;
const defaultClientSort = "createdAt,desc";
const defaultClientStatus: ClientStatus = "active";

const clientSortOptions = [
  { value: "createdAt,desc", labelKey: "common.sortNewestFirst" },
  { value: "createdAt,asc", labelKey: "common.sortOldestFirst" },
  { value: "fullName,asc", labelKey: "common.sortNameAZ" },
  { value: "fullName,desc", labelKey: "common.sortNameZA" }
] as const;

export function ClientsPage() {
  const { language, t } = useLanguage();
  const [searchParams, setSearchParams] = useSearchParams();
  const [clientsPage, setClientsPage] = useState<ClientPage | null>(null);
  const [searchInput, setSearchInput] = useState("");
  const [activeSearch, setActiveSearch] = useState("");
  const [sortOption, setSortOption] = useState(defaultClientSort);
  const [clientStatus, setClientStatus] = useState<ClientStatus>(defaultClientStatus);
  const [page, setPage] = useState(0);
  const [isLoading, setIsLoading] = useState(true);
  const [isSaving, setIsSaving] = useState(false);
  const [isActionId, setIsActionId] = useState<number | null>(null);
  const [isExporting, setIsExporting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [formMode, setFormMode] = useState<FormMode>("create");
  const [editingClient, setEditingClient] = useState<Client | null>(null);
  const [isFormOpen, setIsFormOpen] = useState(false);
  const [form, setForm] = useState<ClientFormState>(emptyForm);

  const debounceRef = useRef<ReturnType<typeof setTimeout>>();
  const latestRef = useRef({ search: "", sort: defaultClientSort, status: defaultClientStatus });
  latestRef.current = { search: searchInput, sort: sortOption, status: clientStatus };

  async function loadClients(nextPage = page, search = activeSearch, sort = sortOption, status = clientStatus) {
    setIsLoading(true);
    setError(null);
    try {
      const response = await clientsApi.list({
        search,
        sort,
        page: nextPage,
        size: pageSize,
        includeArchived: status === "all",
        archivedOnly: status === "archived"
      });
      setClientsPage(response);
      setPage(response.page);
    } catch (loadError) {
      setError(toErrorMessage(loadError));
    } finally {
      setIsLoading(false);
    }
  }

  useEffect(() => {
    clearTimeout(debounceRef.current);
    const nextSearch = searchParams.get("search")?.trim() ?? "";
    const nextSort = parseClientSort(searchParams.get("sort"));
    const nextStatus = parseClientStatus(searchParams.get("status"));
    setSearchInput(nextSearch);
    setActiveSearch(nextSearch);
    setSortOption(nextSort);
    setClientStatus(nextStatus);
    setPage(0);
    void loadClients(0, nextSearch, nextSort, nextStatus);
  }, [searchParams]);

  function updateClientFilters(search: string, sort: string, status: ClientStatus) {
    const nextParams = new URLSearchParams();
    if (search) nextParams.set("search", search);
    if (sort !== defaultClientSort) nextParams.set("sort", sort);
    if (status !== defaultClientStatus) nextParams.set("status", status);
    setSearchParams(nextParams);
  }

  function handleSearchChange(value: string) {
    setSearchInput(value);
    clearTimeout(debounceRef.current);
    debounceRef.current = setTimeout(() => {
      const f = latestRef.current;
      updateClientFilters(f.search.trim(), f.sort, f.status);
    }, 400);
  }

  function handleSortChange(nextSort: string) {
    clearTimeout(debounceRef.current);
    setSortOption(nextSort);
    const f = latestRef.current;
    updateClientFilters(f.search.trim(), nextSort, f.status);
  }

  function handleStatusChange(nextStatus: ClientStatus) {
    clearTimeout(debounceRef.current);
    setClientStatus(nextStatus);
    const f = latestRef.current;
    updateClientFilters(f.search.trim(), f.sort, nextStatus);
  }

  function clearFilters() {
    clearTimeout(debounceRef.current);
    setSearchInput("");
    setSortOption(defaultClientSort);
    setClientStatus(defaultClientStatus);
    updateClientFilters("", defaultClientSort, defaultClientStatus);
  }

  function openCreateForm() {
    setFormMode("create");
    setEditingClient(null);
    setForm(emptyForm);
    setFormError(null);
    setIsFormOpen(true);
  }

  function openEditForm(client: Client) {
    setFormMode("edit");
    setEditingClient(client);
    setForm({
      fullName: client.fullName,
      phone: client.phone,
      email: client.email ?? "",
      source: client.source ?? "",
      notes: client.notes ?? ""
    });
    setFormError(null);
    setIsFormOpen(true);
  }

  function closeForm() {
    if (isSaving) return;
    setIsFormOpen(false);
    setEditingClient(null);
    setForm(emptyForm);
    setFormError(null);
  }

  async function handleFormSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setFormError(null);

    if (form.fullName.trim().length < 2) {
      setFormError(t("clients.fullNameValidation"));
      return;
    }
    if (form.phone.trim().length < 5) {
      setFormError(t("clients.phoneValidation"));
      return;
    }

    setIsSaving(true);
    try {
      const request: ClientRequest = {
        fullName: form.fullName,
        phone: form.phone,
        email: form.email,
        source: form.source,
        notes: form.notes
      };
      if (formMode === "edit" && editingClient) {
        await clientsApi.update(editingClient.id, request);
      } else {
        await clientsApi.create(request);
      }
      closeForm();
      await loadClients(formMode === "create" ? 0 : page, activeSearch, sortOption, clientStatus);
    } catch (saveError) {
      setFormError(toErrorMessage(saveError));
    } finally {
      setIsSaving(false);
    }
  }

  async function handleArchive(client: Client) {
    const confirmed = window.confirm(t("clients.confirmArchive", { name: client.fullName }));
    if (!confirmed) return;
    setIsActionId(client.id);
    setError(null);
    try {
      await clientsApi.archive(client.id);
      const nextPage = clientsPage && clientsPage.content.length === 1 && page > 0 ? page - 1 : page;
      await loadClients(nextPage, activeSearch, sortOption, clientStatus);
    } catch (archiveError) {
      setError(toErrorMessage(archiveError));
    } finally {
      setIsActionId(null);
    }
  }

  async function handleRestore(client: Client) {
    const confirmed = window.confirm(t("clients.confirmRestore", { name: client.fullName }));
    if (!confirmed) return;
    setIsActionId(client.id);
    setError(null);
    try {
      await clientsApi.restore(client.id);
      const nextPage = clientsPage && clientsPage.content.length === 1 && page > 0 ? page - 1 : page;
      await loadClients(nextPage, activeSearch, sortOption, clientStatus);
    } catch (restoreError) {
      setError(toErrorMessage(restoreError));
    } finally {
      setIsActionId(null);
    }
  }

  async function handleExportCsv() {
    setIsExporting(true);
    setError(null);
    try {
      const blob = await clientsApi.exportCsv({ search: activeSearch, sort: sortOption });
      downloadBlob(blob, "leadfix-clients.csv");
    } catch (exportError) {
      setError(toErrorMessage(exportError));
    } finally {
      setIsExporting(false);
    }
  }

  const hasClients = Boolean(clientsPage?.content.length);
  const hasActiveFilters = Boolean(searchInput.trim() || sortOption !== defaultClientSort || clientStatus !== defaultClientStatus);

  return (
    <section className="pageStack">
      {/* ── Header ── */}
      <div className="pageHeader">
        <div>
          <p className="eyebrow">{t("clients.eyebrow")}</p>
          <h2>{t("clients.title")}</h2>
        </div>
        <div className="pageHeaderActions">
          <button className="secondaryButton" type="button" onClick={handleExportCsv} disabled={isExporting}>
            {isExporting ? t("common.exporting") : t("common.exportCsv")}
          </button>
          <button className="primaryButton" type="button" onClick={openCreateForm}>
            {t("clients.addClient")}
          </button>
        </div>
      </div>

      {/* ── List panel ── */}
      <section className="tablePanel">
        {/* Toolbar */}
        <div className="toolbar filterToolbar">
          <label className="searchField">
            {t("clients.searchLabel")}
            <input
              value={searchInput}
              onChange={(event) => handleSearchChange(event.target.value)}
              placeholder={t("clients.searchPlaceholder")}
            />
          </label>
          <div className="segmentedControl" role="group">
            {(["active", "archived", "all"] as ClientStatus[]).map((s) => (
              <button
                key={s}
                type="button"
                className={clientStatus === s ? "segmentedButton segmentedButtonActive" : "segmentedButton"}
                onClick={() => handleStatusChange(s)}
              >
                {t(`clients.status${s.charAt(0).toUpperCase() + s.slice(1)}` as Parameters<typeof t>[0])}
              </button>
            ))}
          </div>
          <label className="compactField">
            {t("common.sort")}
            <select value={sortOption} onChange={(event) => handleSortChange(event.target.value)}>
              {clientSortOptions.map((option) => (
                <option key={option.value} value={option.value}>
                  {t(option.labelKey)}
                </option>
              ))}
            </select>
          </label>
          {hasActiveFilters ? (
            <button className="ghostButton" type="button" onClick={clearFilters}>
              {t("common.clear")}
            </button>
          ) : null}
        </div>

        {/* Error */}
        {error ? (
          <div className="dashboardError tableError" role="alert">
            <div>
              <h3>{t("clients.loadError")}</h3>
              <p>{error}</p>
            </div>
            <button className="secondaryButton" type="button" onClick={() => loadClients(page)}>
              {t("common.tryAgain")}
            </button>
          </div>
        ) : null}

        {/* Content */}
        {isLoading ? (
          <div className="dashboardLoading">
            <Spinner label={t("clients.loading")} />
          </div>
        ) : !hasClients ? (
          <EmptyState
            title={hasActiveFilters ? t("clients.emptyFilteredTitle") : t("clients.emptyTitle")}
            description={
              hasActiveFilters ? t("clients.emptyFilteredDescription") : t("clients.emptyDescription")
            }
          />
        ) : (
          <>
            <div className="clientRowList">
              {clientsPage?.content.map((client) => {
                const metaParts = [client.phone, client.email, client.source].filter(Boolean) as string[];
                return (
                  <article key={client.id} className={`clientRow${client.archived ? " clientRow--archived" : ""}`}>
                    <div className="clientRowMain">
                      <div className="clientRowAvatar" aria-hidden="true">
                        {getInitials(client.fullName)}
                      </div>
                      <div className="clientRowContent">
                        <div className="clientRowNameRow">
                          <Link className="clientRowName" to={`/clients/${client.id}`}>
                            {client.fullName}
                          </Link>
                          {client.archived ? (
                            <span className="clientStatusChip clientStatusChip--archived">
                              {t("clients.archived")}
                            </span>
                          ) : null}
                        </div>
                        <p className="clientRowMeta">{metaParts.join(" · ")}</p>
                        {client.archived && client.archivedAt ? (
                          <p className="clientRowFooter">
                            {t("clients.archivedAt")}: {formatDisplayDate(client.archivedAt, language, { dateStyle: "medium" })}
                          </p>
                        ) : (
                          <p className="clientRowFooter">
                            {formatDisplayDate(client.updatedAt, language, { dateStyle: "medium" })}
                            {client.notes ? <span className="clientRowNotes">{client.notes}</span> : null}
                          </p>
                        )}
                      </div>
                      <div className="clientRowActions">
                        <Link className="detailsLinkButton" to={`/clients/${client.id}`}>
                          <span>{t("clients.viewDetails")}</span>
                          <span aria-hidden="true">→</span>
                        </Link>
                        <button className="ghostButton" type="button" onClick={() => openEditForm(client)}>
                          {t("common.edit")}
                        </button>
                        {client.archived ? (
                          <button
                            className="secondaryButton"
                            type="button"
                            onClick={() => handleRestore(client)}
                            disabled={isActionId === client.id}
                          >
                            {isActionId === client.id ? t("clients.restoring") : t("clients.restore")}
                          </button>
                        ) : (
                          <button
                            className="dangerButton"
                            type="button"
                            onClick={() => handleArchive(client)}
                            disabled={isActionId === client.id}
                          >
                            {isActionId === client.id ? t("clients.archiving") : t("clients.archive")}
                          </button>
                        )}
                      </div>
                    </div>
                  </article>
                );
              })}
            </div>

            <div className="paginationBar">
              <span>
                {t("common.pageOf", {
                  page: (clientsPage?.page ?? 0) + 1,
                  total: clientsPage?.totalPages || 1
                })}{" "}
                — {t("common.resultsCount", { count: clientsPage?.totalElements ?? 0 })} {t("clients.totalLabel")}
              </span>
              <div className="paginationActions">
                <button
                  className="secondaryButton"
                  type="button"
                  disabled={clientsPage?.first || isLoading}
                  onClick={() => loadClients(page - 1)}
                >
                  {t("common.previous")}
                </button>
                <button
                  className="secondaryButton"
                  type="button"
                  disabled={clientsPage?.last || isLoading}
                  onClick={() => loadClients(page + 1)}
                >
                  {t("common.next")}
                </button>
              </div>
            </div>
          </>
        )}
      </section>

      {/* ── Client form modal ── */}
      {isFormOpen ? (
        <div className="modalBackdrop" role="presentation" onMouseDown={closeForm}>
          <section
            className="modalPanel"
            role="dialog"
            aria-modal="true"
            aria-labelledby="client-form-title"
            onMouseDown={(event) => event.stopPropagation()}
          >
            <div className="modalHeader">
              <div>
                <p className="eyebrow">{formMode === "edit" ? t("clients.editRecord") : t("clients.newRecord")}</p>
                <h3 id="client-form-title">{formMode === "edit" ? t("clients.editClient") : t("clients.addClientTitle")}</h3>
              </div>
              <button className="iconButton" type="button" onClick={closeForm} aria-label={t("common.close")}>
                ×
              </button>
            </div>
            <form className="entityForm" onSubmit={handleFormSubmit}>
              <FormError message={formError} />
              <label>
                <span>{t("clients.fullName")} <span className="requiredMark">*</span></span>
                <input
                  value={form.fullName}
                  onChange={(event) => setFormValue("fullName", event.target.value)}
                  required
                  minLength={2}
                  maxLength={120}
                />
              </label>
              <label>
                <span>{t("clients.phone")} <span className="requiredMark">*</span></span>
                <input
                  value={form.phone}
                  onChange={(event) => setFormValue("phone", event.target.value)}
                  required
                  minLength={5}
                  maxLength={30}
                />
              </label>
              <label>
                {t("clients.email")}
                <input
                  type="email"
                  value={form.email}
                  onChange={(event) => setFormValue("email", event.target.value)}
                />
                <span className="helperText">{t("clients.emailHelper")}</span>
              </label>
              <label>
                {t("clients.source")}
                <input
                  value={form.source}
                  onChange={(event) => setFormValue("source", event.target.value)}
                  maxLength={80}
                />
              </label>
              <label className="fullSpan">
                {t("clients.notes")}
                <textarea
                  value={form.notes}
                  onChange={(event) => setFormValue("notes", event.target.value)}
                  maxLength={2000}
                  rows={5}
                />
                <span className="helperText">{t("clients.notesHelper")}</span>
              </label>
              <div className="formActions">
                <button className="secondaryButton" type="button" onClick={closeForm} disabled={isSaving}>
                  {t("common.cancel")}
                </button>
                <button className="primaryButton" type="submit" disabled={isSaving}>
                  {isSaving ? <Spinner label={t("common.saving")} /> : t("clients.saveClient")}
                </button>
              </div>
            </form>
          </section>
        </div>
      ) : null}
    </section>
  );

  function setFormValue(field: keyof ClientFormState, value: string) {
    setForm((current) => ({ ...current, [field]: value }));
  }
}

function getInitials(name: string): string {
  const parts = name.trim().split(/\s+/);
  if (parts.length === 1) return parts[0].charAt(0).toUpperCase();
  return (parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
}

function parseClientSort(value: string | null) {
  return clientSortOptions.some((o) => o.value === value) ? value! : defaultClientSort;
}

function parseClientStatus(value: string | null): ClientStatus {
  if (value === "archived" || value === "all") return value;
  return defaultClientStatus;
}

function toErrorMessage(error: unknown) {
  if (error instanceof ApiError) {
    if (error.details?.length) {
      return error.details.map((detail) => `${detail.field}: ${detail.message}`).join(" ");
    }
    return error.message;
  }
  if (error instanceof Error) return error.message;
  return "Something went wrong. Please try again.";
}

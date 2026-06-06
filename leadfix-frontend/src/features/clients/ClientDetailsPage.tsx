import { FormEvent, useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { ApiError } from "../../shared/api/client";
import { clientsApi } from "../../shared/api/clients";
import { devicesApi } from "../../shared/api/devices";
import { EmptyState } from "../../shared/components/EmptyState";
import { FormError } from "../../shared/components/FormError";
import { Spinner } from "../../shared/components/Spinner";
import { useAuth } from "../../shared/hooks/useAuth";
import { formatDisplayCurrency, formatDisplayDate, getStatusLabel } from "../../shared/i18n/display";
import { useLanguage } from "../../shared/i18n/LanguageContext";
import type { Client, ClientRequest } from "../../shared/types/client";
import type { Device, DeviceRepairHistoryItem, DeviceRequest } from "../../shared/types/device";

type ClientFormState = {
  fullName: string;
  phone: string;
  email: string;
  source: string;
  notes: string;
};

type DeviceFormState = {
  category: string;
  brand: string;
  model: string;
  serialNumber: string;
  imei: string;
  color: string;
  notes: string;
};

const emptyDeviceForm: DeviceFormState = {
  category: "",
  brand: "",
  model: "",
  serialNumber: "",
  imei: "",
  color: "",
  notes: ""
};

export function ClientDetailsPage() {
  const { id } = useParams();
  const clientId = Number(id);
  const { user } = useAuth();
  const { language, t } = useLanguage();
  const canManage = user?.role === "OWNER" || user?.role === "MANAGER";

  const [client, setClient] = useState<Client | null>(null);
  const [clientError, setClientError] = useState<string | null>(null);
  const [isLoadingClient, setIsLoadingClient] = useState(true);
  const [isArchiving, setIsArchiving] = useState(false);
  const [isRestoring, setIsRestoring] = useState(false);

  // Client edit form
  const [isEditClientOpen, setIsEditClientOpen] = useState(false);
  const [clientForm, setClientForm] = useState<ClientFormState>({ fullName: "", phone: "", email: "", source: "", notes: "" });
  const [clientFormError, setClientFormError] = useState<string | null>(null);
  const [isSavingClient, setIsSavingClient] = useState(false);

  const [devices, setDevices] = useState<Device[]>([]);
  const [devicesError, setDevicesError] = useState<string | null>(null);
  const [isLoadingDevices, setIsLoadingDevices] = useState(true);

  const [expandedDeviceId, setExpandedDeviceId] = useState<number | null>(null);
  const [history, setHistory] = useState<Record<number, DeviceRepairHistoryItem[]>>({});
  const [historyLoading, setHistoryLoading] = useState<Record<number, boolean>>({});
  const [historyError, setHistoryError] = useState<Record<number, string>>({});

  const [isFormOpen, setIsFormOpen] = useState(false);
  const [editingDevice, setEditingDevice] = useState<Device | null>(null);
  const [form, setForm] = useState<DeviceFormState>(emptyDeviceForm);
  const [formError, setFormError] = useState<string | null>(null);
  const [isSaving, setIsSaving] = useState(false);
  const [deletingId, setDeletingId] = useState<number | null>(null);

  useEffect(() => {
    if (!Number.isFinite(clientId)) {
      setClientError("Invalid client id.");
      setIsLoadingClient(false);
      setIsLoadingDevices(false);
      return;
    }
    loadClient();
    loadDevices();
  }, [clientId]);

  async function loadClient() {
    setIsLoadingClient(true);
    setClientError(null);
    try {
      setClient(await clientsApi.get(clientId));
    } catch (err) {
      setClientError(toErrorMessage(err));
    } finally {
      setIsLoadingClient(false);
    }
  }

  async function loadDevices() {
    setIsLoadingDevices(true);
    setDevicesError(null);
    try {
      setDevices(await devicesApi.listForClient(clientId));
    } catch (err) {
      setDevicesError(toErrorMessage(err));
    } finally {
      setIsLoadingDevices(false);
    }
  }

  async function toggleHistory(deviceId: number) {
    if (expandedDeviceId === deviceId) { setExpandedDeviceId(null); return; }
    setExpandedDeviceId(deviceId);
    if (history[deviceId]) return;
    setHistoryLoading((p) => ({ ...p, [deviceId]: true }));
    setHistoryError((p) => { const n = { ...p }; delete n[deviceId]; return n; });
    try {
      setHistory((p) => ({ ...p, [deviceId]: [] }));
      const items = await devicesApi.repairHistory(deviceId);
      setHistory((p) => ({ ...p, [deviceId]: items }));
    } catch (err) {
      setHistoryError((p) => ({ ...p, [deviceId]: toErrorMessage(err) }));
    } finally {
      setHistoryLoading((p) => { const n = { ...p }; delete n[deviceId]; return n; });
    }
  }

  // ── Client edit ──────────────────────────────────────────
  function openEditClient() {
    if (!client) return;
    setClientForm({
      fullName: client.fullName,
      phone: client.phone,
      email: client.email ?? "",
      source: client.source ?? "",
      notes: client.notes ?? ""
    });
    setClientFormError(null);
    setIsEditClientOpen(true);
  }

  function closeEditClient() {
    if (isSavingClient) return;
    setIsEditClientOpen(false);
    setClientFormError(null);
  }

  async function handleEditClientSubmit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    if (!client) return;
    setClientFormError(null);
    setIsSavingClient(true);
    try {
      const req: ClientRequest = {
        fullName: clientForm.fullName,
        phone: clientForm.phone,
        email: clientForm.email || undefined,
        source: clientForm.source || undefined,
        notes: clientForm.notes || undefined
      };
      const updated = await clientsApi.update(client.id, req);
      setClient(updated);
      setIsEditClientOpen(false);
    } catch (err) {
      setClientFormError(toErrorMessage(err));
    } finally {
      setIsSavingClient(false);
    }
  }

  // ── Device form ──────────────────────────────────────────
  function openCreateForm() {
    setEditingDevice(null);
    setForm(emptyDeviceForm);
    setFormError(null);
    setIsFormOpen(true);
  }

  function openEditForm(device: Device) {
    setEditingDevice(device);
    setForm({
      category: device.category ?? "",
      brand: device.brand ?? "",
      model: device.model ?? "",
      serialNumber: device.serialNumber ?? "",
      imei: device.imei ?? "",
      color: device.color ?? "",
      notes: device.notes ?? ""
    });
    setFormError(null);
    setIsFormOpen(true);
  }

  function closeForm() {
    if (isSaving) return;
    setIsFormOpen(false);
    setEditingDevice(null);
    setForm(emptyDeviceForm);
    setFormError(null);
  }

  async function handleFormSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setFormError(null);
    setIsSaving(true);
    try {
      const request: DeviceRequest = {
        category: form.category || undefined,
        brand: form.brand || undefined,
        model: form.model || undefined,
        serialNumber: form.serialNumber || undefined,
        imei: form.imei || undefined,
        color: form.color || undefined,
        notes: form.notes || undefined
      };
      if (editingDevice) {
        await devicesApi.update(editingDevice.id, request);
      } else {
        await devicesApi.create(clientId, request);
      }
      closeForm();
      await loadDevices();
    } catch (err) {
      setFormError(toErrorMessage(err));
    } finally {
      setIsSaving(false);
    }
  }

  async function handleDelete(device: Device) {
    const confirmed = window.confirm(t("clients.confirmDeleteDevice", { name: device.displayName }));
    if (!confirmed) return;
    setDeletingId(device.id);
    try {
      await devicesApi.delete(device.id);
      setHistory((p) => { const n = { ...p }; delete n[device.id]; return n; });
      if (expandedDeviceId === device.id) setExpandedDeviceId(null);
      await loadDevices();
    } catch (err) {
      setDevicesError(toErrorMessage(err));
    } finally {
      setDeletingId(null);
    }
  }

  async function handleArchive() {
    if (!client) return;
    const confirmed = window.confirm(t("clients.confirmArchive", { name: client.fullName }));
    if (!confirmed) return;
    setIsArchiving(true);
    try {
      setClient(await clientsApi.archive(client.id));
      await loadDevices();
    } catch (err) {
      setClientError(toErrorMessage(err));
    } finally {
      setIsArchiving(false);
    }
  }

  async function handleRestore() {
    if (!client) return;
    setIsRestoring(true);
    try {
      setClient(await clientsApi.restore(client.id));
    } catch (err) {
      setClientError(toErrorMessage(err));
    } finally {
      setIsRestoring(false);
    }
  }

  // ── Render ───────────────────────────────────────────────
  if (isLoadingClient) {
    return (
      <section className="pageStack">
        <BackHeader />
        <div className="dashboardLoading"><Spinner label={t("clients.loading")} /></div>
      </section>
    );
  }

  if (clientError || !client) {
    return (
      <section className="pageStack">
        <BackHeader />
        <section className="dashboardError" role="alert">
          <div>
            <h3>Client could not load</h3>
            <p>{clientError ?? "Client was not found."}</p>
          </div>
          <button className="secondaryButton" type="button" onClick={loadClient}>{t("common.tryAgain")}</button>
        </section>
      </section>
    );
  }

  const metaLabel = [client.email, client.source].filter(Boolean).join(" · ");

  return (
    <section className="pageStack">
      <BackHeader title={client.fullName} />

      {/* ── Identity dossier ── */}
      <div className="clientDossier">
        <div className="clientDossierAvatar" aria-hidden="true">
          {getInitials(client.fullName)}
        </div>
        <div className="clientDossierContent">
          <p className="clientDossierPhone">{client.phone}</p>
          {metaLabel ? <p className="clientDossierMeta">{metaLabel}</p> : null}
        </div>
        <div className="clientDossierRight">
          <span className={`clientStatusChip ${client.archived ? "clientStatusChip--archived" : "clientStatusChip--active"}`}>
            {client.archived ? t("clients.statusArchived") : t("clients.statusActive")}
          </span>
          {canManage ? (
            <>
              <button className="ghostButton" type="button" onClick={openEditClient}>
                {t("common.edit")}
              </button>
              {client.archived ? (
                <button className="secondaryButton" type="button" onClick={handleRestore} disabled={isRestoring}>
                  {isRestoring ? t("clients.restoring") : t("clients.restore")}
                </button>
              ) : (
                <button className="dangerButton" type="button" onClick={handleArchive} disabled={isArchiving}>
                  {isArchiving ? t("clients.archiving") : t("clients.archive")}
                </button>
              )}
            </>
          ) : null}
        </div>
      </div>

      {/* ── Contact details ── */}
      <section className="detailsGrid">
        <DetailItem label={t("clients.phone")} value={client.phone} />
        <DetailItem label={t("clients.email")} value={client.email || "—"} />
        <DetailItem label={t("clients.source")} value={client.source || "—"} />
        <DetailItem label={t("leadDetails.updated")} value={formatDisplayDate(client.updatedAt, language)} />
        {client.notes ? (
          <article className="detailItem fullSpan">
            <span>{t("clients.notes")}</span>
            <strong>{client.notes}</strong>
          </article>
        ) : null}
      </section>

      {/* ── Devices ── */}
      <section className="dashboardPanel">
        <div className="panelHeader">
          <div>
            <p className="eyebrow">{t("clients.devicesEyebrow")}</p>
            <h3>{t("clients.devicesTitle")}</h3>
          </div>
          {canManage ? (
            <button className="primaryButton" type="button" onClick={openCreateForm}>
              {t("clients.addDevice")}
            </button>
          ) : null}
        </div>

        {devicesError ? (
          <div className="inlineError" role="alert">
            <span>{devicesError}</span>
            <button className="ghostButton" type="button" onClick={loadDevices}>Retry</button>
          </div>
        ) : null}

        {isLoadingDevices ? (
          <div className="panelLoading"><Spinner label={t("clients.deviceLoading")} /></div>
        ) : devices.length === 0 ? (
          <EmptyState title={t("clients.devicesEmpty")} description="" />
        ) : (
          <div className="deviceItemList">
            {devices.map((device) => {
              const metaParts = [
                device.color,
                device.serialNumber ? `SN: ${device.serialNumber}` : null,
                device.imei ? `IMEI: ${device.imei}` : null,
              ].filter(Boolean) as string[];
              const isExpanded = expandedDeviceId === device.id;
              return (
                <article key={device.id} className="deviceItem">
                  <div className="deviceItemMain">
                    <div className="deviceItemIcon" aria-hidden="true">
                      {(device.category ?? device.displayName).charAt(0).toUpperCase()}
                    </div>
                    <div className="deviceItemContent">
                      <div className="deviceItemNameRow">
                        <span className="deviceItemName">{device.displayName}</span>
                        {device.category ? (
                          <span className="deviceItemCategory">{device.category}</span>
                        ) : null}
                        <span className="deviceItemRepairCount">
                          {t("clients.deviceRepairs", { count: device.repairCount })}
                        </span>
                      </div>
                      {metaParts.length > 0 ? (
                        <p className="deviceItemSubtitle">{metaParts.join(" · ")}</p>
                      ) : null}
                      {device.notes ? <p className="deviceItemNotes">{device.notes}</p> : null}
                    </div>
                    <div className="deviceItemActions">
                      <button
                        className="ghostButton"
                        type="button"
                        onClick={() => toggleHistory(device.id)}
                        aria-expanded={isExpanded}
                      >
                        {isExpanded ? t("clients.hideHistory") : t("clients.viewHistory")}
                      </button>
                      <Link className="secondaryButton linkButton" to={`/leads?deviceId=${device.id}`}>
                        {t("clients.addRepair")}
                      </Link>
                      {canManage ? (
                        <>
                          <button className="ghostButton" type="button" onClick={() => openEditForm(device)}>
                            {t("common.edit")}
                          </button>
                          <button
                            className="dangerButton"
                            type="button"
                            onClick={() => handleDelete(device)}
                            disabled={deletingId === device.id}
                          >
                            {deletingId === device.id ? t("common.deleting") : t("common.delete")}
                          </button>
                        </>
                      ) : null}
                    </div>
                  </div>

                  {isExpanded ? (
                    <div className="deviceHistoryPanel">
                      {historyLoading[device.id] ? (
                        <div className="panelLoading"><Spinner label={t("clients.repairHistoryLoading")} /></div>
                      ) : historyError[device.id] ? (
                        <p className="inlineError">{historyError[device.id]}</p>
                      ) : !history[device.id] || history[device.id].length === 0 ? (
                        <p className="mutedLine">{t("clients.repairHistoryEmpty")}</p>
                      ) : (
                        <div className="repairHistoryList">
                          {history[device.id].map((item) => (
                            <div key={item.id} className="repairHistoryRow">
                              <div className="repairHistoryRowTop">
                                <Link className="repairHistoryId" to={`/leads/${item.id}`}>
                                  #{item.id}
                                </Link>
                                <span className={`statusBadge statusBadge--${item.status.toLowerCase()}`}>
                                  {getStatusLabel(item.status, language)}
                                </span>
                                <span className="repairHistoryProblem">
                                  {item.problemDescription || "—"}
                                </span>
                              </div>
                              <div className="repairHistoryRowMeta">
                                <span>{formatDisplayDate(item.createdAt, language)}</span>
                                {item.effectivePrice !== null ? (
                                  <span className="repairHistoryPrice">
                                    {formatDisplayCurrency(item.effectivePrice, language)}
                                    {item.finalPrice === null ? <> · <span className="repairHistoryPriceLabel">{t("leads.estimatedSuffix")}</span></> : null}
                                  </span>
                                ) : null}
                                {item.assignees.length > 0 ? (
                                  <span className="repairHistoryTech">
                                    {item.assignees.map((a) => a.fullName).join(", ")}
                                  </span>
                                ) : null}
                              </div>
                            </div>
                          ))}
                        </div>
                      )}
                    </div>
                  ) : null}
                </article>
              );
            })}
          </div>
        )}
      </section>

      {/* ── Edit client modal ── */}
      {isEditClientOpen ? (
        <div className="modalBackdrop" role="presentation" onMouseDown={closeEditClient}>
          <section
            className="modalPanel"
            role="dialog"
            aria-modal="true"
            aria-labelledby="edit-client-title"
            onMouseDown={(e) => e.stopPropagation()}
          >
            <div className="modalHeader">
              <div>
                <p className="eyebrow">{t("clients.editRecord")}</p>
                <h3 id="edit-client-title">{t("clients.editClient")}</h3>
              </div>
              <button className="iconButton" type="button" onClick={closeEditClient} aria-label={t("common.close")}>×</button>
            </div>
            <form className="entityForm" onSubmit={handleEditClientSubmit}>
              <FormError message={clientFormError} />
              <label className="fullSpan">
                {t("clients.fullName")}
                <input
                  value={clientForm.fullName}
                  onChange={(e) => setClientFormValue("fullName", e.target.value)}
                  required
                  minLength={2}
                  maxLength={150}
                  autoFocus
                />
              </label>
              <label>
                {t("clients.phone")}
                <input
                  value={clientForm.phone}
                  onChange={(e) => setClientFormValue("phone", e.target.value)}
                  required
                  minLength={5}
                  maxLength={30}
                />
              </label>
              <label>
                {t("clients.email")}
                <input
                  value={clientForm.email}
                  onChange={(e) => setClientFormValue("email", e.target.value)}
                  maxLength={150}
                  placeholder={t("common.optional")}
                />
              </label>
              <label>
                {t("clients.source")}
                <input
                  value={clientForm.source}
                  onChange={(e) => setClientFormValue("source", e.target.value)}
                  maxLength={100}
                  placeholder={t("common.optional")}
                />
              </label>
              <label className="fullSpan">
                {t("clients.notes")}
                <textarea
                  value={clientForm.notes}
                  onChange={(e) => setClientFormValue("notes", e.target.value)}
                  maxLength={2000}
                  rows={3}
                  placeholder={t("common.optional")}
                />
              </label>
              <div className="formActions">
                <button className="secondaryButton" type="button" onClick={closeEditClient} disabled={isSavingClient}>
                  {t("common.cancel")}
                </button>
                <button className="primaryButton" type="submit" disabled={isSavingClient}>
                  {isSavingClient ? <Spinner label={t("common.saving")} /> : t("clients.saveClient")}
                </button>
              </div>
            </form>
          </section>
        </div>
      ) : null}

      {/* ── Device form modal ── */}
      {isFormOpen ? (
        <div className="modalBackdrop" role="presentation" onMouseDown={closeForm}>
          <section
            className="modalPanel"
            role="dialog"
            aria-modal="true"
            aria-labelledby="device-form-title"
            onMouseDown={(e) => e.stopPropagation()}
          >
            <div className="modalHeader">
              <div>
                <p className="eyebrow">{editingDevice ? t("clients.editRecord") : t("clients.newRecord")}</p>
                <h3 id="device-form-title">
                  {editingDevice ? t("clients.editDevice") : t("clients.addDevice")}
                </h3>
              </div>
              <button className="iconButton" type="button" onClick={closeForm} aria-label={t("common.close")}>×</button>
            </div>
            <form className="entityForm" onSubmit={handleFormSubmit}>
              <FormError message={formError} />
              <label>
                {t("clients.deviceBrand")}
                <input
                  value={form.brand}
                  onChange={(e) => setFormValue("brand", e.target.value)}
                  maxLength={80}
                  placeholder="Apple, Samsung, Sony"
                />
              </label>
              <label>
                {t("clients.deviceModel")}
                <input
                  value={form.model}
                  onChange={(e) => setFormValue("model", e.target.value)}
                  maxLength={120}
                  placeholder="iPhone 15, Galaxy S24"
                />
              </label>
              <label>
                {t("clients.deviceCategory")}
                <input
                  value={form.category}
                  onChange={(e) => setFormValue("category", e.target.value)}
                  maxLength={80}
                  placeholder={t("clients.deviceCategoryPlaceholder")}
                />
              </label>
              <label>
                {t("clients.deviceColor")}
                <input
                  value={form.color}
                  onChange={(e) => setFormValue("color", e.target.value)}
                  maxLength={40}
                  placeholder="Black, White, Gold"
                />
              </label>
              <label>
                {t("clients.deviceSerial")}
                <input
                  value={form.serialNumber}
                  onChange={(e) => setFormValue("serialNumber", e.target.value)}
                  maxLength={120}
                />
              </label>
              <label>
                {t("clients.deviceImei")}
                <input
                  value={form.imei}
                  onChange={(e) => setFormValue("imei", e.target.value)}
                  maxLength={30}
                />
              </label>
              <label className="fullSpan">
                {t("clients.deviceNotes")}
                <textarea
                  value={form.notes}
                  onChange={(e) => setFormValue("notes", e.target.value)}
                  maxLength={2000}
                  rows={3}
                />
              </label>
              <div className="formActions">
                <button className="secondaryButton" type="button" onClick={closeForm} disabled={isSaving}>
                  {t("common.cancel")}
                </button>
                <button className="primaryButton" type="submit" disabled={isSaving}>
                  {isSaving ? <Spinner label={t("common.saving")} /> : t("clients.saveDevice")}
                </button>
              </div>
            </form>
          </section>
        </div>
      ) : null}
    </section>
  );

  function setClientFormValue(field: keyof ClientFormState, value: string) {
    setClientForm((p) => ({ ...p, [field]: value }));
  }

  function setFormValue(field: keyof DeviceFormState, value: string) {
    setForm((p) => ({ ...p, [field]: value }));
  }
}

function BackHeader({ title = "Client details" }: { title?: string }) {
  const { t } = useLanguage();
  return (
    <div className="pageHeader">
      <div>
        <p className="eyebrow">{t("clients.eyebrow")}</p>
        <h2>{title}</h2>
      </div>
      <Link className="secondaryButton linkButton" to="/clients">
        {t("common.previous")}
      </Link>
    </div>
  );
}

function DetailItem({ label, value }: { label: string; value: string }) {
  return (
    <article className="detailItem">
      <span>{label}</span>
      <strong>{value}</strong>
    </article>
  );
}

function getInitials(name: string): string {
  const parts = name.trim().split(/\s+/);
  if (parts.length === 1) return parts[0].charAt(0).toUpperCase();
  return (parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
}

function toErrorMessage(error: unknown) {
  if (error instanceof ApiError) {
    if (error.details?.length) {
      return error.details.map((d) => `${d.field}: ${d.message}`).join(" ");
    }
    return error.message;
  }
  if (error instanceof Error) return error.message;
  return "Something went wrong. Please try again.";
}

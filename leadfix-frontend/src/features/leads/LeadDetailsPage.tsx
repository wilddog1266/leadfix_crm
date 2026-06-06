import { Fragment, FormEvent, useEffect, useRef, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { activitiesApi } from "../../shared/api/activities";
import { attachmentsApi } from "../../shared/api/attachments";
import { ApiError } from "../../shared/api/client";
import { devicesApi } from "../../shared/api/devices";
import { leadsApi } from "../../shared/api/leads";
import { notesApi } from "../../shared/api/notes";
import { EmptyState } from "../../shared/components/EmptyState";
import { FormError } from "../../shared/components/FormError";
import { Spinner } from "../../shared/components/Spinner";
import { useAuth } from "../../shared/hooks/useAuth";
import { formatDisplayCurrency, formatDisplayDate, getActivityTypeLabel, getRepairEventTypeLabel, getStatusLabel } from "../../shared/i18n/display";
import { useLanguage } from "../../shared/i18n/LanguageContext";
import { useTelegramActionFeedback } from "../../shared/telegram/useTelegramActionFeedback";
import type { Activity } from "../../shared/types/activity";
import type { LeadAttachment } from "../../shared/types/attachment";
import type { Device, DeviceRepairHistoryItem } from "../../shared/types/device";
import type { Lead, LeadPublicLink, LeadStatus, RepairEvent, RepairEventType } from "../../shared/types/lead";
import type { LeadNote } from "../../shared/types/note";

const repairEventTypes: RepairEventType[] = [
  "DEVICE_RECEIVED",
  "DIAGNOSIS_STARTED",
  "DIAGNOSIS_COMPLETED",
  "WAITING_PARTS",
  "REPAIR_STARTED",
  "REPAIR_COMPLETED",
  "QUALITY_CHECK",
  "READY_FOR_PICKUP",
  "CANCELLED",
  "CUSTOM_NOTE"
];

const PIPELINE_STATUSES: LeadStatus[] = [
  "NEW", "RECEIVED", "DIAGNOSIS", "IN_PROGRESS", "WAITING_PARTS", "READY", "COMPLETED"
];

export function LeadDetailsPage() {
  const { user } = useAuth();
  const { language, t } = useLanguage();
  const { success } = useTelegramActionFeedback();
  const { id } = useParams();
  const leadId = Number(id);
  const canManageLeads = user?.role === "OWNER" || user?.role === "MANAGER";

  const [lead, setLead] = useState<Lead | null>(null);
  const [publicLink, setPublicLink] = useState<LeadPublicLink | null>(null);
  const [device, setDevice] = useState<Device | null>(null);
  const [deviceHistory, setDeviceHistory] = useState<DeviceRepairHistoryItem[]>([]);
  const [notes, setNotes] = useState<LeadNote[]>([]);
  const [attachments, setAttachments] = useState<LeadAttachment[]>([]);
  const [activities, setActivities] = useState<Activity[]>([]);
  const [isLoadingLead, setIsLoadingLead] = useState(true);
  const [isLoadingNotes, setIsLoadingNotes] = useState(true);
  const [isLoadingAttachments, setIsLoadingAttachments] = useState(true);
  const [isLoadingActivities, setIsLoadingActivities] = useState(true);
  const [leadError, setLeadError] = useState<string | null>(null);
  const [notesError, setNotesError] = useState<string | null>(null);
  const [attachmentsError, setAttachmentsError] = useState<string | null>(null);
  const [activitiesError, setActivitiesError] = useState<string | null>(null);
  const [noteContent, setNoteContent] = useState("");
  const [editingNoteId, setEditingNoteId] = useState<number | null>(null);
  const [editingContent, setEditingContent] = useState("");
  const [noteFormError, setNoteFormError] = useState<string | null>(null);
  const [isSavingNote, setIsSavingNote] = useState(false);
  const [deletingNoteId, setDeletingNoteId] = useState<number | null>(null);
  const [copyMessage, setCopyMessage] = useState<string | null>(null);
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [attachmentFormError, setAttachmentFormError] = useState<string | null>(null);
  const [isUploadingAttachment, setIsUploadingAttachment] = useState(false);
  const [deletingAttachmentId, setDeletingAttachmentId] = useState<number | null>(null);
  const [downloadingAttachmentId, setDownloadingAttachmentId] = useState<number | null>(null);
  const [selectedFilePreviewUrl, setSelectedFilePreviewUrl] = useState<string | null>(null);
  const [attachmentPreviewUrls, setAttachmentPreviewUrls] = useState<Record<number, string>>({});
  const [repairDiagnosis, setRepairDiagnosis] = useState("");
  const [repairWorkPerformed, setRepairWorkPerformed] = useState("");
  const [repairTechnicianNotes, setRepairTechnicianNotes] = useState("");
  const [isSavingRepairDetails, setIsSavingRepairDetails] = useState(false);
  const [repairDetailsError, setRepairDetailsError] = useState<string | null>(null);
  const [timeline, setTimeline] = useState<RepairEvent[]>([]);
  const [isLoadingTimeline, setIsLoadingTimeline] = useState(true);
  const [timelineError, setTimelineError] = useState<string | null>(null);
  const [newEventType, setNewEventType] = useState<RepairEventType>("DEVICE_RECEIVED");
  const [newEventDescription, setNewEventDescription] = useState("");
  const [isAddingEvent, setIsAddingEvent] = useState(false);
  const [editingEventId, setEditingEventId] = useState<number | null>(null);
  const [editingEventDescription, setEditingEventDescription] = useState("");
  const [isSavingEvent, setIsSavingEvent] = useState(false);
  const [deletingEventId, setDeletingEventId] = useState<number | null>(null);

  useEffect(() => {
    if (!Number.isFinite(leadId)) {
      setLeadError("Invalid lead id.");
      setIsLoadingLead(false);
      setIsLoadingNotes(false);
      setIsLoadingAttachments(false);
      setIsLoadingActivities(false);
      return;
    }
    loadLead();
    loadNotes();
    loadAttachments();
    loadActivities();
    loadTimeline();
  }, [leadId]);

  useEffect(() => {
    if (lead?.deviceId) {
      loadDevice(lead.deviceId);
    } else {
      setDevice(null);
      setDeviceHistory([]);
    }
  }, [lead?.deviceId]);

  useEffect(() => {
    if (!selectedFile || !isImageContentType(selectedFile.type)) {
      setSelectedFilePreviewUrl(null);
      return;
    }

    const previewUrl = URL.createObjectURL(selectedFile);
    setSelectedFilePreviewUrl(previewUrl);

    return () => {
      URL.revokeObjectURL(previewUrl);
    };
  }, [selectedFile]);

  useEffect(() => {
    let isMounted = true;
    const objectUrls: string[] = [];
    const imageAttachments = attachments.filter((attachment) => isImageContentType(attachment.contentType));

    if (!imageAttachments.length) {
      setAttachmentPreviewUrls({});
      return;
    }

    async function loadAttachmentPreviews() {
      const nextPreviewUrls: Record<number, string> = {};

      await Promise.all(imageAttachments.map(async (attachment) => {
        try {
          const blob = await attachmentsApi.download(leadId, attachment.id);
          if (!isMounted) {
            return;
          }
          const previewUrl = URL.createObjectURL(blob);
          objectUrls.push(previewUrl);
          nextPreviewUrls[attachment.id] = previewUrl;
        } catch {
          // Preview is optional; download remains available from the attachment action.
        }
      }));

      if (isMounted) {
        setAttachmentPreviewUrls(nextPreviewUrls);
      }
    }

    loadAttachmentPreviews();

    return () => {
      isMounted = false;
      objectUrls.forEach((url) => URL.revokeObjectURL(url));
    };
  }, [attachments, leadId]);

  async function loadLead() {
    setIsLoadingLead(true);
    setLeadError(null);
    try {
      const [leadResponse, publicLinkResponse] = await Promise.all([
        leadsApi.get(leadId),
        canManageLeads ? leadsApi.getPublicLink(leadId) : Promise.resolve(null)
      ]);
      setLead(leadResponse);
      setPublicLink(publicLinkResponse);
      setRepairDiagnosis(leadResponse.diagnosis ?? "");
      setRepairWorkPerformed(leadResponse.workPerformed ?? "");
      setRepairTechnicianNotes(leadResponse.technicianNotes ?? "");
    } catch (error) {
      setLeadError(toErrorMessage(error));
    } finally {
      setIsLoadingLead(false);
    }
  }

  async function loadDevice(deviceId: number) {
    try {
      const [deviceResponse, historyResponse] = await Promise.all([
        devicesApi.get(deviceId),
        devicesApi.repairHistory(deviceId)
      ]);
      setDevice(deviceResponse);
      setDeviceHistory(historyResponse.filter((item) => item.id !== leadId));
    } catch {
      setDevice(null);
    }
  }

  async function handleCopyPublicLink() {
    if (!publicLink) return;
    const url = getPublicLinkUrl(publicLink);
    setCopyMessage(null);
    try {
      await navigator.clipboard.writeText(url);
      setCopyMessage(t("common.copied"));
    } catch {
      setCopyMessage(url);
    }
  }

  async function loadNotes() {
    setIsLoadingNotes(true);
    setNotesError(null);
    try {
      setNotes(await notesApi.list(leadId));
    } catch (error) {
      setNotesError(toErrorMessage(error));
    } finally {
      setIsLoadingNotes(false);
    }
  }

  async function loadAttachments() {
    setIsLoadingAttachments(true);
    setAttachmentsError(null);
    try {
      setAttachments(await attachmentsApi.list(leadId));
    } catch (error) {
      setAttachmentsError(toErrorMessage(error));
    } finally {
      setIsLoadingAttachments(false);
    }
  }

  async function loadActivities() {
    setIsLoadingActivities(true);
    setActivitiesError(null);
    try {
      const response = await activitiesApi.listForLead(leadId, { size: 20 });
      setActivities(response.content);
    } catch (error) {
      setActivitiesError(toErrorMessage(error));
    } finally {
      setIsLoadingActivities(false);
    }
  }

  async function handleCreateNote(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setNoteFormError(null);
    if (!noteContent.trim()) { setNoteFormError(t("leadDetails.noteRequired")); return; }
    if (noteContent.length > 2000) { setNoteFormError(t("leadDetails.noteTooLong")); return; }
    setIsSavingNote(true);
    try {
      await notesApi.create(leadId, { content: noteContent });
      success();
      setNoteContent("");
      await Promise.all([loadNotes(), loadActivities()]);
    } catch (error) {
      setNoteFormError(toErrorMessage(error));
    } finally {
      setIsSavingNote(false);
    }
  }

  async function handleUpdateNote(noteId: number) {
    setNoteFormError(null);
    if (!editingContent.trim()) { setNoteFormError(t("leadDetails.noteRequired")); return; }
    if (editingContent.length > 2000) { setNoteFormError(t("leadDetails.noteTooLong")); return; }
    setIsSavingNote(true);
    try {
      await notesApi.update(leadId, noteId, { content: editingContent });
      success();
      setEditingNoteId(null);
      setEditingContent("");
      await Promise.all([loadNotes(), loadActivities()]);
    } catch (error) {
      setNoteFormError(toErrorMessage(error));
    } finally {
      setIsSavingNote(false);
    }
  }

  async function handleDeleteNote(note: LeadNote) {
    const confirmed = window.confirm(t("leadDetails.confirmDeleteNote"));
    if (!confirmed) return;
    setDeletingNoteId(note.id);
    setNotesError(null);
    try {
      await notesApi.delete(leadId, note.id);
      await Promise.all([loadNotes(), loadActivities()]);
    } catch (error) {
      setNotesError(toErrorMessage(error));
    } finally {
      setDeletingNoteId(null);
    }
  }

  async function handleUploadAttachment(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setAttachmentFormError(null);
    if (!selectedFile) { setAttachmentFormError(t("leadDetails.chooseFile")); return; }
    setIsUploadingAttachment(true);
    try {
      await attachmentsApi.upload(leadId, selectedFile);
      success();
      setSelectedFile(null);
      if (fileInputRef.current) fileInputRef.current.value = "";
      await Promise.all([loadAttachments(), loadActivities()]);
    } catch (error) {
      setAttachmentFormError(toErrorMessage(error));
    } finally {
      setIsUploadingAttachment(false);
    }
  }

  async function handleDownloadAttachment(attachment: LeadAttachment) {
    setDownloadingAttachmentId(attachment.id);
    setAttachmentsError(null);
    try {
      const blob = await attachmentsApi.download(leadId, attachment.id);
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = attachment.originalFileName;
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
    } catch (error) {
      setAttachmentsError(toErrorMessage(error));
    } finally {
      setDownloadingAttachmentId(null);
    }
  }

  async function handleOpenAttachmentPreview(attachment: LeadAttachment) {
    const previewUrl = attachmentPreviewUrls[attachment.id];
    if (previewUrl) {
      window.open(previewUrl, "_blank", "noopener,noreferrer");
      return;
    }

    await handleDownloadAttachment(attachment);
  }

  async function handleDeleteAttachment(attachment: LeadAttachment) {
    const confirmed = window.confirm(t("leadDetails.confirmDeleteAttachment"));
    if (!confirmed) return;
    setDeletingAttachmentId(attachment.id);
    setAttachmentsError(null);
    try {
      await attachmentsApi.delete(leadId, attachment.id);
      await Promise.all([loadAttachments(), loadActivities()]);
    } catch (error) {
      setAttachmentsError(toErrorMessage(error));
    } finally {
      setDeletingAttachmentId(null);
    }
  }

  async function loadTimeline() {
    if (!Number.isFinite(leadId)) return;
    setIsLoadingTimeline(true);
    setTimelineError(null);
    try {
      setTimeline(await leadsApi.listTimeline(leadId));
    } catch (error) {
      setTimelineError(toErrorMessage(error));
    } finally {
      setIsLoadingTimeline(false);
    }
  }

  async function handleSaveRepairDetails() {
    if (!lead) return;
    setIsSavingRepairDetails(true);
    setRepairDetailsError(null);
    try {
      const updated = await leadsApi.update(lead.id, {
        customerName: lead.customerName,
        customerPhone: lead.customerPhone,
        deviceType: lead.deviceType,
        deviceModel: lead.deviceModel ?? undefined,
        problemDescription: lead.problemDescription,
        source: lead.source ?? undefined,
        clientId: lead.clientId ?? undefined,
        deviceId: lead.deviceId ?? undefined,
        assigneeIds: lead.assignees.map((a) => a.id),
        estimatedPrice: lead.estimatedPrice ?? undefined,
        finalPrice: lead.finalPrice ?? undefined,
        diagnosis: repairDiagnosis,
        workPerformed: repairWorkPerformed,
        technicianNotes: repairTechnicianNotes
      });
      setLead(updated);
      success();
    } catch (error) {
      setRepairDetailsError(toErrorMessage(error));
    } finally {
      setIsSavingRepairDetails(false);
    }
  }

  async function handleAddEvent(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setIsAddingEvent(true);
    setTimelineError(null);
    try {
      await leadsApi.createTimelineEvent(leadId, {
        type: newEventType,
        description: newEventDescription.trim() || undefined
      });
      success();
      setNewEventDescription("");
      await Promise.all([loadTimeline(), loadActivities()]);
    } catch (error) {
      setTimelineError(toErrorMessage(error));
    } finally {
      setIsAddingEvent(false);
    }
  }

  async function handleUpdateEvent(eventId: number) {
    setIsSavingEvent(true);
    setTimelineError(null);
    try {
      await leadsApi.updateTimelineEvent(leadId, eventId, {
        description: editingEventDescription.trim() || undefined
      });
      success();
      setEditingEventId(null);
      setEditingEventDescription("");
      await loadTimeline();
    } catch (error) {
      if (error instanceof ApiError && error.status === 403) {
        setTimelineError(t("leadDetails.noPermission"));
      } else {
        setTimelineError(toErrorMessage(error));
      }
    } finally {
      setIsSavingEvent(false);
    }
  }

  async function handleDeleteEvent(eventId: number) {
    const confirmed = window.confirm(t("leadDetails.confirmDeleteEvent"));
    if (!confirmed) return;
    setDeletingEventId(eventId);
    setTimelineError(null);
    try {
      await leadsApi.deleteTimelineEvent(leadId, eventId);
      await Promise.all([loadTimeline(), loadActivities()]);
    } catch (error) {
      if (error instanceof ApiError && error.status === 403) {
        setTimelineError(t("leadDetails.noPermission"));
      } else {
        setTimelineError(toErrorMessage(error));
      }
    } finally {
      setDeletingEventId(null);
    }
  }

  // ── Loading / error states ──────────────────────────────
  if (isLoadingLead) {
    return (
      <section className="pageStack">
        <BackHeader />
        <div className="dashboardLoading">
          <Spinner label={t("leadDetails.loading")} />
        </div>
      </section>
    );
  }

  if (leadError || !lead) {
    return (
      <section className="pageStack">
        <BackHeader />
        <section className="dashboardError" role="alert">
          <div>
            <h3>{t("leadDetails.loadErrorTitle")}</h3>
            <p>{leadError ?? t("leadDetails.loadErrorFallback")}</p>
          </div>
          <button className="secondaryButton" type="button" onClick={loadLead}>
            {t("common.tryAgain")}
          </button>
        </section>
      </section>
    );
  }

  const effectivePrice = formatEffectiveFinalPrice(lead, language);
  const publicLinkUrl = publicLink ? getPublicLinkUrl(publicLink) : null;
  const maskedPublicLink = publicLinkUrl && publicLink ? formatMaskedPublicLink(publicLinkUrl, publicLink.token) : null;

  return (
    <section className="pageStack">
      <BackHeader title={lead.customerName} />

      {/* ── Order hero ── */}
      <div className="leadOrderHero">
        <div className="leadOrderHeroMain">
          <div className="leadOrderHeroLeft">
            <div className="leadOrderIdRow">
              <p className="eyebrow">{t("leads.repairOrder")} #{lead.id}</p>
              {lead.source ? <span className="leadOrderSourceTag">{lead.source}</span> : null}
            </div>
            <h2 className="leadOrderName">{lead.customerName}</h2>
            <p className="leadOrderContact">{lead.customerPhone}</p>
            <p className="leadOrderDeviceLabel">
              {lead.deviceType}{lead.deviceModel ? ` · ${lead.deviceModel}` : ""}
            </p>
          </div>
          <div className="leadOrderHeroRight">
            <span className={`statusBadge statusBadge--${lead.status.toLowerCase()}`}>
              {getStatusLabel(lead.status, language)}
            </span>
            {canManageLeads && publicLink ? (
              <button className="ghostButton" type="button" onClick={handleCopyPublicLink}>
                {copyMessage ? t("common.copied") : t("leadDetails.copySecureLink")}
              </button>
            ) : null}
          </div>
        </div>
        <div className="leadOrderHeroMeta">
          <div className="leadOrderAssignees">
            {lead.assignees?.length ? (
              lead.assignees.map((a) => (
                <span key={a.id} className="leadOrderAssigneeChip">{a.fullName}</span>
              ))
            ) : (
              <span className="leadOrderUnassigned">{t("leadDetails.unassigned")}</span>
            )}
          </div>
        </div>
        {/* Financial summary row */}
        {(lead.estimatedPrice !== null || lead.finalPrice !== null || lead.source) ? (
          <div className="leadHeroFinancials">
            {lead.estimatedPrice !== null ? (
              <div className="leadHeroFinancialItem">
                <span className="leadHeroFinancialLabel">{t("leadDetails.estimatedPrice")}</span>
                <span className="leadHeroFinancialValue">{formatCurrency(lead.estimatedPrice, language)}</span>
              </div>
            ) : null}
            {lead.finalPrice !== null ? (
              <div className="leadHeroFinancialItem">
                <span className="leadHeroFinancialLabel">{t("leadDetails.finalPrice")}</span>
                <span className="leadHeroFinancialValue leadHeroFinancialValue--accent">{formatCurrency(lead.finalPrice, language)}</span>
              </div>
            ) : null}
            {lead.estimatedPrice === null && lead.finalPrice === null && lead.effectivePrice !== null ? (
              <div className="leadHeroFinancialItem">
                <span className="leadHeroFinancialLabel">{t("leadDetails.estimatedPrice")}</span>
                <span className="leadHeroFinancialValue">{formatCurrency(lead.effectivePrice, language)}</span>
              </div>
            ) : null}
            {lead.source ? (
              <div className="leadHeroFinancialItem">
                <span className="leadHeroFinancialLabel">{t("leads.source")}</span>
                <span className="leadHeroFinancialValue leadHeroFinancialValue--source">{lead.source}</span>
              </div>
            ) : null}
          </div>
        ) : null}
      </div>

      {/* ── Status pipeline ── */}
      <StatusPipeline status={lead.status} />

      {/* ── Workspace grid ── */}
      <div className="leadWorkspace">

        {/* Primary: repair work area */}
        <div className="leadWorkspacePrimary">

          {/* Problem description */}
          <section className="dashboardPanel">
            <div className="panelHeader">
              <div>
                <p className="eyebrow">{t("leads.repairOrder")}</p>
                <h3>{t("leads.problemDescription")}</h3>
              </div>
            </div>
            <p className="leadProblemText">{lead.problemDescription}</p>
          </section>

          {/* Repair timeline — visual center */}
          <section className="dashboardPanel">
            <div className="panelHeader">
              <div>
                <p className="eyebrow">{t("leads.repairOrder")}</p>
                <h3>{t("leadDetails.repairTimeline")}</h3>
              </div>
            </div>

            <form className="timelineAddForm" onSubmit={handleAddEvent}>
              <label>
                {t("leadDetails.eventType")}
                <select value={newEventType} onChange={(e) => setNewEventType(e.target.value as RepairEventType)}>
                  {repairEventTypes.map((type) => (
                    <option key={type} value={type}>{getRepairEventTypeLabel(type, language)}</option>
                  ))}
                </select>
              </label>
              <label>
                {t("leadDetails.eventDescription")}
                <textarea value={newEventDescription} onChange={(e) => setNewEventDescription(e.target.value)} maxLength={2000} rows={2} />
              </label>
              <div className="timelineAddFormActions">
                <button className="primaryButton" type="submit" disabled={isAddingEvent}>
                  {isAddingEvent ? <Spinner label={t("common.saving")} /> : t("leadDetails.addEvent")}
                </button>
              </div>
            </form>

            {timelineError ? <InlineError message={timelineError} onRetry={loadTimeline} /> : null}

            {isLoadingTimeline ? (
              <div className="panelLoading"><Spinner label={t("leadDetails.loadingTimeline")} /></div>
            ) : timeline.length === 0 ? (
              <EmptyState title={t("leadDetails.noTimelineEvents")} description={t("leadDetails.noTimelineEventsDesc")} />
            ) : (
              <div className="timelineList">
                {timeline.map((event) => (
                  <article className="timelineItem" key={event.id}>
                    <div className="timelineItemHeader">
                      <span className={`timelineItemType timelineItemType--${event.type.toLowerCase()}`}>
                        {getRepairEventTypeLabel(event.type, language)}
                      </span>
                      {event.actorName ? <span className="timelineItemActor">{event.actorName}</span> : null}
                      <time className="timelineItemTime" dateTime={event.createdAt}>
                        {formatDisplayDate(event.createdAt, language)}
                      </time>
                    </div>
                    {editingEventId === event.id ? (
                      <div className="timelineEditForm">
                        <textarea value={editingEventDescription} onChange={(e) => setEditingEventDescription(e.target.value)} maxLength={2000} rows={2} />
                        <div className="timelineEditActions">
                          <button className="secondaryButton" type="button" onClick={() => setEditingEventId(null)} disabled={isSavingEvent}>{t("common.cancel")}</button>
                          <button className="primaryButton" type="button" onClick={() => handleUpdateEvent(event.id)} disabled={isSavingEvent}>
                            {isSavingEvent ? <Spinner label={t("common.saving")} /> : t("leadDetails.saveDescription")}
                          </button>
                        </div>
                      </div>
                    ) : (
                      <>
                        {event.description ? <p className="timelineItemDescription">{event.description}</p> : null}
                        <div className="timelineItemActions">
                          <button className="ghostButton" type="button" onClick={() => { setEditingEventId(event.id); setEditingEventDescription(event.description ?? ""); }}>
                            {t("common.edit")}
                          </button>
                          {canManageLeads ? (
                            <button className="dangerButton" type="button" onClick={() => handleDeleteEvent(event.id)} disabled={deletingEventId === event.id}>
                              {deletingEventId === event.id ? t("common.deleting") : t("common.delete")}
                            </button>
                          ) : null}
                        </div>
                      </>
                    )}
                  </article>
                ))}
              </div>
            )}
          </section>

          {/* Repair documentation */}
          <section className="dashboardPanel">
            <div className="panelHeader">
              <div>
                <p className="eyebrow">{t("leads.repairOrder")}</p>
                <h3>{t("leadDetails.repairDetails")}</h3>
              </div>
            </div>
            <FormError message={repairDetailsError} />

            <div className="repairDocBlock">
              <div className="repairDocBlockHeader">{t("leadDetails.diagnosis")}</div>
              <div className="repairDocBlockBody">
                {canManageLeads ? (
                  <textarea
                    value={repairDiagnosis}
                    onChange={(e) => setRepairDiagnosis(e.target.value)}
                    maxLength={2000}
                    rows={3}
                    placeholder="—"
                  />
                ) : (
                  <div className="readOnlyValue">{repairDiagnosis || "—"}</div>
                )}
              </div>
            </div>

            <div className="repairDocBlock">
              <div className="repairDocBlockHeader">{t("leadDetails.workPerformed")}</div>
              <div className="repairDocBlockBody">
                {canManageLeads ? (
                  <textarea
                    value={repairWorkPerformed}
                    onChange={(e) => setRepairWorkPerformed(e.target.value)}
                    maxLength={2000}
                    rows={3}
                    placeholder="—"
                  />
                ) : (
                  <div className="readOnlyValue">{repairWorkPerformed || "—"}</div>
                )}
              </div>
            </div>

            <div className="repairDocBlock">
              <div className="repairDocBlockHeader">{t("leadDetails.technicianNotes")}</div>
              <div className="repairDocBlockBody">
                {canManageLeads ? (
                  <textarea
                    value={repairTechnicianNotes}
                    onChange={(e) => setRepairTechnicianNotes(e.target.value)}
                    maxLength={2000}
                    rows={3}
                    placeholder="—"
                  />
                ) : (
                  <div className="readOnlyValue">{repairTechnicianNotes || "—"}</div>
                )}
              </div>
            </div>

            {canManageLeads ? (
              <div className="formActions" style={{ marginTop: 14 }}>
                <button className="primaryButton" type="button" onClick={handleSaveRepairDetails} disabled={isSavingRepairDetails}>
                  {isSavingRepairDetails ? <Spinner label={t("common.saving")} /> : t("common.save")}
                </button>
              </div>
            ) : null}
          </section>
        </div>

        {/* Secondary: context + communication */}
        <div className="leadWorkspaceSecondary">

          {/* Metadata */}
          <section className="dashboardPanel">
            <div className="leadMetaItems">
              <div className="leadMetaItem">
                <span className="leadMetaItemLabel">{t("leadDetails.created")}</span>
                <span className="leadMetaItemValue">{formatDisplayDate(lead.createdAt, language)}</span>
              </div>
              <div className="leadMetaItem">
                <span className="leadMetaItemLabel">{t("leadDetails.updated")}</span>
                <span className="leadMetaItemValue">{formatDisplayDate(lead.updatedAt, language)}</span>
              </div>
              {lead.completedAt ? (
                <div className="leadMetaItem">
                  <span className="leadMetaItemLabel">{t("leadDetails.completed")}</span>
                  <span className="leadMetaItemValue">{formatDisplayDate(lead.completedAt, language)}</span>
                </div>
              ) : null}
              {lead.cancelledAt ? (
                <div className="leadMetaItem">
                  <span className="leadMetaItemLabel">{t("leadDetails.cancelled")}</span>
                  <span className="leadMetaItemValue">{formatDisplayDate(lead.cancelledAt, language)}</span>
                </div>
              ) : null}
              <div className="leadMetaItem">
                <span className="leadMetaItemLabel">{t("leadDetails.estimatedPrice")}</span>
                <span className="leadMetaItemValue">{formatCurrency(lead.estimatedPrice, language)}</span>
              </div>
              <div className="leadMetaItem">
                <span className="leadMetaItemLabel">{t("leadDetails.finalPrice")}</span>
                <span className="leadMetaItemValue">{formatEffectiveFinalPrice(lead, language)}</span>
              </div>
            </div>
          </section>

          {/* Client card */}
          {lead.clientId ? (
            <section className="dashboardPanel">
              <div className="leadSideCardHeader">
                <div>
                  <p className="eyebrow">{t("clients.eyebrow")}</p>
                  <strong>{lead.customerName}</strong>
                </div>
                <Link className="secondaryButton linkButton" to={`/clients/${lead.clientId}`}>
                  {t("clients.viewDetails")}
                </Link>
              </div>
              <p className="leadSideCardMeta">{lead.customerPhone}</p>
            </section>
          ) : null}

          {/* Device card */}
          {device ? (
            <section className="dashboardPanel">
              <div className="leadSideCardHeader">
                <div>
                  <p className="eyebrow">{t("leadDetails.device")}</p>
                  <strong>{device.displayName}</strong>
                </div>
                <Link className="secondaryButton linkButton" to={`/clients/${device.clientId}`}>
                  {t("clients.viewDetails")}
                </Link>
              </div>
              {(device.category || device.color || device.serialNumber || device.imei) ? (
                <p className="leadSideCardMeta">
                  {[device.category, device.color, device.serialNumber ? `SN: ${device.serialNumber}` : null, device.imei ? `IMEI: ${device.imei}` : null].filter(Boolean).join(" · ")}
                </p>
              ) : null}
              {deviceHistory.length > 0 ? (
                <div className="deviceHistoryCompact">
                  <span className="eyebrow">{t("leadDetails.devicePreviousRepairs")}</span>
                  <div className="repairHistoryList" style={{ marginTop: 8 }}>
                    {deviceHistory.slice(0, 3).map((item) => (
                      <div key={item.id} className="repairHistoryRow">
                        <div className="repairHistoryRowTop">
                          <Link className="repairHistoryId" to={`/leads/${item.id}`}>#{item.id}</Link>
                          <span className={`statusBadge statusBadge--${item.status.toLowerCase()}`}>
                            {getStatusLabel(item.status, language)}
                          </span>
                          <span className="repairHistoryProblem">{item.problemDescription}</span>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              ) : null}
            </section>
          ) : null}

          {/* Assignees card */}
          {lead.assignees?.length > 0 ? (
            <section className="dashboardPanel">
              <p className="eyebrow" style={{ marginBottom: 10 }}>{t("leadDetails.teamEyebrow")}</p>
              <div className="leadAssigneeItems">
                {lead.assignees.map((a) => (
                  <div key={a.id} className="leadAssigneeItem">
                    <div className="leadAssigneeAvatar" aria-hidden="true">
                      {getInitials(a.fullName)}
                    </div>
                    <div className="leadAssigneeInfo">
                      <strong>{a.fullName}</strong>
                      <span>{a.role}</span>
                    </div>
                  </div>
                ))}
              </div>
            </section>
          ) : null}

          {/* Public link */}
          {canManageLeads ? (
            <section className="publicLinkPanel">
              <div>
                <p className="eyebrow">{t("leadDetails.customerStatusPage")}</p>
                <h3>{t("leadDetails.publicLinkTitle")}</h3>
                <p>{t("leadDetails.publicLinkText")}</p>
                {maskedPublicLink ? (
                  <div className="publicLinkPreview" title={t("leadDetails.publicLinkHelper")}>
                    <strong>{t("leadDetails.publicLinkLabel")}</strong>
                    <code>{maskedPublicLink}</code>
                  </div>
                ) : null}
                {copyMessage ? <span className="helperText">{copyMessage}</span> : null}
              </div>
              <button className="secondaryButton" type="button" onClick={handleCopyPublicLink} disabled={!publicLink}>
                {t("leadDetails.copySecureLink")}
              </button>
            </section>
          ) : null}

          {/* Notes */}
          <section className="dashboardPanel">
            <div className="panelHeader">
              <div>
                <p className="eyebrow">{t("leadDetails.internalNote")}</p>
                <h3>{t("leadDetails.notes")}</h3>
              </div>
            </div>
            <form className="noteComposer" onSubmit={handleCreateNote}>
              <FormError message={noteFormError} />
              <textarea
                value={noteContent}
                onChange={(event) => setNoteContent(event.target.value)}
                maxLength={2000}
                placeholder={t("leadDetails.noteComposerPlaceholder")}
                rows={3}
              />
              <div className="formActions">
                <span className="helperText">{noteContent.length}/2000</span>
                <button className="primaryButton" type="submit" disabled={isSavingNote}>
                  {isSavingNote ? <Spinner label={t("common.saving")} /> : t("leadDetails.addNote")}
                </button>
              </div>
            </form>
            {notesError ? <InlineError message={notesError} onRetry={loadNotes} /> : null}
            {isLoadingNotes ? (
              <div className="panelLoading"><Spinner label={t("leadDetails.loadingNotes")} /></div>
            ) : notes.length === 0 ? (
              <EmptyState title={t("leadDetails.noNotes")} description={t("leadDetails.noNotesDesc")} />
            ) : (
              <div className="noteList">
                {notes.map((note) => (
                  <article className="noteItem" key={note.id}>
                    {editingNoteId === note.id ? (
                      <div className="noteEditor">
                        <textarea value={editingContent} onChange={(event) => setEditingContent(event.target.value)} maxLength={2000} rows={4} />
                        <div className="rowActions">
                          <button className="secondaryButton" type="button" onClick={() => setEditingNoteId(null)} disabled={isSavingNote}>{t("common.cancel")}</button>
                          <button className="primaryButton" type="button" onClick={() => handleUpdateNote(note.id)} disabled={isSavingNote}>{t("common.save")}</button>
                        </div>
                      </div>
                    ) : (
                      <>
                        <p>{note.content}</p>
                        <div className="noteMeta">
                          <time dateTime={note.createdAt}>{formatDisplayDate(note.createdAt, language)}</time>
                          <div className="rowActions">
                            <button className="ghostButton" type="button" onClick={() => { setEditingNoteId(note.id); setEditingContent(note.content); setNoteFormError(null); }}>
                              {t("common.edit")}
                            </button>
                            {canManageLeads ? (
                              <button className="dangerButton" type="button" onClick={() => handleDeleteNote(note)} disabled={deletingNoteId === note.id}>
                                {deletingNoteId === note.id ? t("common.deleting") : t("common.delete")}
                              </button>
                            ) : null}
                          </div>
                        </div>
                      </>
                    )}
                  </article>
                ))}
              </div>
            )}
          </section>

          {/* Attachments */}
          <section className="dashboardPanel">
            <div className="panelHeader">
              <div>
                <p className="eyebrow">{t("leadDetails.attachments")}</p>
                <h3>{t("leadDetails.attachments")}</h3>
              </div>
            </div>
            <form className="attachmentUploader" onSubmit={handleUploadAttachment}>
              <FormError message={attachmentFormError} />
              <label>
                <span>{t("leadDetails.uploadFile")}</span>
                <input
                  ref={fileInputRef}
                  type="file"
                  accept="image/jpeg,image/png,image/webp,application/pdf"
                  onChange={(event) => setSelectedFile(event.target.files?.[0] ?? null)}
                />
              </label>
              {selectedFile ? (
                <div className="attachmentSelectedPreview">
                  {selectedFilePreviewUrl ? (
                    <button className="attachmentImagePreviewButton" type="button" onClick={() => window.open(selectedFilePreviewUrl, "_blank", "noopener,noreferrer")}>
                      <img src={selectedFilePreviewUrl} alt={selectedFile.name} />
                    </button>
                  ) : (
                    <div className="attachmentFileIcon" aria-hidden="true">{formatContentType(selectedFile.type)}</div>
                  )}
                  <div>
                    <strong>{selectedFile.name}</strong>
                    <span>{formatFileSize(selectedFile.size)} · {formatContentType(selectedFile.type)}</span>
                  </div>
                </div>
              ) : null}
              <div className="formActions">
                <span className="helperText">{t("leadDetails.attachmentHelper")}</span>
                <button className="primaryButton" type="submit" disabled={isUploadingAttachment}>
                  {isUploadingAttachment ? <Spinner label={t("leadDetails.uploading")} /> : t("leadDetails.upload")}
                </button>
              </div>
            </form>
            {attachmentsError ? <InlineError message={attachmentsError} onRetry={loadAttachments} /> : null}
            {isLoadingAttachments ? (
              <div className="panelLoading"><Spinner label={t("leadDetails.loadingAttachments")} /></div>
            ) : attachments.length === 0 ? (
              <EmptyState title={t("leadDetails.noAttachments")} description={t("leadDetails.noAttachmentsDesc")} />
            ) : (
              <>
                {/* Image gallery */}
                {attachments.some((a) => isImageContentType(a.contentType)) ? (
                  <div className="attachmentGallery">
                    {attachments
                      .filter((a) => isImageContentType(a.contentType))
                      .map((attachment) => (
                        <div key={attachment.id} className="attachmentGalleryItem">
                          <button
                            className="attachmentGalleryThumb"
                            type="button"
                            onClick={() => handleOpenAttachmentPreview(attachment)}
                            title={attachment.originalFileName}
                          >
                            {attachmentPreviewUrls[attachment.id] ? (
                              <img src={attachmentPreviewUrls[attachment.id]} alt={attachment.originalFileName} />
                            ) : (
                              <div className="attachmentFileIcon" aria-hidden="true" style={{ display: "flex", alignItems: "center", justifyContent: "center", height: "100%" }}>
                                {formatContentType(attachment.contentType)}
                              </div>
                            )}
                          </button>
                          <span className="attachmentGalleryName">{attachment.originalFileName}</span>
                          <div className="attachmentGalleryActions">
                            <button
                              className="ghostButton"
                              type="button"
                              onClick={() => handleDownloadAttachment(attachment)}
                              disabled={downloadingAttachmentId === attachment.id}
                            >
                              {downloadingAttachmentId === attachment.id ? t("leadDetails.downloading") : t("leadDetails.download")}
                            </button>
                            {canManageLeads ? (
                              <button
                                className="dangerButton"
                                type="button"
                                onClick={() => handleDeleteAttachment(attachment)}
                                disabled={deletingAttachmentId === attachment.id}
                              >
                                {deletingAttachmentId === attachment.id ? t("common.deleting") : t("common.delete")}
                              </button>
                            ) : null}
                          </div>
                        </div>
                      ))}
                  </div>
                ) : null}

                {/* Document list */}
                {attachments.some((a) => !isImageContentType(a.contentType)) ? (
                  <div className="attachmentList">
                    {attachments
                      .filter((a) => !isImageContentType(a.contentType))
                      .map((attachment) => (
                        <article className="attachmentItem" key={attachment.id}>
                          <div className="attachmentItemMain">
                            <div className="attachmentFileIcon" aria-hidden="true">{formatContentType(attachment.contentType)}</div>
                            <div className="attachmentItemText">
                              <strong>{attachment.originalFileName}</strong>
                              <span>{formatFileSize(attachment.sizeBytes)} · {formatContentType(attachment.contentType)} · {formatDisplayDate(attachment.createdAt, language)}</span>
                              {attachment.uploadedByUserName || attachment.uploadedByUserEmail ? (
                                <span>{t("leadDetails.uploadedBy")} {attachment.uploadedByUserName ?? attachment.uploadedByUserEmail}</span>
                              ) : null}
                            </div>
                          </div>
                          <div className="rowActions">
                            <button className="secondaryButton" type="button" onClick={() => handleDownloadAttachment(attachment)} disabled={downloadingAttachmentId === attachment.id}>
                              {downloadingAttachmentId === attachment.id ? t("leadDetails.downloading") : t("leadDetails.download")}
                            </button>
                            {canManageLeads ? (
                              <button className="dangerButton" type="button" onClick={() => handleDeleteAttachment(attachment)} disabled={deletingAttachmentId === attachment.id}>
                                {deletingAttachmentId === attachment.id ? t("common.deleting") : t("common.delete")}
                              </button>
                            ) : null}
                          </div>
                        </article>
                      ))}
                  </div>
                ) : null}
              </>
            )}
          </section>

          {/* Activity */}
          <section className="dashboardPanel">
            <div className="panelHeader">
              <div>
                <p className="eyebrow">{t("leads.repairOrder")}</p>
                <h3>{t("leadDetails.activity")}</h3>
              </div>
            </div>
            {activitiesError ? <InlineError message={activitiesError} onRetry={loadActivities} /> : null}
            {isLoadingActivities ? (
              <div className="panelLoading"><Spinner label={t("leadDetails.loadingActivity")} /></div>
            ) : activities.length === 0 ? (
              <EmptyState title={t("leadDetails.noActivity")} description={t("leadDetails.noActivityDesc")} />
            ) : (
              <ol className="activityList">
                {activities.map((activity) => (
                  <li key={activity.id} className="activityItem">
                    <span className="activityType">{formatEnumLabel(activity.type, language)}</span>
                    <p>{activity.message}</p>
                    <time dateTime={activity.createdAt}>{formatDisplayDate(activity.createdAt, language)}</time>
                  </li>
                ))}
              </ol>
            )}
          </section>

        </div>
      </div>
    </section>
  );
}

// ── Status Pipeline ───────────────────────────────────────
function StatusPipeline({ status }: { status: LeadStatus }) {
  const { language } = useLanguage();
  const currentIdx = PIPELINE_STATUSES.indexOf(status);

  if (status === "CANCELLED") {
    return (
      <div className="repairPipeline repairPipeline--cancelled">
        <span className="statusBadge statusBadge--cancelled">
          {getStatusLabel("CANCELLED", language)}
        </span>
      </div>
    );
  }

  return (
    <div className="repairPipeline">
      <div className="repairPipelineSteps">
        {PIPELINE_STATUSES.map((s, i) => {
          const isDone = i < currentIdx;
          const isActive = i === currentIdx;
          return (
            <Fragment key={s}>
              {i > 0 ? (
                <div className={`repairPipelineConnector${isDone ? " repairPipelineConnector--done" : ""}`} />
              ) : null}
              <div className="repairPipelineStepNode">
                <div className={`repairPipelineDot${isActive ? " repairPipelineDot--active" : ""}${isDone ? " repairPipelineDot--done" : ""}`} />
                <span className={`repairPipelineLabel${isActive ? " repairPipelineLabel--active" : ""}${isDone ? " repairPipelineLabel--done" : ""}`}>
                  {getStatusLabel(s, language)}
                </span>
              </div>
            </Fragment>
          );
        })}
      </div>
    </div>
  );
}

// ── Helper components ─────────────────────────────────────
function BackHeader({ title = "Lead details" }: { title?: string }) {
  const { t } = useLanguage();
  return (
    <div className="pageHeader">
      <div>
        <p className="eyebrow">{t("leads.repairOrder")}</p>
        <h2>{title}</h2>
      </div>
      <Link className="secondaryButton linkButton" to="/leads">
        {t("leadDetails.back")}
      </Link>
    </div>
  );
}

function InlineError({ message, onRetry }: { message: string; onRetry: () => void }) {
  const { t } = useLanguage();
  return (
    <div className="inlineError" role="alert">
      <span>{message}</span>
      <button className="ghostButton" type="button" onClick={onRetry}>{t("common.tryAgain")}</button>
    </div>
  );
}

function getInitials(name: string): string {
  const parts = name.trim().split(/\s+/);
  if (parts.length === 1) return parts[0].charAt(0).toUpperCase();
  return (parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
}

function formatCurrency(value: number | null, language: "en" | "ru") {
  return value === null ? "—" : formatDisplayCurrency(value, language);
}

function formatEffectiveFinalPrice(lead: Lead, language: "en" | "ru") {
  if (lead.finalPrice !== null) return formatCurrency(lead.effectivePrice, language);
  if (lead.effectivePrice !== null) return `${formatCurrency(lead.effectivePrice, language)} est.`;
  return "-";
}

function formatFileSize(bytes: number) {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`;
}

function formatContentType(value: string) {
  const labels: Record<string, string> = {
    "image/jpeg": "JPEG",
    "image/png": "PNG",
    "image/webp": "WebP",
    "application/pdf": "PDF"
  };
  return labels[value] ?? value;
}

function isImageContentType(value: string) {
  return value === "image/jpeg" || value === "image/png" || value === "image/webp";
}

function getPublicLinkUrl(publicLink: LeadPublicLink) {
  return `${window.location.origin}${publicLink.path}`;
}

function formatMaskedPublicLink(url: string, token: string) {
  const tokenSuffix = token.slice(-2).toUpperCase();
  try {
    const parsed = new URL(url);
    return `${parsed.host}/status/••••${tokenSuffix}`;
  } catch {
    return `leadfix/status/••••${tokenSuffix}`;
  }
}

function formatEnumLabel(value: string, language: "en" | "ru") {
  return getActivityTypeLabel(value as Activity["type"], language);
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

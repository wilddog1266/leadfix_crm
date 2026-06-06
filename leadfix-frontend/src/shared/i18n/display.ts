import type { ActivityType } from "../types/activity";
import type { UserRole } from "../types/auth";
import type { LeadStatus, RepairEventType } from "../types/lead";
import type { ReminderStatus } from "../types/reminder";
import type { AppLanguage } from "./LanguageContext";

const statusLabels: Record<AppLanguage, Record<string, string>> = {
  en: {
    NEW: "New",
    RECEIVED: "Received",
    DIAGNOSIS: "Diagnosis",
    IN_PROGRESS: "In progress",
    WAITING_PARTS: "Waiting for parts",
    READY: "Ready",
    COMPLETED: "Completed",
    CANCELLED: "Cancelled",
    OPEN: "Open"
  },
  ru: {
    NEW: "Новая",
    RECEIVED: "Принято",
    DIAGNOSIS: "Диагностика",
    IN_PROGRESS: "В работе",
    WAITING_PARTS: "Ожидает запчасти",
    READY: "Готово",
    COMPLETED: "Завершено",
    CANCELLED: "Отменено",
    OPEN: "Открыто"
  }
};

const roleLabels: Record<AppLanguage, Record<UserRole, string>> = {
  en: {
    OWNER: "Owner",
    MANAGER: "Manager",
    TECHNICIAN: "Technician"
  },
  ru: {
    OWNER: "Владелец",
    MANAGER: "Менеджер",
    TECHNICIAN: "Техник"
  }
};

const activityTypeLabels: Record<AppLanguage, Record<ActivityType, string>> = {
  en: {
    LEAD_CREATED: "Lead created",
    LEAD_UPDATED: "Lead updated",
    LEAD_STATUS_CHANGED: "Status changed",
    LEAD_DELETED: "Lead deleted",
    NOTE_CREATED: "Note added",
    NOTE_UPDATED: "Note updated",
    NOTE_DELETED: "Note deleted",
    CLIENT_CREATED: "Client created",
    CLIENT_UPDATED: "Client updated",
    CLIENT_DELETED: "Client deleted",
    CLIENT_ARCHIVED: "Client archived",
    CLIENT_RESTORED: "Client restored",
    REMINDER_CREATED: "Reminder created",
    REMINDER_UPDATED: "Reminder updated",
    REMINDER_COMPLETED: "Reminder completed",
    REMINDER_CANCELLED: "Reminder cancelled",
    REMINDER_REOPENED: "Reminder reopened",
    REMINDER_DELETED: "Reminder deleted",
    REMINDER_NOTIFICATION_SENT: "Telegram sent",
    REMINDER_NOTIFICATION_FAILED: "Telegram failed",
    ATTACHMENT_UPLOADED: "Attachment uploaded",
    ATTACHMENT_DELETED: "Attachment deleted",
    DEVICE_CREATED: "Device added",
    DEVICE_UPDATED: "Device updated",
    DEVICE_DELETED: "Device removed",
    REPAIR_EVENT_ADDED: "Repair event added"
  },
  ru: {
    LEAD_CREATED: "Заявка создана",
    LEAD_UPDATED: "Заявка обновлена",
    LEAD_STATUS_CHANGED: "Статус изменён",
    LEAD_DELETED: "Заявка удалена",
    NOTE_CREATED: "Заметка добавлена",
    NOTE_UPDATED: "Заметка обновлена",
    NOTE_DELETED: "Заметка удалена",
    CLIENT_CREATED: "Клиент создан",
    CLIENT_UPDATED: "Клиент обновлён",
    CLIENT_DELETED: "Клиент удалён",
    CLIENT_ARCHIVED: "Клиент архивирован",
    CLIENT_RESTORED: "Клиент восстановлен",
    REMINDER_CREATED: "Напоминание создано",
    REMINDER_UPDATED: "Напоминание обновлено",
    REMINDER_COMPLETED: "Напоминание выполнено",
    REMINDER_CANCELLED: "Напоминание отменено",
    REMINDER_REOPENED: "Напоминание открыто снова",
    REMINDER_DELETED: "Напоминание удалено",
    REMINDER_NOTIFICATION_SENT: "Telegram отправлен",
    REMINDER_NOTIFICATION_FAILED: "Ошибка Telegram",
    ATTACHMENT_UPLOADED: "Файл загружен",
    ATTACHMENT_DELETED: "Файл удалён",
    DEVICE_CREATED: "Устройство добавлено",
    DEVICE_UPDATED: "Устройство обновлено",
    DEVICE_DELETED: "Устройство удалено",
    REPAIR_EVENT_ADDED: "Событие ремонта добавлено"
  }
};

const repairEventTypeLabels: Record<AppLanguage, Record<RepairEventType, string>> = {
  en: {
    DEVICE_RECEIVED: "Device received",
    DIAGNOSIS_STARTED: "Diagnosis started",
    DIAGNOSIS_COMPLETED: "Diagnosis completed",
    WAITING_PARTS: "Waiting for parts",
    REPAIR_STARTED: "Repair started",
    REPAIR_COMPLETED: "Repair completed",
    QUALITY_CHECK: "Quality check",
    READY_FOR_PICKUP: "Ready for pickup",
    CANCELLED: "Cancelled",
    CUSTOM_NOTE: "Note"
  },
  ru: {
    DEVICE_RECEIVED: "Устройство принято",
    DIAGNOSIS_STARTED: "Диагностика начата",
    DIAGNOSIS_COMPLETED: "Диагностика завершена",
    WAITING_PARTS: "Ожидание запчастей",
    REPAIR_STARTED: "Ремонт начат",
    REPAIR_COMPLETED: "Ремонт завершён",
    QUALITY_CHECK: "Проверка качества",
    READY_FOR_PICKUP: "Готово к выдаче",
    CANCELLED: "Отменено",
    CUSTOM_NOTE: "Заметка"
  }
};

const contentTypeLabels: Record<AppLanguage, Record<string, string>> = {
  en: {
    "image/jpeg": "JPEG image",
    "image/png": "PNG image",
    "image/webp": "WebP image",
    "application/pdf": "PDF"
  },
  ru: {
    "image/jpeg": "Изображение JPEG",
    "image/png": "Изображение PNG",
    "image/webp": "Изображение WebP",
    "application/pdf": "PDF"
  }
};

export function getStatusLabel(status: LeadStatus | ReminderStatus | string, language: AppLanguage) {
  return statusLabels[language][status] ?? status;
}

export function getRoleLabel(role: UserRole, language: AppLanguage) {
  return roleLabels[language][role] ?? role;
}

export function getRepairEventTypeLabel(type: RepairEventType, language: AppLanguage) {
  return repairEventTypeLabels[language][type] ?? type;
}

export function getActivityTypeLabel(type: ActivityType, language: AppLanguage) {
  return activityTypeLabels[language][type] ?? type;
}

export function getActivityMessage(
  type: string,
  metadataJson: string | null,
  fallbackMessage: string,
  language: AppLanguage
): string {
  const label = activityTypeLabels[language][type as ActivityType];
  if (!label) {
    return fallbackMessage;
  }

  if (type === "LEAD_STATUS_CHANGED") {
    const metadata = parseMetadataJson(metadataJson);
    const from = metadata?.from ?? metadata?.oldStatus;
    const to = metadata?.to ?? metadata?.newStatus;
    if (typeof from === "string" && typeof to === "string") {
      const fromLabel = statusLabels[language][from] ?? from;
      const toLabel = statusLabels[language][to] ?? to;
      return language === "ru"
        ? `${fromLabel} → ${toLabel}`
        : `${fromLabel} → ${toLabel}`;
    }
  }

  if (type === "ATTACHMENT_UPLOADED" || type === "ATTACHMENT_DELETED") {
    const metadata = parseMetadataJson(metadataJson);
    const fileName = metadata?.fileName;
    if (typeof fileName === "string" && fileName.trim()) {
      return fileName;
    }
  }

  return label;
}

function parseMetadataJson(value: string | null): Record<string, unknown> | null {
  if (!value) return null;
  try {
    const parsed: unknown = JSON.parse(value);
    if (!parsed || Array.isArray(parsed) || typeof parsed !== "object") return null;
    return parsed as Record<string, unknown>;
  } catch {
    return null;
  }
}

export function formatDisplayDate(
  value: string,
  language: AppLanguage,
  options: Intl.DateTimeFormatOptions = { dateStyle: "medium", timeStyle: "short" }
) {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return value;
  }

  return new Intl.DateTimeFormat(language === "ru" ? "ru-RU" : "en-US", options).format(date);
}

export function formatDisplayCurrency(value: number | null | undefined, language: AppLanguage) {
  return new Intl.NumberFormat(language === "ru" ? "ru-RU" : "en-US", {
    style: "currency",
    currency: "USD",
    maximumFractionDigits: 0
  }).format(value ?? 0);
}

export function formatContentTypeLabel(value: string, language: AppLanguage) {
  return contentTypeLabels[language][value] ?? value;
}

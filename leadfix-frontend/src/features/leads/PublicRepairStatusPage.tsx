import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { ApiError } from "../../shared/api/client";
import { leadsApi } from "../../shared/api/leads";
import { LanguageToggle } from "../../shared/components/LanguageToggle";
import { Spinner } from "../../shared/components/Spinner";
import { ThemeToggle } from "../../shared/components/ThemeToggle";
import { formatDisplayDate, getStatusLabel } from "../../shared/i18n/display";
import { useLanguage } from "../../shared/i18n/LanguageContext";
import { useTelegramBackButton } from "../../shared/telegram/useTelegramBackButton";
import type { LeadStatus, PublicRepairStatus } from "../../shared/types/lead";

const PUBLIC_STATUS_STEPS: LeadStatus[] = [
  "NEW",
  "RECEIVED",
  "DIAGNOSIS",
  "IN_PROGRESS",
  "WAITING_PARTS",
  "READY",
  "COMPLETED"
];

export function PublicRepairStatusPage() {
  const { language, t } = useLanguage();
  const { token } = useParams();
  useTelegramBackButton();
  const [status, setStatus] = useState<PublicRepairStatus | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    loadStatus();
  }, [token]);

  async function loadStatus() {
    if (!token) {
      setError(t("publicStatus.incomplete"));
      setIsLoading(false);
      return;
    }

    setIsLoading(true);
    setError(null);

    try {
      setStatus(await leadsApi.getPublicRepairStatus(token));
    } catch (error) {
      setError(toErrorMessage(error, t("publicStatus.invalid")));
    } finally {
      setIsLoading(false);
    }
  }

  return (
    <main className="publicStatusPage">
      <section className="publicStatusShell">
        <div className="publicStatusBrand">
          <div className="publicStatusBrandMark">
            <span className="brandMark small">LF</span>
            <div>
              <p className="eyebrow">LeadFix</p>
              <h1>{t("publicStatus.title")}</h1>
            </div>
          </div>
          <div className="preferenceToggles">
            <ThemeToggle />
            <LanguageToggle />
          </div>
        </div>
        <p className="publicStatusTrustText">{t("publicStatus.trustText")}</p>

        {isLoading ? (
          <section className="publicStatusCard">
            <Spinner label={t("publicStatus.loading")} />
          </section>
        ) : error || !status ? (
          <section className="publicStatusCard publicStatusCard--error" role="alert">
            <p className="eyebrow">{t("publicStatus.unavailable")}</p>
            <h2>{t("publicStatus.notFoundTitle")}</h2>
            <p>{error ?? t("publicStatus.notFoundDesc")}</p>
            <button className="secondaryButton" type="button" onClick={loadStatus}>
              {t("common.tryAgain")}
            </button>
          </section>
        ) : (
          <section className="publicStatusCard">
            <div className="publicStatusHero">
              <div className="publicStatusTop">
                <div>
                  <p className="eyebrow">{t("publicStatus.currentStatus")}</p>
                  <h2>{getStatusLabel(status.status, language)}</h2>
                </div>
                <span className={`statusBadge statusBadge--${status.status.toLowerCase()}`}>
                  {getStatusLabel(status.status, language)}
                </span>
              </div>
              <p>{t("publicStatus.summaryText")}</p>
            </div>

            <div className="publicSummaryGrid">
              <div className="publicDevice">
                <span>{t("publicStatus.device")}</span>
                <strong>{status.deviceType}{status.deviceModel ? ` / ${status.deviceModel}` : ""}</strong>
              </div>
              <div className="publicDevice">
                <span>{t("publicStatus.customer")}</span>
                <strong>{status.customerName}</strong>
              </div>
            </div>

            <section className="publicProgressSection" aria-label={t("publicStatus.progressTitle")}>
              <div className="panelHeaderRow">
                <div>
                  <p className="eyebrow">{t("publicStatus.progressEyebrow")}</p>
                  <h3>{t("publicStatus.progressTitle")}</h3>
                </div>
              </div>
              <StatusProgress status={status.status} />
              {status.status === "CANCELLED" ? (
                <p className="publicStatusNote publicStatusNote--warning">{t("publicStatus.cancelledHelp")}</p>
              ) : null}
            </section>

            <div className="detailsGrid publicDetailsGrid">
              <DetailItem label={t("publicStatus.created")} value={formatDisplayDate(status.createdAt, language)} />
              <DetailItem label={t("publicStatus.updated")} value={formatDisplayDate(status.updatedAt, language)} />
              {status.completedAt ? <DetailItem label={t("publicStatus.completed")} value={formatDisplayDate(status.completedAt, language)} /> : null}
              {status.cancelledAt ? <DetailItem label={t("publicStatus.cancelled")} value={formatDisplayDate(status.cancelledAt, language)} /> : null}
            </div>

            <section className="publicContactPanel">
              <p className="eyebrow">{t("publicStatus.questions")}</p>
              <p>{t("publicStatus.contactHelp")}</p>
            </section>

            <p className="publicStatusNote">{t("publicStatus.note")}</p>
          </section>
        )}

        <Link className="publicHomeLink" to="/login">
          {t("publicStatus.staffLogin")}
        </Link>
      </section>
    </main>
  );
}

function StatusProgress({ status }: { status: LeadStatus }) {
  const { language } = useLanguage();

  if (status === "CANCELLED") {
    return (
      <div className="publicStatusCancelled">
        <span className="statusBadge statusBadge--cancelled">{getStatusLabel(status, language)}</span>
      </div>
    );
  }

  const currentIndex = PUBLIC_STATUS_STEPS.indexOf(status);

  return (
    <div className="publicProgressRail">
      {PUBLIC_STATUS_STEPS.map((step, index) => {
        const isDone = index < currentIndex;
        const isActive = index === currentIndex;
        return (
          <div className={`publicProgressStep${isDone ? " publicProgressStep--done" : ""}${isActive ? " publicProgressStep--active" : ""}`} key={step}>
            <span className="publicProgressDot" />
            <span>{getStatusLabel(step, language)}</span>
          </div>
        );
      })}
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

function toErrorMessage(error: unknown, notFoundMessage: string) {
  if (error instanceof ApiError) {
    if (error.status === 404) {
      return notFoundMessage;
    }

    return error.message;
  }

  if (error instanceof Error) {
    return error.message;
  }

  return "Something went wrong. Please try again.";
}

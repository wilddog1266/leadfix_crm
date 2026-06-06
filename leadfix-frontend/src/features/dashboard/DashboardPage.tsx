import { useEffect, useMemo, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { dashboardApi } from "../../shared/api/dashboard";
import { ApiError } from "../../shared/api/client";
import { Spinner } from "../../shared/components/Spinner";
import {
  getActivityTypeLabel,
  getStatusLabel,
  formatDisplayCurrency,
  formatDisplayDate
} from "../../shared/i18n/display";
import { useLanguage } from "../../shared/i18n/LanguageContext";
import { useAuth } from "../../shared/hooks/useAuth";
import type {
  DashboardSummary,
  LeadStatusDistributionItem,
  RecentActivity
} from "../../shared/types/dashboard";

type DashboardState = {
  summary: DashboardSummary | null;
  statuses: LeadStatusDistributionItem[];
  activities: RecentActivity[];
};

const emptyDashboard: DashboardState = {
  summary: null,
  statuses: [],
  activities: []
};

export function DashboardPage() {
  const { language, t } = useLanguage();
  const { user } = useAuth();
  const navigate = useNavigate();
  const [dashboard, setDashboard] = useState<DashboardState>(emptyDashboard);
  const [isLoading, setIsLoading] = useState(true);
  const [isRefreshing, setIsRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const isManager = user?.role === "OWNER" || user?.role === "MANAGER";

  async function loadDashboard(isManualRefresh = false) {
    setError(null);
    if (isManualRefresh) {
      setIsRefreshing(true);
    } else {
      setIsLoading(true);
    }

    try {
      const [summary, statuses, activities] = await Promise.all([
        dashboardApi.summary(),
        dashboardApi.leadStatuses(),
        dashboardApi.recentActivities(12)
      ]);

      setDashboard({
        summary,
        statuses,
        activities: activities.content
      });
    } catch (loadError) {
      setError(toErrorMessage(loadError));
    } finally {
      setIsLoading(false);
      setIsRefreshing(false);
    }
  }

  useEffect(() => {
    loadDashboard();
  }, []);

  const totalStatusCount = useMemo(
    () => dashboard.statuses.reduce((total, item) => total + item.count, 0),
    [dashboard.statuses]
  );

  const greeting = getGreeting(t);
  const dateStr = formatCurrentDate(language);

  if (isLoading) {
    return (
      <section className="pageStack">
        <CockpitHeader
          greeting={greeting}
          userName={user?.fullName ?? ""}
          date={dateStr}
          onRefresh={() => loadDashboard(true)}
          isRefreshing={isRefreshing}
          t={t}
        />
        <div className="dashboardLoading">
          <Spinner label={t("dashboard.loading")} />
        </div>
      </section>
    );
  }

  const summary = dashboard.summary;
  const activeCount = summary
    ? summary.newLeads +
      summary.receivedLeads +
      summary.diagnosisLeads +
      summary.inProgressLeads +
      summary.waitingPartsLeads +
      summary.readyLeads
    : 0;

  const hasRevenue =
    summary && (summary.estimatedRevenue > 0 || summary.completedRevenue > 0);

  return (
    <section className="pageStack">
      <CockpitHeader
        greeting={greeting}
        userName={user?.fullName ?? ""}
        date={dateStr}
        onRefresh={() => loadDashboard(true)}
        isRefreshing={isRefreshing}
        t={t}
      />

      {error ? (
        <section className="dashboardError" role="alert">
          <div>
            <h3>{t("dashboard.errorTitle")}</h3>
            <p>{error}</p>
          </div>
          <button
            className="secondaryButton"
            type="button"
            onClick={() => loadDashboard(true)}
          >
            {t("common.tryAgain")}
          </button>
        </section>
      ) : null}

      {isManager ? (
        <div className="cockpitQuickActions">
          <button
            className="cockpitQuickAction"
            type="button"
            onClick={() => navigate("/leads")}
          >
            <span className="cockpitQuickActionIcon">+</span>
            <span>{t("dashboard.newRepairOrder")}</span>
          </button>
          <button
            className="cockpitQuickAction"
            type="button"
            onClick={() => navigate("/clients")}
          >
            <span className="cockpitQuickActionIcon">+</span>
            <span>{t("dashboard.newClient")}</span>
          </button>
          <button
            className="cockpitQuickAction"
            type="button"
            onClick={() => navigate("/reminders")}
          >
            <span className="cockpitQuickActionIcon">+</span>
            <span>{t("dashboard.newReminder")}</span>
          </button>
        </div>
      ) : null}

      {/* ── Urgent Work ── */}
      <section>
        <div className="cockpitSectionHeader">
          <h3>{t("dashboard.urgentWork")}</h3>
        </div>
        {summary ? (
          <UrgentWorkGrid summary={summary} t={t} />
        ) : null}
      </section>

      {/* ── Repair Queue ── */}
      <section>
        <div className="cockpitSectionHeader">
          <h3>{t("dashboard.repairQueue")}</h3>
        </div>
        {summary ? (
          <StatusGrid summary={summary} language={language} t={t} />
        ) : null}
      </section>

      {/* ── At a Glance + Reminders ── */}
      <div className="cockpitTwoCol">
        <section className="cockpitPanel">
          <div className="cockpitPanelHeader">
            <h3>{t("dashboard.atAGlance")}</h3>
          </div>
          {summary ? (
            <div className="cockpitKpiGrid">
              <div className="cockpitKpiItem">
                <span className="cockpitKpiValue">{activeCount}</span>
                <span className="cockpitKpiLabel">
                  {t("dashboard.activeRepairs")}
                </span>
              </div>
              <div className="cockpitKpiItem">
                <span className="cockpitKpiValue">
                  {summary.completedLeads}
                </span>
                <span className="cockpitKpiLabel">
                  {t("dashboard.completedMonth")}
                </span>
              </div>
              <div className="cockpitKpiItem">
                <span className="cockpitKpiValue">
                  {summary.totalClients}
                </span>
                <span className="cockpitKpiLabel">
                  {t("dashboard.totalClients")}
                </span>
              </div>
              <div className="cockpitKpiItem">
                <span className="cockpitKpiValue">
                  {summary.dueTodayReminders}
                </span>
                <span className="cockpitKpiLabel">
                  {t("dashboard.remindersToday")}
                </span>
              </div>
            </div>
          ) : null}
        </section>

        <section className="cockpitPanel">
          <div className="cockpitPanelHeader">
            <h3>{t("dashboard.remindersSection")}</h3>
            <Link className="cockpitPanelLink" to="/reminders">
              {t("dashboard.viewAllReminders")}
            </Link>
          </div>
          {summary &&
          (summary.overdueReminders > 0 || summary.dueTodayReminders > 0) ? (
            <div className="cockpitReminderCards">
              {summary.overdueReminders > 0 ? (
                <Link
                  className="cockpitReminderCard cockpitReminderCard--danger"
                  to="/reminders?overdue=true"
                >
                  <span className="cockpitReminderCount">
                    {summary.overdueReminders}
                  </span>
                  <span className="cockpitReminderLabel">
                    {t("dashboard.overdueCount")}
                  </span>
                </Link>
              ) : null}
              {summary.dueTodayReminders > 0 ? (
                <Link
                  className="cockpitReminderCard"
                  to="/reminders?due=today"
                >
                  <span className="cockpitReminderCount">
                    {summary.dueTodayReminders}
                  </span>
                  <span className="cockpitReminderLabel">
                    {t("dashboard.dueTodayCount")}
                  </span>
                </Link>
              ) : null}
            </div>
          ) : (
            <div className="cockpitEmptyMini">
              <p className="cockpitEmptyMiniTitle">
                {t("dashboard.noReminders")}
              </p>
              <p className="cockpitEmptyMiniDesc">
                {t("dashboard.noRemindersDesc")}
              </p>
            </div>
          )}
        </section>
      </div>

      {/* ── Revenue — manager only ── */}
      {isManager ? (
        <section className="cockpitPanel">
          <div className="cockpitPanelHeader">
            <h3>{t("dashboard.revenue")}</h3>
          </div>
          {hasRevenue && summary ? (
            <div className="cockpitRevenueRow">
              <div className="cockpitRevenueItem">
                <span className="cockpitRevenueLabel">
                  {t("dashboard.estimated")}
                </span>
                <span className="cockpitRevenueValue">
                  {formatDisplayCurrency(summary.estimatedRevenue, language)}
                </span>
              </div>
              <div className="cockpitRevenueDivider" />
              <div className="cockpitRevenueItem">
                <span className="cockpitRevenueLabel">
                  {t("dashboard.completedRev")}
                </span>
                <span className="cockpitRevenueValue cockpitRevenueValue--accent">
                  {formatDisplayCurrency(summary.completedRevenue, language)}
                </span>
              </div>
            </div>
          ) : (
            <div className="cockpitEmptyMini">
              <p className="cockpitEmptyMiniTitle">
                {t("dashboard.noRevenueData")}
              </p>
              <p className="cockpitEmptyMiniDesc">
                {t("dashboard.noRevenueDataDesc")}
              </p>
            </div>
          )}
        </section>
      ) : null}

      {/* ── Recent Activity ── */}
      <section className="cockpitPanel">
        <div className="cockpitPanelHeader">
          <h3>{t("dashboard.recentActivities")}</h3>
          <Link className="cockpitPanelLink" to="/activities">
            {t("common.all")}
          </Link>
        </div>
        {dashboard.activities.length === 0 ? (
          <div className="cockpitEmptyMini">
            <p className="cockpitEmptyMiniTitle">
              {t("dashboard.noRecentActivity")}
            </p>
            <p className="cockpitEmptyMiniDesc">
              {t("dashboard.noRecentActivityDesc")}
            </p>
          </div>
        ) : (
          <div className="cockpitActivityFeed">
            {dashboard.activities.map((activity) => (
              <ActivityFeedItem
                key={activity.id}
                activity={activity}
                language={language}
                t={t}
              />
            ))}
          </div>
        )}
      </section>
    </section>
  );
}

/* ── Sub-components ── */

function CockpitHeader({
  greeting,
  userName,
  date,
  onRefresh,
  isRefreshing,
  t
}: {
  greeting: string;
  userName: string;
  date: string;
  onRefresh: () => void;
  isRefreshing: boolean;
  t: (key: string) => string;
}) {
  return (
    <div className="cockpitHeader">
      <div className="cockpitHeaderLeft">
        <h2 className="cockpitGreeting">
          {greeting}, {firstName(userName)}
        </h2>
        <span className="cockpitDate">{date}</span>
      </div>
      <button
        className="secondaryButton"
        type="button"
        onClick={onRefresh}
        disabled={isRefreshing}
      >
        {isRefreshing ? (
          <Spinner label={t("common.refreshing")} />
        ) : (
          t("common.refresh")
        )}
      </button>
    </div>
  );
}

function UrgentWorkGrid({
  summary,
  t
}: {
  summary: DashboardSummary;
  t: (key: string) => string;
}) {
  const cards = [
    {
      count: summary.overdueReminders,
      label: t("dashboard.overdueRemindersLabel"),
      to: "/reminders?overdue=true",
      variant: "danger" as const
    },
    {
      count: summary.waitingPartsLeads,
      label: t("dashboard.waitingForPartsLabel"),
      to: "/leads?status=WAITING_PARTS",
      variant: "warning" as const
    },
    {
      count: summary.readyLeads,
      label: t("dashboard.readyForPickupLabel"),
      to: "/leads?status=READY",
      variant: "success" as const
    },
    {
      count: summary.newLeads,
      label: t("dashboard.newOrdersLabel"),
      to: "/leads?status=NEW",
      variant: "accent" as const
    }
  ];

  return (
    <div className="urgentGrid">
      {cards.map((card) => {
        const isZero = card.count === 0;
        const className = [
          "urgentCard",
          `urgentCard--${card.variant}`,
          isZero ? "urgentCard--zero" : ""
        ]
          .filter(Boolean)
          .join(" ");

        if (isZero) {
          return (
            <div key={card.label} className={className} aria-label={card.label}>
              <div className="urgentCardTop">
                <span className="urgentCardCount">{card.count}</span>
              </div>
              <span className="urgentCardLabel">{card.label}</span>
            </div>
          );
        }

        return (
          <Link key={card.label} className={className} to={card.to}>
            <div className="urgentCardTop">
              <span className="urgentCardCount">{card.count}</span>
              <span className="urgentCardArrow" aria-hidden="true">→</span>
            </div>
            <span className="urgentCardLabel">{card.label}</span>
          </Link>
        );
      })}
    </div>
  );
}

type StatusCardDef = {
  status: string;
  label: string;
  value: number;
  to: string;
};

function StatusGrid({
  summary,
  language,
  t
}: {
  summary: DashboardSummary;
  language: "en" | "ru";
  t: (key: string) => string;
}) {
  const cards: StatusCardDef[] = [
    { status: "NEW", label: t("dashboard.newLeads"), value: summary.newLeads, to: "/leads?status=NEW" },
    { status: "RECEIVED", label: t("dashboard.received"), value: summary.receivedLeads, to: "/leads?status=RECEIVED" },
    { status: "DIAGNOSIS", label: t("dashboard.diagnosis"), value: summary.diagnosisLeads, to: "/leads?status=DIAGNOSIS" },
    { status: "IN_PROGRESS", label: t("dashboard.inProgress"), value: summary.inProgressLeads, to: "/leads?status=IN_PROGRESS" },
    { status: "WAITING_PARTS", label: t("dashboard.waitingParts"), value: summary.waitingPartsLeads, to: "/leads?status=WAITING_PARTS" },
    { status: "READY", label: t("dashboard.ready"), value: summary.readyLeads, to: "/leads?status=READY" },
    { status: "COMPLETED", label: t("dashboard.completed"), value: summary.completedLeads, to: "/leads?status=COMPLETED" },
    { status: "CANCELLED", label: t("dashboard.cancelled"), value: summary.cancelledLeads, to: "/leads?status=CANCELLED" }
  ];

  void language;

  return (
    <div className="cockpitStatusGrid">
      {cards.map((card) => (
        <Link
          key={card.status}
          className={`cockpitStatusCard cockpitStatusCard--${card.status.toLowerCase()}`}
          to={card.to}
        >
          <span className="cockpitStatusCount">{card.value}</span>
          <span className="cockpitStatusLabel">{card.label}</span>
        </Link>
      ))}
    </div>
  );
}

function ActivityFeedItem({
  activity,
  language,
  t
}: {
  activity: RecentActivity;
  language: "en" | "ru";
  t: (key: string) => string;
}) {
  const dotClass = `cockpitActivityDot cockpitActivityDot--${activity.type.toLowerCase()}`;

  return (
    <div className="cockpitActivityFeedItem">
      <div className={dotClass} aria-hidden="true" />
      <div className="cockpitActivityBody">
        <p className="cockpitActivityMessage">{activity.message}</p>
        {activity.leadId ? (
          <Link
            className="cockpitActivityOrderLink"
            to={`/leads/${activity.leadId}`}
          >
            {activity.leadCustomerName
              ? `${t("dashboard.viewOrder")} · ${activity.leadCustomerName}`
              : t("dashboard.viewOrder")}
            {" →"}
          </Link>
        ) : null}
        <span className="cockpitActivityTime">
          {formatDisplayDate(activity.createdAt, language)}
          {activity.actorName ? ` · ${activity.actorName}` : ""}
        </span>
      </div>
    </div>
  );
}

/* ── Helpers ── */

function getGreeting(t: (key: string) => string): string {
  const hour = new Date().getHours();
  if (hour < 12) return t("dashboard.greeting");
  if (hour < 18) return t("dashboard.greetingAfternoon");
  return t("dashboard.greetingEvening");
}

function firstName(fullName: string): string {
  return fullName.split(" ")[0] || fullName;
}

function formatCurrentDate(language: "en" | "ru"): string {
  return new Intl.DateTimeFormat(language === "ru" ? "ru-RU" : "en-US", {
    weekday: "long",
    month: "long",
    day: "numeric"
  }).format(new Date());
}

function toErrorMessage(error: unknown) {
  if (error instanceof ApiError) {
    return error.message;
  }

  if (error instanceof Error) {
    return error.message;
  }

  return "Something went wrong while loading dashboard data.";
}

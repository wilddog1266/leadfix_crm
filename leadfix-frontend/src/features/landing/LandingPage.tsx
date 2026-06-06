import { Link } from "react-router-dom";
import { LanguageToggle } from "../../shared/components/LanguageToggle";
import { ThemeToggle } from "../../shared/components/ThemeToggle";
import { useAuth } from "../../shared/hooks/useAuth";
import { useLanguage } from "../../shared/i18n/LanguageContext";

const featureKeys = [
  "repairOrders",
  "deviceHistory",
  "telegramNotifications",
  "reminders",
  "customerStatus"
] as const;

type FeatureKey = typeof featureKeys[number];

const workStepKeys = ["createOrder", "trackWorkflow", "notifyPeople"] as const;
const businessKeys = ["phoneRepair", "computerService", "electronicsRepair", "smallTeams", "privateMasters"] as const;

export function LandingPage() {
  const { isAuthenticated } = useAuth();
  const { t } = useLanguage();
  const primaryCtaPath = isAuthenticated ? "/dashboard" : "/login";

  return (
    <main className="landingPage">
      <div className="landingDarkZone">
        <header className="landingNav">
          <Link className="landingBrand" to="/">
            <span className="brandMark small">LF</span>
            <span>LeadFix</span>
          </Link>
          <div className="landingNavActions">
            <div className="preferenceToggles">
              <ThemeToggle />
              <LanguageToggle />
            </div>
            <Link className="secondaryButton" to={primaryCtaPath}>
              {isAuthenticated ? t("landing.openWorkspace") : t("auth.loginButton")}
            </Link>
          </div>
        </header>

        <section className="landingHero">
          <div className="landingHeroCopy">
            <p className="eyebrow">{t("landing.eyebrow")}</p>
            <h1>{t("landing.heroTitle")}</h1>
            <p>{t("landing.heroSubtitle")}</p>
            <div className="landingHeroActions">
              <Link className="primaryButton" to={primaryCtaPath}>
                {isAuthenticated ? t("landing.openWorkspace") : t("landing.getStarted")}
              </Link>
              <Link className="secondaryButton" to="/register">
                {t("landing.createAccount")}
              </Link>
            </div>
          </div>

          <div className="landingDashboardPreview" aria-hidden="true">
            <div className="landingPreviewSidebar">
              <span className="brandMark small">LF</span>
              <span className="landingPreviewNavItem landingPreviewNavItem--active">
                <MiniIcon name="clipboard" />
                <i />
              </span>
              <span className="landingPreviewNavItem">
                <MiniIcon name="phoneHistory" />
                <i />
              </span>
              <span className="landingPreviewNavItem">
                <MiniIcon name="bellCheck" />
                <i />
              </span>
            </div>
            <div className="landingPreviewMain">
              <div className="landingPreviewTop">
                <div>
                  <span>{t("landing.previewQueue")}</span>
                  <strong>18</strong>
                </div>
                <div className="landingPreviewChart">
                  <i />
                  <i />
                  <i />
                  <i />
                </div>
              </div>
              <div className="landingPreviewKpis">
                <span><strong>6</strong>{t("landing.previewReady")}<i /></span>
                <span><strong>4</strong>{t("landing.previewParts")}<i /></span>
                <span><strong>9</strong>{t("landing.previewTasks")}<i /></span>
              </div>
              <div className="landingPreviewRows">
                <PreviewRow device="iPhone 14 Pro" issue={t("landing.previewIssueScreen")} status={t("landing.previewStatusReady")} tone="ready" />
                <PreviewRow device="MacBook Air" issue={t("landing.previewIssueKeyboard")} status={t("landing.previewStatusProgress")} tone="progress" />
                <PreviewRow device="Galaxy S23" issue={t("landing.previewIssueBattery")} status={t("landing.previewStatusParts")} tone="waiting" />
              </div>
            </div>
          </div>
        </section>
      </div>

      <section className="landingFeatures" aria-label={t("landing.featuresTitle")}>
        <div className="landingFeaturesInner">
          <div className="landingSectionHeader">
            <p className="eyebrow">{t("landing.featuresEyebrow")}</p>
            <h2>{t("landing.featuresTitle")}</h2>
          </div>
          <div className="landingFeatureGrid">
            {featureKeys.map((key) => (
              <article className={`landingFeatureCard landingFeatureCard--${key}`} key={key}>
                <span className="landingFeatureIcon" aria-hidden="true">
                  <FeatureIcon name={key} />
                </span>
                <h3>{t(`landing.features.${key}.title`)}</h3>
                <p>{t(`landing.features.${key}.description`)}</p>
              </article>
            ))}
          </div>
        </div>
      </section>

      <section className="landingHow" aria-label={t("landing.how.title")}>
        <div className="landingHowInner">
          <div className="landingSectionHeader">
            <p className="eyebrow">{t("landing.how.eyebrow")}</p>
            <h2>{t("landing.how.title")}</h2>
          </div>
          <div className="landingStepGrid">
            {workStepKeys.map((key, index) => (
              <article className="landingStepCard" key={key}>
                <span className="landingStepNumber">{String(index + 1).padStart(2, "0")}</span>
                <h3>{t(`landing.how.steps.${key}.title`)}</h3>
                <p>{t(`landing.how.steps.${key}.description`)}</p>
              </article>
            ))}
          </div>
        </div>
      </section>

      <section className="landingBusinesses" aria-label={t("landing.businesses.title")}>
        <div className="landingBusinessesInner">
          <div className="landingSectionHeader landingSectionHeader--center">
            <p className="eyebrow">{t("landing.businesses.eyebrow")}</p>
            <h2>{t("landing.businesses.title")}</h2>
          </div>
          <div className="landingBusinessChips">
            {businessKeys.map((key) => (
              <span className="landingBusinessChip" key={key}>{t(`landing.businesses.items.${key}`)}</span>
            ))}
          </div>
        </div>
      </section>

      <section className="landingFinalCta">
        <div className="landingFinalCtaInner">
          <div>
            <p className="eyebrow">{t("landing.finalCta.eyebrow")}</p>
            <h2>{t("landing.finalCta.title")}</h2>
            <p>{t("landing.finalCta.description")}</p>
          </div>
          <div className="landingFinalActions">
            <Link className="primaryButton" to={primaryCtaPath}>
              {isAuthenticated ? t("landing.openWorkspace") : t("auth.loginButton")}
            </Link>
            <Link className="secondaryButton" to="/register">
              {t("landing.createAccount")}
            </Link>
          </div>
        </div>
      </section>
    </main>
  );
}

function PreviewRow({ device, issue, status, tone }: { device: string; issue: string; status: string; tone: "ready" | "progress" | "waiting" }) {
  return (
    <div className="landingPreviewRow">
      <span className="landingPreviewDevice">
        <MiniIcon name="device" />
      </span>
      <div>
        <strong>{device}</strong>
        <span>{issue}</span>
        <i className={`landingPreviewProgress landingPreviewProgress--${tone}`} />
      </div>
      <em className={`landingPreviewStatus landingPreviewStatus--${tone}`}>{status}</em>
    </div>
  );
}

function FeatureIcon({ name }: { name: FeatureKey }) {
  if (name === "repairOrders") {
    return (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M9 4h6l1 2h3v15H5V6h3l1-2Z" />
        <path d="M9 10h6M9 14h4" />
        <path d="m15.5 17.5 3-3 1.5 1.5-3 3-2 .5.5-2Z" />
      </svg>
    );
  }

  if (name === "deviceHistory") {
    return (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <rect x="7" y="3" width="10" height="18" rx="2.5" />
        <path d="M11 18h2" />
        <path d="M19 8a5 5 0 0 1-1 6.6M19 8h-3M19 8v3" />
      </svg>
    );
  }

  if (name === "telegramNotifications") {
    return (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M21 4 3.5 11.3l6.7 2.2L17 8.2l-5.1 6.6 5.9 4.2L21 4Z" />
        <path d="m10.2 13.5 1.1 5.1 2.5-3" />
      </svg>
    );
  }

  if (name === "reminders") {
    return (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M7 10a5 5 0 0 1 10 0v3.5l1.5 2.5h-13L7 13.5V10Z" />
        <path d="M10 19a2 2 0 0 0 4 0" />
        <path d="m9.5 11.5 1.8 1.8 3.4-3.6" />
      </svg>
    );
  }

  return (
    <svg viewBox="0 0 24 24" aria-hidden="true">
      <path d="M12 3 5.5 5.5v5.2c0 4.2 2.6 7.8 6.5 9.3 3.9-1.5 6.5-5.1 6.5-9.3V5.5L12 3Z" />
      <path d="M9.5 12.5h5a2 2 0 0 0 0-4h-1.2" />
      <path d="M14.5 11.5h-5a2 2 0 0 0 0 4h1.2" />
    </svg>
  );
}

function MiniIcon({ name }: { name: "clipboard" | "phoneHistory" | "bellCheck" | "device" }) {
  if (name === "clipboard") {
    return (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M9 4h6l1 2h2v14H6V6h2l1-2Z" />
        <path d="M9 11h6M9 15h4" />
      </svg>
    );
  }

  if (name === "phoneHistory") {
    return (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <rect x="8" y="3" width="8" height="18" rx="2" />
        <path d="M18 8a4 4 0 0 1-.8 5.2M18 8h-2.5M18 8v2.5" />
      </svg>
    );
  }

  if (name === "bellCheck") {
    return (
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M7.5 11a4.5 4.5 0 0 1 9 0v3l1.3 2.2H6.2L7.5 14v-3Z" />
        <path d="M10.5 19a1.7 1.7 0 0 0 3 0" />
        <path d="m10 11.5 1.4 1.4 2.7-2.9" />
      </svg>
    );
  }

  return (
    <svg viewBox="0 0 24 24" aria-hidden="true">
      <rect x="7" y="3" width="10" height="18" rx="2.5" />
      <path d="M10 7h4M11 18h2" />
    </svg>
  );
}

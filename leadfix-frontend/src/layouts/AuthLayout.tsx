import { Outlet } from "react-router-dom";
import { LanguageToggle } from "../shared/components/LanguageToggle";
import { ThemeToggle } from "../shared/components/ThemeToggle";
import { useLanguage } from "../shared/i18n/LanguageContext";

export function AuthLayout() {
  const { t } = useLanguage();

  return (
    <main className="authPage">
      <section className="authIntro">
        <div className="authIntroContent">
          <div className="authBrandLockup">
            <div className="brandMark">LF</div>
            <div>
              <span>LeadFix</span>
              <strong>CRM</strong>
            </div>
          </div>
          <h1>LeadFix CRM</h1>
          <p>{t("auth.intro")}</p>
          <div className="authBenefitGrid" aria-label={t("auth.benefitsLabel")}>
            <span>{t("auth.benefitOrders")}</span>
            <span>{t("auth.benefitTelegram")}</span>
            <span>{t("auth.benefitHistory")}</span>
            <span>{t("auth.benefitReminders")}</span>
          </div>
        </div>
        <div className="authWorkbenchPreview" aria-hidden="true">
          <div className="authWorkbenchTop">
            <span />
            <span />
            <span />
          </div>
          <div className="authWorkbenchBoard">
            <aside className="authWorkbenchSidebar">
              <span className="authWorkbenchLogo">LF</span>
              <span className="authWorkbenchNavItem authWorkbenchNavItem--active" />
              <span className="authWorkbenchNavItem" />
              <span className="authWorkbenchNavItem" />
            </aside>
            <div className="authWorkbenchContent">
              <div className="authWorkbenchHeader">
                <span>Repair queue</span>
                <strong>24</strong>
              </div>
              <div className="authWorkbenchKpis">
                <span>
                  <strong>7</strong>
                  Ready
                </span>
                <span>
                  <strong>3</strong>
                  Parts
                </span>
              </div>
              <div className="authWorkbenchRows">
                <div className="authRepairRow">
                  <span className="authRepairDevice" />
                  <div>
                    <strong>iPhone 14</strong>
                    <span>Screen replacement</span>
                  </div>
                  <em className="authStatusPill authStatusPill--ready">Ready</em>
                </div>
                <div className="authRepairRow">
                  <span className="authRepairDevice" />
                  <div>
                    <strong>MacBook Air</strong>
                    <span>Keyboard diagnosis</span>
                  </div>
                  <em className="authStatusPill authStatusPill--progress">Repair</em>
                </div>
                <div className="authRepairRow">
                  <span className="authRepairDevice" />
                  <div>
                    <strong>Galaxy S23</strong>
                    <span>Battery service</span>
                  </div>
                  <em className="authStatusPill authStatusPill--waiting">Parts</em>
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>
      <section className="authPanel" aria-label="Authentication">
        <div className="authPanelTop preferenceToggles">
          <ThemeToggle />
          <LanguageToggle />
        </div>
        <Outlet />
      </section>
    </main>
  );
}

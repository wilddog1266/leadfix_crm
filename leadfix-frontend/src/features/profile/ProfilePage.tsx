import { useEffect, useState } from "react";
import { telegramConfigApi } from "../../shared/api/telegramConfig";
import { LanguageToggle } from "../../shared/components/LanguageToggle";
import { ThemeToggle } from "../../shared/components/ThemeToggle";
import { useAuth } from "../../shared/hooks/useAuth";
import { formatDisplayDate, getRoleLabel } from "../../shared/i18n/display";
import { useLanguage } from "../../shared/i18n/LanguageContext";
import { useTelegram } from "../../shared/telegram/TelegramContext";

export function ProfilePage() {
  const { user, linkTelegram, linkTelegramInvite, unlinkTelegram } = useAuth();
  const { language, t } = useLanguage();
  const { isTelegramWebApp, initData, startParam, triggerSuccess } = useTelegram();
  const [isLinkingTelegram, setIsLinkingTelegram] = useState(false);
  const [isLinkingTelegramInvite, setIsLinkingTelegramInvite] = useState(false);
  const [isUnlinkingTelegram, setIsUnlinkingTelegram] = useState(false);
  const [showUnlinkConfirm, setShowUnlinkConfirm] = useState(false);
  const [telegramLinkError, setTelegramLinkError] = useState<string | null>(null);
  const [telegramLinkNotice, setTelegramLinkNotice] = useState<string | null>(null);
  const [telegramInviteError, setTelegramInviteError] = useState<string | null>(null);
  const [telegramMiniAppUrl, setTelegramMiniAppUrl] = useState<string | null>(null);

  const canLinkTelegram = isTelegramWebApp && Boolean(initData) && Boolean(user) && !user?.telegramLinked;
  const showTelegramInviteCard = Boolean(user) && isTelegramWebApp && Boolean(initData) && startParam?.kind === "telegram-invite" && !user?.telegramLinked;
  const telegramDisplayName = [user?.telegramFirstName, user?.telegramLastName].filter(Boolean).join(" ");
  const telegramIdentity = [
    user?.telegramUsername ? `@${user.telegramUsername}` : null,
    telegramDisplayName || null
  ].filter(Boolean).join(" · ");
  const userInitials = getInitials(user?.fullName ?? user?.email ?? "LF");
  const createdAt = user?.createdAt
    ? formatDisplayDate(user.createdAt, language, { dateStyle: "medium" })
    : t("profile.notAvailable");
  const telegramLinkedAt = user?.telegramLinkedAt
    ? formatDisplayDate(user.telegramLinkedAt, language, { dateStyle: "medium" })
    : null;

  useEffect(() => {
    let isMounted = true;

    telegramConfigApi.getPublicConfig()
      .then((config) => {
        if (isMounted) {
          setTelegramMiniAppUrl(config.miniAppUrl);
        }
      })
      .catch(() => {
        if (isMounted) {
          setTelegramMiniAppUrl(null);
        }
      });

    return () => {
      isMounted = false;
    };
  }, []);

  async function handleTelegramLink() {
    if (!initData) {
      return;
    }

    setIsLinkingTelegram(true);
    setTelegramLinkError(null);
    setTelegramLinkNotice(null);

    try {
      await linkTelegram(initData);
      triggerSuccess();
      setTelegramLinkNotice(t("auth.telegramLinkedSuccess"));
    } catch (error) {
      setTelegramLinkError(error instanceof Error ? error.message : t("auth.telegramLinkFailed"));
    } finally {
      setIsLinkingTelegram(false);
    }
  }

  async function handleTelegramInviteLink() {
    if (!initData || startParam?.kind !== "telegram-invite") {
      return;
    }

    setIsLinkingTelegramInvite(true);
    setTelegramInviteError(null);
    setTelegramLinkNotice(null);

    try {
      await linkTelegramInvite(initData, startParam.value);
      triggerSuccess();
      setTelegramLinkNotice(t("auth.telegramInviteLinkedSuccess"));
    } catch (error) {
      setTelegramInviteError(error instanceof Error ? error.message : t("auth.telegramInviteLinkFailed"));
    } finally {
      setIsLinkingTelegramInvite(false);
    }
  }

  async function handleTelegramUnlink() {
    setIsUnlinkingTelegram(true);
    setTelegramLinkError(null);
    setTelegramLinkNotice(null);

    try {
      await unlinkTelegram();
      triggerSuccess();
      setTelegramLinkNotice(t("auth.telegramUnlinkSuccess"));
      setShowUnlinkConfirm(false);
    } catch (error) {
      setTelegramLinkError(error instanceof Error ? error.message : t("auth.telegramUnlinkFailed"));
    } finally {
      setIsUnlinkingTelegram(false);
    }
  }

  return (
    <section className="pageStack profilePage">
      <div className="pageHeader profilePageHeader">
        <div className="profilePageTitle">
          <p className="eyebrow">{t("profile.eyebrow")}</p>
          <h2>{t("profile.title")}</h2>
          <p>{t("profile.subtitle")}</p>
        </div>
      </div>

      <section className="profileHeroPanel" aria-label={t("profile.account")}>
        <div className="profileHeroIdentity">
          <div className="profileAvatar" aria-hidden="true">
            {userInitials}
          </div>
          <div className="profileHeroCopy">
            <div className="profileHeroNameRow">
              <h3>{user?.fullName}</h3>
              {user?.role ? (
                <span className={`roleBadge roleBadge--${user.role.toLowerCase()}`}>
                  {getRoleLabel(user.role, language)}
                </span>
              ) : null}
            </div>
            <p>{user?.email}</p>
            {user?.companyName ? <span>{user.companyName}</span> : null}
          </div>
        </div>
        <div className="profileHeroSignal" aria-hidden="true">
          <span>{t("profile.repairWorkspace")}</span>
          <strong>LeadFix</strong>
        </div>
      </section>

      <div className="profileContentGrid">
        <section className="tablePanel profileInfoCard">
          <div className="panelHeaderRow">
            <div>
              <p className="eyebrow">{t("profile.accountInfo")}</p>
              <h3>{t("profile.account")}</h3>
            </div>
          </div>
          <dl className="profileDetailsList">
            <div>
              <dt>{t("profile.name")}</dt>
              <dd>{user?.fullName ?? t("profile.notAvailable")}</dd>
            </div>
            <div>
              <dt>{t("profile.email")}</dt>
              <dd>{user?.email ?? t("profile.notAvailable")}</dd>
            </div>
            <div>
              <dt>{t("profile.role")}</dt>
              <dd>
                {user?.role ? (
                  <span className={`roleBadge roleBadge--${user.role.toLowerCase()}`}>
                    {getRoleLabel(user.role, language)}
                  </span>
                ) : (
                  t("profile.notAvailable")
                )}
              </dd>
            </div>
            {user?.companyName ? (
              <div>
                <dt>{t("profile.company")}</dt>
                <dd>{user.companyName}</dd>
              </div>
            ) : null}
            <div>
              <dt>{t("profile.created")}</dt>
              <dd>{createdAt}</dd>
            </div>
          </dl>
        </section>

        <section className="tablePanel profileSettingsCard">
          <div className="panelHeaderRow">
            <div>
              <p className="eyebrow">{t("profile.settingsEyebrow")}</p>
              <h3>{t("profile.settings")}</h3>
              <p>{t("profile.settingsDescription")}</p>
            </div>
          </div>
          <div className="profilePreferenceList">
            <div className="profilePreferenceRow">
              <div>
                <strong>{t("profile.theme")}</strong>
                <p>{t("profile.themeDescription")}</p>
              </div>
              <ThemeToggle />
            </div>
            <div className="profilePreferenceRow">
              <div>
                <strong>{t("profile.language")}</strong>
                <p>{t("profile.languageDescription")}</p>
              </div>
              <LanguageToggle />
            </div>
          </div>
        </section>
      </div>

      <div className="profileTelegramStack">
        {showTelegramInviteCard ? (
          <section className="telegramAccountCard profileTelegramCard" aria-label={t("auth.telegramInviteAccount")}>
            <div className="telegramAccountBody">
              <div className="telegramAccountTitleRow">
                <p className="eyebrow">{t("auth.telegramInviteAccount")}</p>
              </div>
              <strong>{t("auth.telegramInviteTitle", { name: user?.fullName ?? "" })}</strong>
              <p>{t("auth.telegramInviteDescription")}</p>
              {telegramInviteError ? <p className="telegramAccountError">{telegramInviteError}</p> : null}
            </div>
            <div className="telegramAccountActions telegramAccountActions--stacked">
              <button className="secondaryButton" type="button" onClick={handleTelegramInviteLink} disabled={isLinkingTelegramInvite}>
                {isLinkingTelegramInvite ? t("auth.linkingTelegram") : t("auth.telegramInviteConfirm")}
              </button>
            </div>
          </section>
        ) : null}

        <section className="telegramAccountCard profileTelegramCard" aria-label={t("auth.telegramAccount")}>
          <div className="telegramAccountBody">
            <div className="telegramAccountTitleRow">
              <p className="eyebrow">{t("auth.telegramAccount")}</p>
              {user?.telegramLinked ? (
                <span className="statusBadge statusBadge--completed">{t("auth.telegramLinkedBadge")}</span>
              ) : (
                <span className="statusBadge statusBadge--neutral">{t("profile.telegramNotLinkedBadge")}</span>
              )}
            </div>
            <strong>{user?.telegramLinked ? t("auth.telegramLinkedTitle") : t("auth.telegramNotLinkedTitle")}</strong>
            <p>
              {user?.telegramLinked
                ? t("profile.telegramLinkedHelper")
                : canLinkTelegram
                  ? t("auth.telegramLinkDescription")
                  : telegramMiniAppUrl
                    ? t("profile.telegramOpenBotDescription")
                    : t("profile.telegramLinkUnavailable")}
            </p>
            {user?.telegramLinked && telegramIdentity ? (
              <p className="telegramAccountMeta">
                {t("auth.telegramLinkedAs", { name: telegramIdentity })}
              </p>
            ) : null}
            {telegramLinkedAt ? (
              <p className="telegramAccountMeta profileTelegramLinkedAt">
                {t("profile.telegramLinkedAt", { date: telegramLinkedAt })}
              </p>
            ) : null}
            {telegramLinkNotice ? <p className="telegramAccountSuccess">{telegramLinkNotice}</p> : null}
            {telegramLinkError ? <p className="telegramAccountError">{telegramLinkError}</p> : null}
          </div>
          <div className="telegramAccountActions telegramAccountActions--stacked">
            {telegramMiniAppUrl ? (
              <a className="secondaryButton" href={telegramMiniAppUrl} target="_blank" rel="noreferrer">
                {t("profile.openTelegramBot")}
              </a>
            ) : null}
            {canLinkTelegram ? (
              <button className="secondaryButton" type="button" onClick={handleTelegramLink} disabled={isLinkingTelegram}>
                {isLinkingTelegram ? t("auth.linkingTelegram") : t("auth.linkTelegram")}
              </button>
            ) : null}
            {user?.telegramLinked ? (
              <button className="dangerButton" type="button" onClick={() => setShowUnlinkConfirm(true)} disabled={isUnlinkingTelegram}>
                {isUnlinkingTelegram ? t("auth.unlinkingTelegram") : t("auth.telegramUnlink")}
              </button>
            ) : null}
          </div>
        </section>
      </div>

      {showUnlinkConfirm ? (
        <div className="modalBackdrop" role="presentation" onMouseDown={() => !isUnlinkingTelegram && setShowUnlinkConfirm(false)}>
          <section
            className="modalPanel"
            role="dialog"
            aria-modal="true"
            aria-labelledby="telegram-unlink-title"
            onMouseDown={(event) => event.stopPropagation()}
          >
            <div className="modalHeader">
              <div>
                <h3 id="telegram-unlink-title">{t("auth.telegramUnlinkConfirmTitle")}</h3>
                <p>{t("auth.telegramUnlinkConfirmDescription")}</p>
              </div>
            </div>
            <div className="modalActions">
              <button className="secondaryButton" type="button" onClick={() => setShowUnlinkConfirm(false)} disabled={isUnlinkingTelegram}>
                {t("common.cancel")}
              </button>
              <button className="dangerButton" type="button" onClick={handleTelegramUnlink} disabled={isUnlinkingTelegram}>
                {isUnlinkingTelegram ? t("auth.unlinkingTelegram") : t("auth.telegramUnlink")}
              </button>
            </div>
          </section>
        </div>
      ) : null}
    </section>
  );
}

function getInitials(value: string) {
  const parts = value.trim().split(/\s+/).filter(Boolean);
  const initials = parts.slice(0, 2).map((part) => part[0]?.toUpperCase()).join("");
  return initials || "LF";
}

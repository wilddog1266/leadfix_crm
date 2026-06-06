import { FormEvent, useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { ApiError } from "../../shared/api/client";
import { FormError } from "../../shared/components/FormError";
import { Spinner } from "../../shared/components/Spinner";
import { useAuth } from "../../shared/hooks/useAuth";
import { useLanguage } from "../../shared/i18n/LanguageContext";
import { useTelegram } from "../../shared/telegram/TelegramContext";
import { isTechnicianForbiddenRoute, resolveTelegramDeepLinkRoute, type TelegramStartParam } from "../../shared/telegram/deepLinks";
import type { CurrentUser } from "../../shared/types/auth";

type LocationState = {
  from?: {
    pathname?: string;
  };
};

export function LoginPage() {
  const { login, loginWithTelegram, authError, clearAuthError } = useAuth();
  const { t } = useLanguage();
  const { initData, startParam } = useTelegram();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isTelegramSubmitting, setIsTelegramSubmitting] = useState(false);
  const [telegramError, setTelegramError] = useState<string | null>(null);
  const navigate = useNavigate();
  const location = useLocation();
  const from = (location.state as LocationState | null)?.from?.pathname ?? "/dashboard";

  const hasRealInitData = Boolean(initData);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setIsSubmitting(true);
    setTelegramError(null);
    clearAuthError();

    try {
      const loggedInUser = await login({ email, password });
      navigate(resolvePostLoginPath(loggedInUser, from, hasRealInitData ? startParam : null), { replace: true });
    } catch {
      setIsSubmitting(false);
    }
  }

  async function handleTelegramLogin() {
    if (!initData) {
      return;
    }

    setIsTelegramSubmitting(true);
    setTelegramError(null);
    clearAuthError();

    try {
      const loggedInUser = await loginWithTelegram(initData);
      navigate(resolvePostLoginPath(loggedInUser, from, hasRealInitData ? startParam : null), { replace: true });
    } catch (error) {
      if (error instanceof ApiError && error.code === "TELEGRAM_ACCOUNT_NOT_LINKED") {
        clearAuthError();
        setTelegramError(t("auth.telegramNotLinked"));
      }
      setIsTelegramSubmitting(false);
    }
  }

  return (
    <form className="authForm authFormCard" onSubmit={handleSubmit}>
      <div>
        <p className="eyebrow">{t("auth.welcomeBack")}</p>
        <h2>{t("auth.loginTitle")}</h2>
        <p className="authFormSubtitle">{t("auth.loginSubtitle")}</p>
      </div>

      <FormError message={telegramError ?? authError} />

      {hasRealInitData && initData ? (
        <button className="secondaryButton telegramAuthButton" type="button" onClick={handleTelegramLogin} disabled={isTelegramSubmitting}>
          {isTelegramSubmitting ? <Spinner label={t("auth.continuingWithTelegram")} /> : t("auth.continueWithTelegram")}
        </button>
      ) : null}

      <label>
        <span>{t("auth.email")} <span className="requiredMark">*</span></span>
        <input
          autoComplete="email"
          name="email"
          type="email"
          value={email}
          onChange={(event) => setEmail(event.target.value)}
          placeholder={t("auth.emailPlaceholder")}
          required
        />
      </label>

      <label>
        <span>{t("auth.password")} <span className="requiredMark">*</span></span>
        <input
          autoComplete="current-password"
          name="password"
          type="password"
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          placeholder={t("auth.passwordPlaceholder")}
          required
        />
      </label>

      <button className="primaryButton" type="submit" disabled={isSubmitting}>
        {isSubmitting ? <Spinner label={t("auth.loggingIn")} /> : t("auth.loginButton")}
      </button>

      <p className="authSwitch">
        {t("auth.newToLeadFix")} <Link to="/register">{t("auth.createAccountCta")}</Link>
      </p>
    </form>
  );
}

function resolvePostLoginPath(user: CurrentUser, from: string, startParam: TelegramStartParam | null) {
  const telegramTarget = startParam ? resolveTelegramDeepLinkRoute(startParam, user.role) : null;
  if (telegramTarget) {
    return user.role === "TECHNICIAN" && isTechnicianForbiddenRoute(telegramTarget) ? "/leads" : telegramTarget;
  }

  if (user.role === "TECHNICIAN") {
    return isTechnicianForbiddenPath(from) ? "/leads" : from;
  }

  return from;
}

function isTechnicianForbiddenPath(path: string) {
  return path === "/dashboard" || path.startsWith("/clients") || path.startsWith("/activities") || path.startsWith("/team");
}

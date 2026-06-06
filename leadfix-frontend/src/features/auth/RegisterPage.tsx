import { FormEvent, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { FormError } from "../../shared/components/FormError";
import { Spinner } from "../../shared/components/Spinner";
import { useAuth } from "../../shared/hooks/useAuth";
import { useLanguage } from "../../shared/i18n/LanguageContext";

export function RegisterPage() {
  const { register, authError, clearAuthError } = useAuth();
  const { t } = useLanguage();
  const [companyName, setCompanyName] = useState("");
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);
  const navigate = useNavigate();

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setIsSubmitting(true);
    clearAuthError();

    try {
      await register({ companyName, fullName, email, password });
      navigate("/dashboard", { replace: true });
    } catch {
      setIsSubmitting(false);
    }
  }

  return (
    <form className="authForm authFormCard" onSubmit={handleSubmit}>
      <div>
        <p className="eyebrow">{t("auth.startClean")}</p>
        <h2>{t("auth.registerTitle")}</h2>
        <p className="authFormSubtitle">{t("auth.registerSubtitle")}</p>
      </div>

      <FormError message={authError} />

      <label>
        <span>{t("auth.companyName")} <span className="requiredMark">*</span></span>
        <input
          autoComplete="organization"
          name="companyName"
          value={companyName}
          onChange={(event) => setCompanyName(event.target.value)}
          placeholder={t("auth.companyNamePlaceholder")}
          required
          minLength={2}
          maxLength={120}
        />
      </label>

      <label>
        <span>{t("auth.fullName")} <span className="requiredMark">*</span></span>
        <input
          autoComplete="name"
          name="fullName"
          value={fullName}
          onChange={(event) => setFullName(event.target.value)}
          placeholder={t("auth.fullNamePlaceholder")}
          required
          minLength={2}
          maxLength={120}
        />
      </label>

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
          autoComplete="new-password"
          name="password"
          type="password"
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          placeholder={t("auth.passwordPlaceholder")}
          required
          minLength={8}
        />
        <span className="helperText">{t("auth.useAtLeast8")}</span>
      </label>

      <button className="primaryButton" type="submit" disabled={isSubmitting}>
        {isSubmitting ? <Spinner label={t("auth.creatingAccount")} /> : t("auth.createAccount")}
      </button>

      <p className="authSwitch">
        {t("auth.alreadyHaveAccount")} <Link to="/login">{t("auth.loginButton")}</Link>
      </p>
    </form>
  );
}

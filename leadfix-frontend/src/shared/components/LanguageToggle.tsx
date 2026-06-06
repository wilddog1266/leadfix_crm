import { useLanguage } from "../i18n/LanguageContext";

export function LanguageToggle() {
  const { language, setLanguage } = useLanguage();

  return (
    <div className="languageToggle" role="group" aria-label="Language">
      <button
        type="button"
        className={language === "en" ? "active" : ""}
        onClick={() => setLanguage("en")}
        aria-pressed={language === "en"}
      >
        EN
      </button>
      <button
        type="button"
        className={language === "ru" ? "active" : ""}
        onClick={() => setLanguage("ru")}
        aria-pressed={language === "ru"}
      >
        RU
      </button>
    </div>
  );
}

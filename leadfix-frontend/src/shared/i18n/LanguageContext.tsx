import { createContext, ReactNode, useContext, useMemo, useState } from "react";
import { translations } from "./translations";

export type AppLanguage = "en" | "ru";

type LanguageContextValue = {
  language: AppLanguage;
  locale: string;
  setLanguage: (language: AppLanguage) => void;
  t: (key: string, values?: Record<string, string | number>) => string;
};

const LANGUAGE_STORAGE_KEY = "leadfix.language";

const LanguageContext = createContext<LanguageContextValue | null>(null);

export function LanguageProvider({ children }: { children: ReactNode }) {
  const [language, setLanguageState] = useState<AppLanguage>(() => {
    if (typeof window === "undefined") {
      return "en";
    }

    const stored = window.localStorage.getItem(LANGUAGE_STORAGE_KEY);
    return stored === "ru" ? "ru" : "en";
  });

  function setLanguage(nextLanguage: AppLanguage) {
    setLanguageState(nextLanguage);
    if (typeof window !== "undefined") {
      window.localStorage.setItem(LANGUAGE_STORAGE_KEY, nextLanguage);
    }
  }

  const value = useMemo<LanguageContextValue>(() => {
    const locale = language === "ru" ? "ru-RU" : "en-US";

    function t(key: string, values?: Record<string, string | number>) {
      const template = resolveTranslation(language, key) ?? resolveTranslation("en", key) ?? key;

      if (!values) {
        return template;
      }

      return Object.entries(values).reduce(
        (result, [placeholder, value]) => result.split(`{${placeholder}}`).join(String(value)),
        template
      );
    }

    return {
      language,
      locale,
      setLanguage,
      t
    };
  }, [language]);

  return <LanguageContext.Provider value={value}>{children}</LanguageContext.Provider>;
}

export function useLanguage() {
  const context = useContext(LanguageContext);

  if (!context) {
    throw new Error("useLanguage must be used within LanguageProvider");
  }

  return context;
}

function resolveTranslation(language: AppLanguage, key: string) {
  const parts = key.split(".");
  let current: unknown = translations[language];

  for (const part of parts) {
    if (!current || typeof current !== "object" || !(part in current)) {
      return null;
    }
    current = (current as Record<string, unknown>)[part];
  }

  return typeof current === "string" ? current : null;
}

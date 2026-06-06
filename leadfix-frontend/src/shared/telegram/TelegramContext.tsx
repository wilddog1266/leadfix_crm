import { createContext, ReactNode, useContext, useEffect, useMemo, useRef, useState } from "react";
import { useTheme } from "../theme/ThemeContext";
import { extractTelegramStartParam, parseTelegramStartParam, type TelegramStartParam } from "./deepLinks";

type TelegramColorScheme = "light" | "dark";

type TelegramHapticFeedback = {
  impactOccurred?: (style: "light" | "medium" | "heavy" | "rigid" | "soft") => void;
  notificationOccurred?: (type: "error" | "success" | "warning") => void;
  selectionChanged?: () => void;
};

type TelegramBackButton = {
  show: () => void;
  hide: () => void;
  onClick: (callback: () => void) => void;
  offClick: (callback: () => void) => void;
};

type TelegramMainButton = {
  show: () => void;
  hide: () => void;
  enable: () => void;
  disable: () => void;
  showProgress: (leaveActive?: boolean) => void;
  hideProgress: () => void;
  setText: (text: string) => void;
  onClick: (callback: () => void) => void;
  offClick: (callback: () => void) => void;
  text?: string;
  color?: string;
  textColor?: string;
  isVisible?: boolean;
  isActive?: boolean;
};

export type TelegramWebApp = {
  initData?: string;
  initDataUnsafe?: {
    start_param?: string;
  };
  colorScheme?: TelegramColorScheme;
  platform?: string;
  viewportStableHeight?: number;
  ready?: () => void;
  expand?: () => void;
  onEvent?: (eventType: string, callback: () => void) => void;
  offEvent?: (eventType: string, callback: () => void) => void;
  BackButton?: TelegramBackButton;
  MainButton?: TelegramMainButton;
  HapticFeedback?: TelegramHapticFeedback;
};

type TelegramWindow = Window & {
  Telegram?: {
    WebApp?: TelegramWebApp;
  };
};

type TelegramContextValue = {
  isTelegramWebApp: boolean;
  webApp: TelegramWebApp | null;
  initData: string | null;
  startParam: TelegramStartParam | null;
  sdkLoaded: boolean;
  telegramNamespaceExists: boolean;
  triggerImpact: (style?: "light" | "medium" | "heavy" | "rigid" | "soft") => void;
  triggerSuccess: () => void;
  triggerSelection: () => void;
  configureMainButton: (options: TelegramMainButtonOptions) => void;
  resetMainButton: () => void;
};

type TelegramMainButtonOptions = {
  text: string;
  isVisible?: boolean;
  isEnabled?: boolean;
  isLoading?: boolean;
  color?: string;
  textColor?: string;
  onClick?: () => void;
};

const TelegramContext = createContext<TelegramContextValue | null>(null);
const THEME_STORAGE_KEY = "leadfix.theme";
const TELEGRAM_SDK_SRC = "https://telegram.org/js/telegram-web-app.js";
const TELEGRAM_SDK_SELECTOR = 'script[data-telegram-web-app-sdk]';

export function TelegramProvider({ children }: { children: ReactNode }) {
  const { setTheme } = useTheme();
  const mainButtonHandlerRef = useRef<(() => void) | null>(null);
  const [webApp, setWebApp] = useState<TelegramWebApp | null>(() => getTelegramWebApp());
  const [sdkLoaded, setSdkLoaded] = useState(() => hasTelegramNamespace());
  const telegramNamespaceExists = hasTelegramNamespace();
  const isTelegramWebApp = isTelegramRuntime(webApp);
  const initData = webApp?.initData ?? null;
  const rawStartParam = extractTelegramStartParam(initData, webApp?.initDataUnsafe?.start_param);
  const startParam = parseTelegramStartParam(rawStartParam);

  useEffect(() => {
    const script = ensureTelegramSdkScript();
    let animationFrameId = 0;
    let intervalId = 0;
    let attempts = 0;

    function syncTelegramWebApp() {
      const nextWebApp = getTelegramWebApp();
      setSdkLoaded(hasTelegramNamespace());
      setWebApp((currentWebApp) => {
        if (currentWebApp === nextWebApp) {
          return currentWebApp;
        }
        return nextWebApp;
      });

      const hasReadyTelegramContext = Boolean(nextWebApp?.initData);
      attempts += 1;

      if ((hasReadyTelegramContext && hasTelegramNamespace()) || attempts >= 40) {
        window.clearInterval(intervalId);
        if (animationFrameId) {
          window.cancelAnimationFrame(animationFrameId);
        }
      }
    }

    function handleScriptLoad() {
      setSdkLoaded(hasTelegramNamespace());
      syncTelegramWebApp();
    }

    syncTelegramWebApp();
    animationFrameId = window.requestAnimationFrame(syncTelegramWebApp);
    intervalId = window.setInterval(syncTelegramWebApp, 250);
    script.addEventListener("load", handleScriptLoad);
    window.addEventListener("focus", syncTelegramWebApp);
    document.addEventListener("visibilitychange", syncTelegramWebApp);

    return () => {
      if (animationFrameId) {
        window.cancelAnimationFrame(animationFrameId);
      }
      window.clearInterval(intervalId);
      script.removeEventListener("load", handleScriptLoad);
      window.removeEventListener("focus", syncTelegramWebApp);
      document.removeEventListener("visibilitychange", syncTelegramWebApp);
    };
  }, []);

  useEffect(() => {
    if (!webApp) {
      return;
    }

    webApp.ready?.();
    webApp.expand?.();

    const storedTheme = window.localStorage.getItem(THEME_STORAGE_KEY);
    if (!storedTheme && webApp.colorScheme) {
      setTheme(webApp.colorScheme === "dark" ? "dark" : "light");
    }

    syncTelegramViewport(webApp);

    const handleViewportChange = () => syncTelegramViewport(webApp);
    webApp.onEvent?.("viewportChanged", handleViewportChange);

    return () => {
      webApp.offEvent?.("viewportChanged", handleViewportChange);
      clearTelegramViewport();
    };
  }, [setTheme, webApp]);

  const value = useMemo<TelegramContextValue>(
    () => ({
      isTelegramWebApp,
      webApp: webApp ?? null,
      initData,
      startParam,
      sdkLoaded,
      telegramNamespaceExists,
      triggerImpact: (style = "light") => {
        webApp?.HapticFeedback?.impactOccurred?.(style);
      },
      triggerSuccess: () => {
        webApp?.HapticFeedback?.notificationOccurred?.("success");
      },
      triggerSelection: () => {
        webApp?.HapticFeedback?.selectionChanged?.();
      },
      configureMainButton: (options) => {
        if (!webApp?.MainButton) {
          return;
        }

        const button = webApp.MainButton;

        if (mainButtonHandlerRef.current) {
          button.offClick(mainButtonHandlerRef.current);
          mainButtonHandlerRef.current = null;
        }

        button.setText(options.text);

        if (options.color) {
          button.color = options.color;
        }
        if (options.textColor) {
          button.textColor = options.textColor;
        }

        if (options.isEnabled === false) {
          button.disable();
        } else {
          button.enable();
        }

        if (options.isLoading) {
          button.showProgress();
        } else {
          button.hideProgress();
        }

        if (options.onClick) {
          mainButtonHandlerRef.current = options.onClick;
          button.onClick(options.onClick);
        }

        if (options.isVisible === false) {
          button.hide();
        } else {
          button.show();
        }
      },
      resetMainButton: () => {
        if (!webApp?.MainButton) {
          return;
        }

        const button = webApp.MainButton;
        if (mainButtonHandlerRef.current) {
          button.offClick(mainButtonHandlerRef.current);
          mainButtonHandlerRef.current = null;
        }
        button.hideProgress();
        button.hide();
      }
    }),
    [initData, isTelegramWebApp, sdkLoaded, startParam, telegramNamespaceExists, webApp]
  );

  return <TelegramContext.Provider value={value}>{children}</TelegramContext.Provider>;
}

export function useTelegram() {
  const context = useContext(TelegramContext);
  if (!context) {
    throw new Error("useTelegram must be used within TelegramProvider");
  }
  return context;
}

function getTelegramWebApp() {
  if (typeof window === "undefined") {
    return null;
  }

  return (window as TelegramWindow).Telegram?.WebApp ?? null;
}

function hasTelegramNamespace() {
  if (typeof window === "undefined") {
    return false;
  }

  return Boolean((window as TelegramWindow).Telegram);
}

function ensureTelegramSdkScript() {
  const existingScript = document.querySelector<HTMLScriptElement>(TELEGRAM_SDK_SELECTOR)
    ?? document.querySelector<HTMLScriptElement>(`script[src="${TELEGRAM_SDK_SRC}"]`);
  if (existingScript) {
    return existingScript;
  }

  const script = document.createElement("script");
  script.src = TELEGRAM_SDK_SRC;
  script.async = true;
  script.setAttribute("data-telegram-web-app-sdk", "");
  document.head.appendChild(script);
  return script;
}

function isTelegramRuntime(webApp: TelegramWebApp | null) {
  return Boolean(webApp?.initData);
}

function syncTelegramViewport(webApp: TelegramWebApp) {
  const root = document.documentElement;
  const stableHeight = webApp.viewportStableHeight;

  if (stableHeight) {
    root.style.setProperty("--tg-viewport-height", `${stableHeight}px`);
  }

  root.classList.add("telegram-web-app");
}

function clearTelegramViewport() {
  const root = document.documentElement;
  root.style.removeProperty("--tg-viewport-height");
  root.classList.remove("telegram-web-app");
}

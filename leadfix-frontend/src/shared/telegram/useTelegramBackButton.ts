import { useEffect } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../hooks/useAuth";
import { useTelegram } from "./TelegramContext";

const rootPaths = new Set(["/", "/login", "/register", "/dashboard", "/clients", "/leads", "/reminders", "/activities", "/team"]);

export function useTelegramBackButton() {
  const { user } = useAuth();
  const { isTelegramWebApp, webApp } = useTelegram();
  const location = useLocation();
  const navigate = useNavigate();

  useEffect(() => {
    const backButton = webApp?.BackButton;
    if (!isTelegramWebApp || !backButton) {
      return;
    }

    const shouldShow = !rootPaths.has(location.pathname);
    if (!shouldShow) {
      backButton.hide();
      return;
    }

    const handleBack = () => {
      const historyIndex = typeof window.history.state?.idx === "number" ? window.history.state.idx : 0;
      if (historyIndex > 0) {
        navigate(-1);
        return;
      }

      if (!user) {
        navigate("/login");
        return;
      }

      navigate(user.role === "TECHNICIAN" ? "/leads" : "/dashboard");
    };

    backButton.show();
    backButton.onClick(handleBack);

    return () => {
      backButton.offClick(handleBack);
      backButton.hide();
    };
  }, [isTelegramWebApp, location.pathname, navigate, user?.role, webApp]);
}

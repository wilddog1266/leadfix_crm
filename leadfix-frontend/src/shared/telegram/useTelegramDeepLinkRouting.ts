import { useEffect, useRef } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../hooks/useAuth";
import { isTechnicianForbiddenRoute, resolveTelegramDeepLinkRoute } from "./deepLinks";
import { useTelegram } from "./TelegramContext";

export function useTelegramDeepLinkRouting() {
  const { user } = useAuth();
  const { isTelegramWebApp, startParam } = useTelegram();
  const location = useLocation();
  const navigate = useNavigate();
  const handledStartParamsRef = useRef<Set<string>>(new Set());

  useEffect(() => {
    if (!isTelegramWebApp || !user || !startParam) {
      return;
    }

    const targetRoute = resolveTelegramDeepLinkRoute(startParam, user.role);
    const safeTargetRoute = user.role === "TECHNICIAN" && isTechnicianForbiddenRoute(targetRoute)
      ? "/leads"
      : targetRoute;
    const currentRoute = `${location.pathname}${location.search}`;

    if (currentRoute === safeTargetRoute) {
      handledStartParamsRef.current.add(startParam.raw);
      return;
    }

    if (handledStartParamsRef.current.has(startParam.raw)) {
      return;
    }

    handledStartParamsRef.current.add(startParam.raw);
    navigate(safeTargetRoute, { replace: true });
  }, [isTelegramWebApp, location.pathname, location.search, navigate, startParam, user]);
}

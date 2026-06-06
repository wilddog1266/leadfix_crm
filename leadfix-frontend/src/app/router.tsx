import { createBrowserRouter, Navigate, Outlet, useLocation } from "react-router-dom";
import { ActivitiesPage } from "../features/activities/ActivitiesPage";
import { LoginPage } from "../features/auth/LoginPage";
import { RegisterPage } from "../features/auth/RegisterPage";
import { ClientDetailsPage } from "../features/clients/ClientDetailsPage";
import { ClientsPage } from "../features/clients/ClientsPage";
import { DashboardPage } from "../features/dashboard/DashboardPage";
import { LandingPage } from "../features/landing/LandingPage";
import { LeadDetailsPage } from "../features/leads/LeadDetailsPage";
import { LeadsPage } from "../features/leads/LeadsPage";
import { PublicRepairStatusPage } from "../features/leads/PublicRepairStatusPage";
import { ProfilePage } from "../features/profile/ProfilePage";
import { RemindersPage } from "../features/reminders/RemindersPage";
import { UsersPage } from "../features/users/UsersPage";
import { AppLayout } from "../layouts/AppLayout";
import { AuthLayout } from "../layouts/AuthLayout";
import { Spinner } from "../shared/components/Spinner";
import { useAuth } from "../shared/hooks/useAuth";
import { useLanguage } from "../shared/i18n/LanguageContext";
import { isTechnicianForbiddenRoute, resolveTelegramDeepLinkRoute, type TelegramStartParam } from "../shared/telegram/deepLinks";
import { useTelegram } from "../shared/telegram/TelegramContext";

export const router = createBrowserRouter([
  { path: "/", element: <LandingPage /> },
  { path: "/repair-status/:token", element: <PublicRepairStatusPage /> },
  {
    element: <AuthOnlyRoute />,
    children: [
      {
        element: <AuthLayout />,
        children: [
          { path: "/login", element: <LoginPage /> },
          { path: "/register", element: <RegisterPage /> }
        ]
      }
    ]
  },
  {
    element: <ProtectedRoute />,
    children: [
      {
        element: <AppLayout />,
        children: [
          { path: "/dashboard", element: <DashboardPage /> },
          { path: "/clients", element: <ClientsPage /> },
          { path: "/clients/:id", element: <ClientDetailsPage /> },
          { path: "/leads", element: <LeadsPage /> },
          { path: "/leads/:id", element: <LeadDetailsPage /> },
          { path: "/reminders", element: <RemindersPage /> },
          { path: "/activities", element: <ActivitiesPage /> },
          { path: "/team", element: <UsersPage /> },
          { path: "/profile", element: <ProfilePage /> }
        ]
      }
    ]
  },
  { path: "*", element: <Navigate to="/dashboard" replace /> }
]);

function ProtectedRoute() {
  const { isAuthenticated, isLoading, user } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return <FullPageLoading />;
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: location }} />;
  }

  if (user?.role === "TECHNICIAN" && isTechnicianForbiddenPath(location.pathname)) {
    return <Navigate to="/leads" replace />;
  }

  return <Outlet />;
}

function AuthOnlyRoute() {
  const { isAuthenticated, isLoading, user } = useAuth();
  const { isTelegramWebApp, startParam } = useTelegram();

  if (isLoading) {
    return <FullPageLoading />;
  }

  if (isAuthenticated) {
    return <Navigate to={resolvePostAuthPath(user?.role, isTelegramWebApp ? startParam : null)} replace />;
  }

  return <Outlet />;
}

function FullPageLoading() {
  const { t } = useLanguage();

  return (
    <main className="fullPageCenter">
      <Spinner label={t("common.checkingSession")} />
    </main>
  );
}

function isTechnicianForbiddenPath(path: string) {
  return path === "/dashboard" || path.startsWith("/clients") || path.startsWith("/activities") || path.startsWith("/team");
}

function resolvePostAuthPath(role: "OWNER" | "MANAGER" | "TECHNICIAN" | undefined, startParam: TelegramStartParam | null) {
  const targetRoute = resolveTelegramDeepLinkRoute(startParam, role);
  if (role === "TECHNICIAN" && isTechnicianForbiddenRoute(targetRoute)) {
    return "/leads";
  }
  return targetRoute;
}

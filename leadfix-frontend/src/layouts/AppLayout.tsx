import { Link, NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { useEffect, useRef, useState } from "react";
import { LanguageToggle } from "../shared/components/LanguageToggle";
import { ThemeToggle } from "../shared/components/ThemeToggle";
import { useAuth } from "../shared/hooks/useAuth";
import { useHorizontalWheelScroll } from "../shared/hooks/useHorizontalWheelScroll";
import { useLanguage } from "../shared/i18n/LanguageContext";
import { useTelegramBackButton } from "../shared/telegram/useTelegramBackButton";
import { useTelegramDeepLinkRouting } from "../shared/telegram/useTelegramDeepLinkRouting";

const navItems = [
  { to: "/dashboard", key: "nav.dashboard", managerOnly: true },
  { to: "/clients", key: "nav.clients", managerOnly: true },
  { to: "/leads", key: "nav.leads" },
  { to: "/reminders", key: "nav.reminders" },
  { to: "/activities", key: "nav.activities", managerOnly: true },
  { to: "/team", key: "nav.team", ownerOnly: true },
  { to: "/profile", key: "nav.profile" }
];

export function AppLayout() {
  const { user, logout } = useAuth();
  const { t } = useLanguage();
  const location = useLocation();
  const navigate = useNavigate();
  const navRef = useRef<HTMLElement | null>(null);
  const navTapRef = useRef<{ x: number; y: number; to: string } | null>(null);
  const [showNavStartFade, setShowNavStartFade] = useState(false);
  const [showNavEndFade, setShowNavEndFade] = useState(false);
  const canManageCompany = user?.role === "OWNER" || user?.role === "MANAGER";
  const isOwner = user?.role === "OWNER";
  const visibleNavItems = navItems.filter((item) => {
    if (item.ownerOnly) {
      return isOwner;
    }
    return !item.managerOnly || canManageCompany;
  });
  useTelegramBackButton();
  useTelegramDeepLinkRouting();
  useHorizontalWheelScroll(navRef);

  useEffect(() => {
    if (!navRef.current) {
      return;
    }

    function syncNavOverflowState() {
      const currentNav = navRef.current;
      if (!currentNav) {
        return;
      }

      const maxScrollLeft = currentNav.scrollWidth - currentNav.clientWidth;
      setShowNavStartFade(currentNav.scrollLeft > 4);
      setShowNavEndFade(maxScrollLeft - currentNav.scrollLeft > 4);
    }

    const nav = navRef.current;
    syncNavOverflowState();
    nav.addEventListener("scroll", syncNavOverflowState, { passive: true });
    window.addEventListener("resize", syncNavOverflowState);

    return () => {
      nav.removeEventListener("scroll", syncNavOverflowState);
      window.removeEventListener("resize", syncNavOverflowState);
    };
  }, [visibleNavItems.length]);

  useEffect(() => {
    const nav = navRef.current;
    if (!nav) {
      return;
    }

    const activeLink = nav.querySelector(".active");
    if (!(activeLink instanceof HTMLElement)) {
      return;
    }

    activeLink.scrollIntoView({
      behavior: window.matchMedia("(max-width: 860px)").matches ? "auto" : "smooth",
      inline: "nearest",
      block: "nearest"
    });
  }, [location.pathname]);

  function handleNavPointerDown(event: React.PointerEvent<HTMLAnchorElement>, to: string) {
    if (event.pointerType === "mouse" || !window.matchMedia("(max-width: 860px)").matches) {
      navTapRef.current = null;
      return;
    }

    navTapRef.current = {
      x: event.clientX,
      y: event.clientY,
      to
    };
  }

  function handleNavPointerUp(event: React.PointerEvent<HTMLAnchorElement>, to: string) {
    const start = navTapRef.current;
    navTapRef.current = null;

    if (!start || start.to !== to || event.pointerType === "mouse") {
      return;
    }

    const movedX = Math.abs(event.clientX - start.x);
    const movedY = Math.abs(event.clientY - start.y);
    const wasTap = movedX < 8 && movedY < 8;

    if (wasTap && location.pathname !== to) {
      navigate(to);
    }
  }

  return (
    <div className="appShell">
      <aside className="sidebar">
        <Link className="sidebarBrand" to="/">
          <span className="brandMark small">LF</span>
          <span>LeadFix</span>
        </Link>
        <div
          className={`sidebarNavWrap ${showNavStartFade ? "sidebarNavWrap--showStart" : ""} ${showNavEndFade ? "sidebarNavWrap--showEnd" : ""}`}
        >
          <nav className="sidebarNav" aria-label="Primary" ref={navRef}>
            {visibleNavItems.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                onPointerDown={(event) => handleNavPointerDown(event, item.to)}
                onPointerUp={(event) => handleNavPointerUp(event, item.to)}
              >
                {t(item.key)}
              </NavLink>
            ))}
          </nav>
        </div>
        <p className="mobileNavHint" aria-hidden="true">
          {t("common.swipeHint")}
        </p>
      </aside>

      <div className="appMain">
        <header className="appHeader">
          <div>
            <p className="eyebrow">{user?.companyName}</p>
            <h1>{user?.fullName}</h1>
          </div>
          <div className="headerUser">
            <div className="preferenceToggles">
              <ThemeToggle />
              <LanguageToggle />
            </div>
            <span>{user?.email}</span>
            <button className="secondaryButton" type="button" onClick={logout}>
              {t("common.logout")}
            </button>
          </div>
        </header>

        <main className="content">
          <Outlet />
        </main>
      </div>
    </div>
  );
}

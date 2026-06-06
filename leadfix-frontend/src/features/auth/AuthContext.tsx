import { createContext, useCallback, useEffect, useMemo, useState } from "react";
import { authApi } from "../../shared/api/auth";
import { ApiError, setUnauthorizedHandler } from "../../shared/api/client";
import {
  clearTokens,
  getTokens,
  setTokens
} from "../../shared/api/tokenStorage";
import type { CurrentUser, LoginRequest, RegisterRequest, TelegramWidgetAuthPayload } from "../../shared/types/auth";

type AuthContextValue = {
  user: CurrentUser | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  authError: string | null;
  login: (request: LoginRequest) => Promise<CurrentUser>;
  loginWithTelegram: (initData: string) => Promise<CurrentUser>;
  loginWithTelegramWidget: (payload: TelegramWidgetAuthPayload) => Promise<CurrentUser>;
  linkTelegram: (initData: string) => Promise<CurrentUser>;
  linkTelegramInvite: (initData: string, inviteToken: string) => Promise<CurrentUser>;
  unlinkTelegram: () => Promise<CurrentUser>;
  register: (request: RegisterRequest) => Promise<CurrentUser>;
  logout: () => Promise<void>;
  clearAuthError: () => void;
};

export const AuthContext = createContext<AuthContextValue | null>(null);

type AuthProviderProps = {
  children: React.ReactNode;
};

export function AuthProvider({ children }: AuthProviderProps) {
  const [user, setUser] = useState<CurrentUser | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [authError, setAuthError] = useState<string | null>(null);

  const clearSession = useCallback(() => {
    clearTokens();
    setUser(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(clearSession);
    return () => setUnauthorizedHandler(null);
  }, [clearSession]);

  useEffect(() => {
    let active = true;

    async function loadUser() {
      const tokens = getTokens();
      if (!tokens) {
        try {
          const refreshed = await authApi.refresh();
          setTokens({ accessToken: refreshed.accessToken });
          const profile = await authApi.me();
          if (active) {
            setUser(profile);
          }
        } catch {
          if (active) {
            clearSession();
          }
        } finally {
          if (active) {
            setIsLoading(false);
          }
        }
        return;
      }

      try {
        const profile = await authApi.me();
        if (active) {
          setUser(profile);
        }
      } catch (error) {
        if (error instanceof ApiError && error.status === 401) {
          try {
            const refreshed = await authApi.refresh();
            setTokens({ accessToken: refreshed.accessToken });
            const profile = await authApi.me();
            if (active) {
              setUser(profile);
              setAuthError(null);
            }
            return;
          } catch {
            // Fall through to the normal session clear path below.
          }
        }

        if (active) {
          clearSession();
          setAuthError(toErrorMessage(error));
        }
      } finally {
        if (active) {
          setIsLoading(false);
        }
      }
    }

    loadUser();
    return () => {
      active = false;
    };
  }, [clearSession]);

  async function login(request: LoginRequest) {
    setAuthError(null);
    try {
      const response = await authApi.login(request);
      setTokens({ accessToken: response.accessToken });
      setUser(response.user);
      return response.user;
    } catch (error) {
      setAuthError(toErrorMessage(error));
      throw error;
    }
  }

  async function loginWithTelegram(initData: string) {
    setAuthError(null);
    try {
      const response = await authApi.loginWithTelegram(initData);
      setTokens({ accessToken: response.accessToken });
      setUser(response.user);
      return response.user;
    } catch (error) {
      setAuthError(toErrorMessage(error));
      throw error;
    }
  }

  async function loginWithTelegramWidget(payload: TelegramWidgetAuthPayload) {
    setAuthError(null);
    try {
      const response = await authApi.loginWithTelegramWidget(payload);
      setTokens({ accessToken: response.accessToken });
      setUser(response.user);
      return response.user;
    } catch (error) {
      setAuthError(toErrorMessage(error));
      throw error;
    }
  }

  async function linkTelegram(initData: string) {
    setAuthError(null);
    try {
      const profile = await authApi.linkTelegram(initData);
      setUser(profile);
      return profile;
    } catch (error) {
      setAuthError(toErrorMessage(error));
      throw error;
    }
  }

  async function linkTelegramInvite(initData: string, inviteToken: string) {
    setAuthError(null);
    try {
      const profile = await authApi.linkTelegramInvite(initData, inviteToken);
      setUser(profile);
      return profile;
    } catch (error) {
      setAuthError(toErrorMessage(error));
      throw error;
    }
  }

  async function unlinkTelegram() {
    setAuthError(null);
    try {
      const profile = await authApi.unlinkTelegram();
      setUser(profile);
      return profile;
    } catch (error) {
      setAuthError(toErrorMessage(error));
      throw error;
    }
  }

  async function register(request: RegisterRequest) {
    setAuthError(null);
    try {
      const response = await authApi.register(request);
      setTokens({ accessToken: response.accessToken });
      setUser(response.user);
      return response.user;
    } catch (error) {
      setAuthError(toErrorMessage(error));
      throw error;
    }
  }

  async function logout() {
    clearSession();

    try {
      await authApi.logout();
    } catch {
      // Local logout should still succeed if the token was already invalid server-side.
    }
  }

  const value = useMemo(
    () => ({
      user,
      isAuthenticated: Boolean(user),
      isLoading,
      authError,
      login,
      loginWithTelegram,
      loginWithTelegramWidget,
      linkTelegram,
      linkTelegramInvite,
      unlinkTelegram,
      register,
      logout,
      clearAuthError: () => setAuthError(null)
    }),
    [authError, isLoading, user]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

function toErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    return error.message;
  }

  if (error instanceof Error) {
    return error.message;
  }

  return "Something went wrong. Please try again.";
}

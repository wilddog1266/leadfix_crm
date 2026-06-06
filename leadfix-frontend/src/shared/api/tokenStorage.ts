const ACCESS_TOKEN_KEY = "leadfix.accessToken";
const LEGACY_REFRESH_KEY = "leadfix.refresh" + "Token";

export type StoredTokens = {
  accessToken: string;
};

export function getTokens(): StoredTokens | null {
  const accessToken = window.localStorage.getItem(ACCESS_TOKEN_KEY);

  if (!accessToken) {
    return null;
  }

  return { accessToken };
}

export function getAccessToken(): string | null {
  return window.localStorage.getItem(ACCESS_TOKEN_KEY);
}

export function setTokens(tokens: StoredTokens): void {
  window.localStorage.setItem(ACCESS_TOKEN_KEY, tokens.accessToken);
  window.localStorage.removeItem(LEGACY_REFRESH_KEY);
}

export function clearTokens(): void {
  window.localStorage.removeItem(ACCESS_TOKEN_KEY);
  window.localStorage.removeItem(LEGACY_REFRESH_KEY);
}

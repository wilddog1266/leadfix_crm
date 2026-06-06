import { RouterProvider } from "react-router-dom";
import { AuthProvider } from "../features/auth/AuthContext";
import { LanguageProvider } from "../shared/i18n/LanguageContext";
import { TelegramProvider } from "../shared/telegram/TelegramContext";
import { ThemeProvider } from "../shared/theme/ThemeContext";
import { router } from "./router";

export function App() {
  return (
    <ThemeProvider>
      <TelegramProvider>
        <LanguageProvider>
          <AuthProvider>
            <RouterProvider router={router} />
          </AuthProvider>
        </LanguageProvider>
      </TelegramProvider>
    </ThemeProvider>
  );
}

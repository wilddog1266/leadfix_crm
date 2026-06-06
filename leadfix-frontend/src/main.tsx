import React from "react";
import ReactDOM from "react-dom/client";
import { App } from "./app/App";
import { getInitialTheme } from "./shared/theme/ThemeContext";
import "./styles.css";

const initialTheme = getInitialTheme();
document.documentElement.dataset.theme = initialTheme;
document.documentElement.style.colorScheme = initialTheme;

ReactDOM.createRoot(document.getElementById("root")!).render(
  <React.StrictMode>
    <App />
  </React.StrictMode>
);

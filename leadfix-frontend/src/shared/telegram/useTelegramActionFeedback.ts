import { useTelegram } from "./TelegramContext";

export function useTelegramActionFeedback() {
  const telegram = useTelegram();

  return {
    impact: telegram.triggerImpact,
    success: telegram.triggerSuccess,
    selection: telegram.triggerSelection
  };
}

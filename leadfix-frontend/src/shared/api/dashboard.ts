import type {
  DashboardSummary,
  LeadStatusDistributionItem,
  RecentActivitiesPage
} from "../types/dashboard";
import { apiRequest } from "./client";

export const dashboardApi = {
  summary() {
    return apiRequest<DashboardSummary>("/dashboard/summary");
  },

  leadStatuses() {
    return apiRequest<LeadStatusDistributionItem[]>("/dashboard/lead-statuses");
  },

  recentActivities(size = 10) {
    return apiRequest<RecentActivitiesPage>(`/dashboard/recent-activities?page=0&size=${size}`);
  }
};

import type { Device, DeviceRepairHistoryItem, DeviceRequest } from "../types/device";
import { apiRequest } from "./client";

export const devicesApi = {
  listForClient(clientId: number) {
    return apiRequest<Device[]>(`/clients/${clientId}/devices`);
  },

  create(clientId: number, request: DeviceRequest) {
    return apiRequest<Device>(`/clients/${clientId}/devices`, {
      method: "POST",
      body: cleanDeviceRequest(request)
    });
  },

  get(deviceId: number) {
    return apiRequest<Device>(`/devices/${deviceId}`);
  },

  update(deviceId: number, request: DeviceRequest) {
    return apiRequest<Device>(`/devices/${deviceId}`, {
      method: "PUT",
      body: cleanDeviceRequest(request)
    });
  },

  delete(deviceId: number) {
    return apiRequest<void>(`/devices/${deviceId}`, { method: "DELETE" });
  },

  repairHistory(deviceId: number) {
    return apiRequest<DeviceRepairHistoryItem[]>(`/devices/${deviceId}/repair-history`);
  }
};

function cleanDeviceRequest(request: DeviceRequest): DeviceRequest {
  return {
    category: optionalTrim(request.category),
    brand: optionalTrim(request.brand),
    model: optionalTrim(request.model),
    serialNumber: optionalTrim(request.serialNumber),
    imei: optionalTrim(request.imei),
    color: optionalTrim(request.color),
    notes: optionalTrim(request.notes)
  };
}

function optionalTrim(value?: string) {
  const trimmed = value?.trim();
  return trimmed || undefined;
}

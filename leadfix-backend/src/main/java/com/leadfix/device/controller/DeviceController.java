package com.leadfix.device.controller;

import com.leadfix.common.response.ApiResponse;
import com.leadfix.common.security.CurrentUser;
import com.leadfix.common.security.SecurityUtils;
import com.leadfix.device.dto.DeviceRepairHistoryItem;
import com.leadfix.device.dto.DeviceRequest;
import com.leadfix.device.dto.DeviceResponse;
import com.leadfix.device.service.DeviceService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DeviceController {

    private final DeviceService deviceService;

    public DeviceController(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @GetMapping("/api/clients/{clientId}/devices")
    public ApiResponse<List<DeviceResponse>> listForClient(@PathVariable Long clientId) {
        CurrentUser currentUser = SecurityUtils.currentUser();
        return ApiResponse.ok(deviceService.listForClient(currentUser, clientId));
    }

    @PostMapping("/api/clients/{clientId}/devices")
    public ApiResponse<DeviceResponse> create(@PathVariable Long clientId, @Valid @RequestBody DeviceRequest request) {
        CurrentUser currentUser = SecurityUtils.currentUser();
        return ApiResponse.ok(deviceService.create(currentUser, clientId, request));
    }

    @GetMapping("/api/devices/{deviceId}")
    public ApiResponse<DeviceResponse> get(@PathVariable Long deviceId) {
        CurrentUser currentUser = SecurityUtils.currentUser();
        return ApiResponse.ok(deviceService.get(currentUser, deviceId));
    }

    @PutMapping("/api/devices/{deviceId}")
    public ApiResponse<DeviceResponse> update(@PathVariable Long deviceId, @Valid @RequestBody DeviceRequest request) {
        CurrentUser currentUser = SecurityUtils.currentUser();
        return ApiResponse.ok(deviceService.update(currentUser, deviceId, request));
    }

    @DeleteMapping("/api/devices/{deviceId}")
    public ApiResponse<Void> delete(@PathVariable Long deviceId) {
        CurrentUser currentUser = SecurityUtils.currentUser();
        deviceService.delete(currentUser, deviceId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/api/devices/{deviceId}/repair-history")
    public ApiResponse<List<DeviceRepairHistoryItem>> repairHistory(@PathVariable Long deviceId) {
        CurrentUser currentUser = SecurityUtils.currentUser();
        return ApiResponse.ok(deviceService.repairHistory(currentUser, deviceId));
    }
}

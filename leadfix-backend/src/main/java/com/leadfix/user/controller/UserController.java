package com.leadfix.user.controller;

import com.leadfix.client.dto.ClientResponse;
import com.leadfix.common.response.ApiResponse;
import com.leadfix.common.response.PageResponse;
import com.leadfix.common.security.SecurityUtils;
import com.leadfix.lead.dto.LeadResponse;
import com.leadfix.user.dto.UserCreateRequest;
import com.leadfix.user.dto.UserEnabledUpdateRequest;
import com.leadfix.user.dto.TelegramInviteResponse;
import com.leadfix.user.dto.UserResponse;
import com.leadfix.user.dto.UserRoleUpdateRequest;
import com.leadfix.user.dto.UserUpdateRequest;
import com.leadfix.user.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public ApiResponse<List<UserResponse>> list() {
        return ApiResponse.ok(userService.list(SecurityUtils.currentUser()));
    }

    @GetMapping("/{id}/accessible-clients")
    public ApiResponse<PageResponse<ClientResponse>> accessibleClients(
            @PathVariable Long id,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ApiResponse.ok(userService.accessibleClients(SecurityUtils.currentUser(), id, search, page, size));
    }

    @GetMapping("/{id}/accessible-leads")
    public ApiResponse<PageResponse<LeadResponse>> accessibleLeads(
            @PathVariable Long id,
            @RequestParam(required = false) Long clientId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ApiResponse.ok(userService.accessibleLeads(SecurityUtils.currentUser(), id, clientId, search, page, size));
    }

    @PostMapping
    public ApiResponse<UserResponse> create(@Valid @RequestBody UserCreateRequest request) {
        return ApiResponse.ok(userService.create(SecurityUtils.currentUser(), request), "User created");
    }

    @PutMapping("/{id}")
    public ApiResponse<UserResponse> update(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest request) {
        return ApiResponse.ok(userService.update(SecurityUtils.currentUser(), id, request), "User updated");
    }

    @PatchMapping("/{id}/enabled")
    public ApiResponse<UserResponse> updateEnabled(
            @PathVariable Long id,
            @Valid @RequestBody UserEnabledUpdateRequest request
    ) {
        return ApiResponse.ok(userService.updateEnabled(SecurityUtils.currentUser(), id, request), "User status updated");
    }

    @PatchMapping("/{id}/role")
    public ApiResponse<UserResponse> updateRole(@PathVariable Long id, @Valid @RequestBody UserRoleUpdateRequest request) {
        return ApiResponse.ok(userService.updateRole(SecurityUtils.currentUser(), id, request), "User role updated");
    }

    @PostMapping("/{id}/telegram-invite")
    public ApiResponse<TelegramInviteResponse> generateTelegramInvite(@PathVariable Long id) {
        return ApiResponse.ok(userService.generateTelegramInvite(SecurityUtils.currentUser(), id), "Telegram invite generated");
    }

    @PostMapping("/{id}/telegram-invite/regenerate")
    public ApiResponse<TelegramInviteResponse> regenerateTelegramInvite(@PathVariable Long id) {
        return ApiResponse.ok(userService.generateTelegramInvite(SecurityUtils.currentUser(), id), "Telegram invite regenerated");
    }

    @GetMapping("/{id}/telegram-invite")
    public ApiResponse<TelegramInviteResponse> getTelegramInvite(@PathVariable Long id) {
        return ApiResponse.ok(userService.getTelegramInvite(SecurityUtils.currentUser(), id));
    }
}

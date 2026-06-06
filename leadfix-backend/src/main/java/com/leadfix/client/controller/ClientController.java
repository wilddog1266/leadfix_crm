package com.leadfix.client.controller;

import com.leadfix.client.dto.ClientRequest;
import com.leadfix.client.dto.ClientResponse;
import com.leadfix.client.service.ClientService;
import com.leadfix.common.response.ApiResponse;
import com.leadfix.common.response.PageResponse;
import com.leadfix.common.security.SecurityUtils;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/clients")
public class ClientController {

    private final ClientService clientService;

    public ClientController(ClientService clientService) {
        this.clientService = clientService;
    }

    @PostMapping
    public ApiResponse<ClientResponse> create(@Valid @RequestBody ClientRequest request) {
        return ApiResponse.ok(clientService.create(SecurityUtils.currentUser(), request), "Client created");
    }

    @GetMapping
    public ApiResponse<PageResponse<ClientResponse>> list(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort,
            @RequestParam(defaultValue = "false") boolean includeArchived,
            @RequestParam(defaultValue = "false") boolean archivedOnly
    ) {
        return ApiResponse.ok(clientService.list(SecurityUtils.currentUser(), search, page, size, sort, includeArchived, archivedOnly));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "createdAt,desc") String sort
    ) {
        byte[] csv = clientService.exportCsv(SecurityUtils.currentUser(), search, sort);
        return csvAttachment("leadfix-clients.csv", csv);
    }

    @GetMapping("/{id}")
    public ApiResponse<ClientResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(clientService.get(SecurityUtils.currentUser(), id));
    }

    @PutMapping("/{id}")
    public ApiResponse<ClientResponse> update(@PathVariable Long id, @Valid @RequestBody ClientRequest request) {
        return ApiResponse.ok(clientService.update(SecurityUtils.currentUser(), id, request), "Client updated");
    }

    @PostMapping("/{id}/archive")
    public ApiResponse<ClientResponse> archive(@PathVariable Long id) {
        return ApiResponse.ok(clientService.archive(SecurityUtils.currentUser(), id), "Client archived");
    }

    @PostMapping("/{id}/restore")
    public ApiResponse<ClientResponse> restore(@PathVariable Long id) {
        return ApiResponse.ok(clientService.restore(SecurityUtils.currentUser(), id), "Client restored");
    }

    private ResponseEntity<byte[]> csvAttachment(String filename, byte[] csv) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(csv);
    }
}

package com.leadfix.client.mapper;

import com.leadfix.client.dto.ClientResponse;
import com.leadfix.client.entity.Client;
import org.springframework.stereotype.Component;

@Component
public class ClientMapper {

    public ClientResponse toResponse(Client client) {
        return new ClientResponse(
                client.getId(),
                client.getCompany().getId(),
                client.getFullName(),
                client.getPhone(),
                client.getEmail(),
                client.getSource(),
                client.getNotes(),
                client.isArchived(),
                client.getArchivedAt(),
                client.getCreatedAt(),
                client.getUpdatedAt()
        );
    }
}

package com.leadfix.lead.mapper;

import com.leadfix.device.entity.Device;
import com.leadfix.lead.dto.LeadResponse;
import com.leadfix.lead.dto.PublicRepairStatusResponse;
import com.leadfix.lead.entity.Lead;
import com.leadfix.user.dto.AssigneeResponse;
import com.leadfix.user.entity.User;
import org.springframework.stereotype.Component;

@Component
public class LeadMapper {

    public LeadResponse toResponse(Lead lead) {
        User primaryAssignee = primaryAssignee(lead);
        return new LeadResponse(
                lead.getId(),
                lead.getCompany().getId(),
                lead.getClient() == null ? null : lead.getClient().getId(),
                lead.getDevice() == null ? null : lead.getDevice().getId(),
                primaryAssignee == null ? null : primaryAssignee.getId(),
                primaryAssignee == null ? null : primaryAssignee.getFullName(),
                primaryAssignee == null ? null : primaryAssignee.getEmail(),
                primaryAssignee == null ? null : primaryAssignee.getRole(),
                lead.getAssigneeUsers().stream().map(this::toAssigneeResponse).toList(),
                lead.getCustomerName(),
                lead.getCustomerPhone(),
                lead.getDeviceType(),
                lead.getDeviceModel(),
                lead.getProblemDescription(),
                lead.getSource(),
                lead.getStatus(),
                lead.getEstimatedPrice(),
                lead.getFinalPrice(),
                lead.getFinalPrice() == null ? lead.getEstimatedPrice() : lead.getFinalPrice(),
                lead.getCreatedAt(),
                lead.getUpdatedAt(),
                lead.getCompletedAt(),
                lead.getCancelledAt(),
                lead.getDiagnosis(),
                lead.getWorkPerformed(),
                lead.getTechnicianNotes(),
                lead.isArchived(),
                lead.getArchivedAt()
        );
    }

    private User primaryAssignee(Lead lead) {
        return lead.getAssigneeUsers().stream().findFirst().orElse(null);
    }

    private AssigneeResponse toAssigneeResponse(User user) {
        return new AssigneeResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getTelegramChatId() != null
        );
    }

    public PublicRepairStatusResponse toPublicRepairStatusResponse(Lead lead) {
        Device device = lead.getDevice();
        return new PublicRepairStatusResponse(
                lead.getCustomerName(),
                lead.getDeviceType(),
                lead.getDeviceModel(),
                device == null ? null : device.getBrand(),
                device == null ? null : device.getCategory(),
                lead.getStatus(),
                lead.getCreatedAt(),
                lead.getUpdatedAt(),
                lead.getCompletedAt(),
                lead.getCancelledAt()
        );
    }
}

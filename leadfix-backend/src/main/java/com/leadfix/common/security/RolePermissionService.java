package com.leadfix.common.security;

import com.leadfix.common.exception.ForbiddenException;
import com.leadfix.lead.entity.Lead;
import com.leadfix.reminder.entity.Reminder;
import com.leadfix.user.entity.UserRole;
import org.springframework.stereotype.Service;

@Service
public class RolePermissionService {

    public boolean isOwner(CurrentUser currentUser) {
        return role(currentUser) == UserRole.OWNER;
    }

    public boolean isManagerOrOwner(CurrentUser currentUser) {
        UserRole role = role(currentUser);
        return role == UserRole.OWNER || role == UserRole.MANAGER;
    }

    public boolean isTechnician(CurrentUser currentUser) {
        return role(currentUser) == UserRole.TECHNICIAN;
    }

    public void requireManagerOrOwner(CurrentUser currentUser) {
        if (!isManagerOrOwner(currentUser)) {
            throw forbidden();
        }
    }

    public void requireOwner(CurrentUser currentUser) {
        if (!isOwner(currentUser)) {
            throw forbidden();
        }
    }

    public void requireCanViewUsers(CurrentUser currentUser) {
        if (!isManagerOrOwner(currentUser)) {
            throw forbidden();
        }
    }

    public void requireCanAccessLead(CurrentUser currentUser, Lead lead) {
        if (!canAccessLead(currentUser, lead)) {
            throw forbidden();
        }
    }

    public void requireCanModifyLead(CurrentUser currentUser, Lead lead) {
        if (!canModifyLead(currentUser, lead)) {
            throw forbidden();
        }
    }

    public void requireCanDeleteLead(CurrentUser currentUser) {
        if (!isManagerOrOwner(currentUser)) {
            throw forbidden();
        }
    }

    public void requireCanDeleteClient(CurrentUser currentUser) {
        if (!isManagerOrOwner(currentUser)) {
            throw forbidden();
        }
    }

    public void requireCanAccessReminder(CurrentUser currentUser, Reminder reminder) {
        if (!canAccessReminder(currentUser, reminder)) {
            throw forbidden();
        }
    }

    public void requireCanModifyReminder(CurrentUser currentUser, Reminder reminder) {
        if (!canModifyReminder(currentUser, reminder)) {
            throw forbidden();
        }
    }

    public void requireCanDeleteReminder(CurrentUser currentUser) {
        if (!isManagerOrOwner(currentUser)) {
            throw forbidden();
        }
    }

    public void requireCanViewDashboard(CurrentUser currentUser) {
        if (!isManagerOrOwner(currentUser)) {
            throw forbidden();
        }
    }

    public void requireCanViewGlobalActivities(CurrentUser currentUser) {
        if (!isManagerOrOwner(currentUser)) {
            throw forbidden();
        }
    }

    public boolean canAccessLead(CurrentUser currentUser, Lead lead) {
        if (isManagerOrOwner(currentUser)) {
            return true;
        }
        return isTechnician(currentUser)
                && lead.getAssigneeUsers().stream().anyMatch(user -> user.getId().equals(currentUser.userId()));
    }

    public boolean canModifyLead(CurrentUser currentUser, Lead lead) {
        return canAccessLead(currentUser, lead);
    }

    public boolean canAccessReminder(CurrentUser currentUser, Reminder reminder) {
        if (isManagerOrOwner(currentUser)) {
            return true;
        }
        return isTechnician(currentUser)
                && reminder.getAssigneeUsers().stream().anyMatch(user -> user.getId().equals(currentUser.userId()));
    }

    public boolean canModifyReminder(CurrentUser currentUser, Reminder reminder) {
        return canAccessReminder(currentUser, reminder);
    }

    private UserRole role(CurrentUser currentUser) {
        return UserRole.valueOf(currentUser.role());
    }

    private ForbiddenException forbidden() {
        return new ForbiddenException("You do not have permission to perform this action");
    }
}

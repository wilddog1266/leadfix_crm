package com.leadfix.reminder.specification;

import com.leadfix.reminder.entity.Reminder;
import com.leadfix.reminder.entity.ReminderStatus;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

public final class ReminderSpecification {

    private ReminderSpecification() {
    }

    public static Specification<Reminder> filter(
            Long companyId,
            ReminderStatus status,
            Long leadId,
            Long clientId,
            Long assignedToUserId,
            Instant dueFrom,
            Instant dueTo,
            Boolean overdue
    ) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(criteriaBuilder.equal(root.get("company").get("id"), companyId));
            predicates.add(criteriaBuilder.isFalse(root.get("archived")));

            if (status != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), status));
            }
            if (leadId != null) {
                predicates.add(criteriaBuilder.equal(root.get("lead").get("id"), leadId));
            }
            if (clientId != null) {
                predicates.add(criteriaBuilder.equal(root.get("client").get("id"), clientId));
            }
            if (assignedToUserId != null) {
                query.distinct(true);
                var assigneeJoin = root.join("assignees", JoinType.LEFT);
                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.equal(root.get("assignedToUser").get("id"), assignedToUserId),
                        criteriaBuilder.equal(assigneeJoin.get("user").get("id"), assignedToUserId)
                ));
            }
            if (dueFrom != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("dueAt"), dueFrom));
            }
            if (dueTo != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("dueAt"), dueTo));
            }
            if (Boolean.TRUE.equals(overdue)) {
                predicates.add(criteriaBuilder.lessThan(root.get("dueAt"), Instant.now()));
                predicates.add(criteriaBuilder.equal(root.get("status"), ReminderStatus.OPEN));
            } else if (Boolean.FALSE.equals(overdue)) {
                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.greaterThanOrEqualTo(root.get("dueAt"), Instant.now()),
                        criteriaBuilder.notEqual(root.get("status"), ReminderStatus.OPEN)
                ));
            }

            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }
}

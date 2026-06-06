package com.leadfix.lead.specification;

import com.leadfix.lead.entity.Lead;
import com.leadfix.lead.entity.LeadStatus;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

public final class LeadSpecification {

    private LeadSpecification() {
    }

    public static Specification<Lead> filter(
            Long companyId,
            String search,
            LeadStatus status,
            Long clientId,
            Long assignedToUserId,
            String source,
            Instant createdFrom,
            Instant createdTo
    ) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            predicates.add(criteriaBuilder.equal(root.get("company").get("id"), companyId));
            predicates.add(criteriaBuilder.isFalse(root.get("archived")));

            if (status != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), status));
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

            if (hasText(source)) {
                predicates.add(criteriaBuilder.equal(
                        criteriaBuilder.lower(root.get("source")),
                        source.trim().toLowerCase(Locale.ROOT)
                ));
            }

            if (createdFrom != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("createdAt"), createdFrom));
            }

            if (createdTo != null) {
                predicates.add(criteriaBuilder.lessThan(root.get("createdAt"), createdTo));
            }

            if (hasText(search)) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("customerName")), pattern),
                        criteriaBuilder.like(root.get("customerPhone"), "%" + search.trim() + "%"),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("deviceType")), pattern),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("deviceModel")), pattern)
                ));
            }

            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}

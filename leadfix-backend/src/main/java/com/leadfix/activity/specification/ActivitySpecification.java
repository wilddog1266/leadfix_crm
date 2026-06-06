package com.leadfix.activity.specification;

import com.leadfix.activity.entity.Activity;
import com.leadfix.activity.entity.ActivityType;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

public final class ActivitySpecification {

    private ActivitySpecification() {
    }

    public static Specification<Activity> filter(
            Long companyId,
            Long leadId,
            Long clientId,
            Long actorUserId,
            ActivityType type,
            Instant createdFrom,
            Instant createdTo
    ) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(criteriaBuilder.equal(root.get("company").get("id"), companyId));

            if (leadId != null) {
                predicates.add(criteriaBuilder.equal(root.get("lead").get("id"), leadId));
            }

            if (clientId != null) {
                predicates.add(criteriaBuilder.equal(root.get("client").get("id"), clientId));
            }

            if (actorUserId != null) {
                predicates.add(criteriaBuilder.equal(root.get("actorUser").get("id"), actorUserId));
            }

            if (type != null) {
                predicates.add(criteriaBuilder.equal(root.get("type"), type));
            }

            if (createdFrom != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("createdAt"), createdFrom));
            }

            if (createdTo != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("createdAt"), createdTo));
            }

            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }
}

package com.leadfix.client.specification;

import com.leadfix.client.entity.Client;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

public final class ClientSpecification {

    private ClientSpecification() {
    }

    public static Specification<Client> filter(Long companyId, String search) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(criteriaBuilder.equal(root.get("company").get("id"), companyId));
            predicates.add(criteriaBuilder.isFalse(root.get("archived")));

            if (search != null && !search.isBlank()) {
                String trimmedSearch = search.trim();
                String pattern = "%" + trimmedSearch.toLowerCase(Locale.ROOT) + "%";
                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("fullName")), pattern),
                        criteriaBuilder.like(root.get("phone"), "%" + trimmedSearch + "%"),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("email")), pattern)
                ));
            }

            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }
}

package com.leadfix.dashboard.service;

import com.leadfix.activity.dto.ActivityResponse;
import com.leadfix.activity.mapper.ActivityMapper;
import com.leadfix.activity.repository.ActivityRepository;
import com.leadfix.client.repository.ClientRepository;
import com.leadfix.common.response.PageResponse;
import com.leadfix.common.security.CurrentUser;
import com.leadfix.common.security.RolePermissionService;
import com.leadfix.dashboard.dto.DashboardSummaryResponse;
import com.leadfix.dashboard.dto.LeadStatusDistributionItem;
import com.leadfix.dashboard.specification.DashboardSpecifications;
import com.leadfix.lead.entity.Lead;
import com.leadfix.lead.entity.LeadStatus;
import com.leadfix.lead.repository.LeadRepository;
import com.leadfix.reminder.entity.Reminder;
import com.leadfix.reminder.entity.ReminderStatus;
import com.leadfix.reminder.repository.ReminderRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private static final int MAX_PAGE_SIZE = 100;

    private final LeadRepository leadRepository;
    private final ReminderRepository reminderRepository;
    private final ClientRepository clientRepository;
    private final ActivityRepository activityRepository;
    private final ActivityMapper activityMapper;
    private final EntityManager entityManager;
    private final RolePermissionService permissions;

    public DashboardService(
            LeadRepository leadRepository,
            ReminderRepository reminderRepository,
            ClientRepository clientRepository,
            ActivityRepository activityRepository,
            ActivityMapper activityMapper,
            EntityManager entityManager,
            RolePermissionService permissions
    ) {
        this.leadRepository = leadRepository;
        this.reminderRepository = reminderRepository;
        this.clientRepository = clientRepository;
        this.activityRepository = activityRepository;
        this.activityMapper = activityMapper;
        this.entityManager = entityManager;
        this.permissions = permissions;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse summary(CurrentUser currentUser, LocalDate from, LocalDate to) {
        permissions.requireCanViewDashboard(currentUser);
        Instant fromInstant = startOfDay(from);
        Instant toInstant = startOfNextDay(to);

        return new DashboardSummaryResponse(
                countLeads(currentUser.companyId(), LeadStatus.NEW, fromInstant, toInstant),
                countLeads(currentUser.companyId(), LeadStatus.RECEIVED, fromInstant, toInstant),
                countLeads(currentUser.companyId(), LeadStatus.DIAGNOSIS, fromInstant, toInstant),
                countLeads(currentUser.companyId(), LeadStatus.IN_PROGRESS, fromInstant, toInstant),
                countLeads(currentUser.companyId(), LeadStatus.WAITING_PARTS, fromInstant, toInstant),
                countLeads(currentUser.companyId(), LeadStatus.READY, fromInstant, toInstant),
                countLeads(currentUser.companyId(), LeadStatus.COMPLETED, fromInstant, toInstant),
                countLeads(currentUser.companyId(), LeadStatus.CANCELLED, fromInstant, toInstant),
                countOverdueReminders(currentUser.companyId()),
                countDueTodayReminders(currentUser.companyId()),
                clientRepository.countByCompanyIdAndArchivedFalse(currentUser.companyId()),
                sumEstimatedRevenue(currentUser.companyId(), fromInstant, toInstant),
                sumCompletedRevenue(currentUser.companyId(), fromInstant, toInstant)
        );
    }

    @Transactional(readOnly = true)
    public List<LeadStatusDistributionItem> leadStatuses(CurrentUser currentUser, LocalDate from, LocalDate to) {
        permissions.requireCanViewDashboard(currentUser);
        Instant fromInstant = startOfDay(from);
        Instant toInstant = startOfNextDay(to);
        return Arrays.stream(LeadStatus.values())
                .map(status -> new LeadStatusDistributionItem(status, countLeads(currentUser.companyId(), status, fromInstant, toInstant)))
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<ActivityResponse> recentActivities(CurrentUser currentUser, int page, int size) {
        permissions.requireCanViewDashboard(currentUser);
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
        return PageResponse.from(activityRepository.findAll(
                DashboardSpecifications.activityCreatedBetween(currentUser.companyId(), null, null),
                pageable
        ).map(activityMapper::toResponse));
    }

    private long countLeads(Long companyId, LeadStatus status, Instant from, Instant to) {
        return leadRepository.count(leadMetricSpec(companyId, status, from, to));
    }

    private BigDecimal sumEstimatedRevenue(Long companyId, Instant from, Instant to) {
        return sumLeadPrice(companyId, "estimatedPrice", null, true, from, to);
    }

    private BigDecimal sumCompletedRevenue(Long companyId, Instant from, Instant to) {
        return sumCompletedEffectiveRevenue(companyId, from, to);
    }

    private BigDecimal sumLeadPrice(
            Long companyId,
            String priceField,
            LeadStatus requiredStatus,
            boolean excludeCancelled,
            Instant from,
            Instant to
    ) {
        CriteriaBuilder criteriaBuilder = entityManager.getCriteriaBuilder();
        CriteriaQuery<BigDecimal> query = criteriaBuilder.createQuery(BigDecimal.class);
        Root<Lead> root = query.from(Lead.class);
        List<Predicate> predicates = new java.util.ArrayList<>();

        predicates.add(criteriaBuilder.equal(root.get("company").get("id"), companyId));
        if (requiredStatus != null) {
            predicates.add(criteriaBuilder.equal(root.get("status"), requiredStatus));
        }
        if (excludeCancelled) {
            predicates.add(criteriaBuilder.notEqual(root.get("status"), LeadStatus.CANCELLED));
        }
        if (from != null) {
            predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("createdAt"), from));
        }
        if (to != null) {
            predicates.add(criteriaBuilder.lessThan(root.get("createdAt"), to));
        }

        query.select(criteriaBuilder.coalesce(criteriaBuilder.sum(root.<BigDecimal>get(priceField)), BigDecimal.ZERO));
        query.where(criteriaBuilder.and(predicates.toArray(Predicate[]::new)));
        return entityManager.createQuery(query).getSingleResult();
    }

    private BigDecimal sumCompletedEffectiveRevenue(Long companyId, Instant from, Instant to) {
        CriteriaBuilder criteriaBuilder = entityManager.getCriteriaBuilder();
        CriteriaQuery<BigDecimal> query = criteriaBuilder.createQuery(BigDecimal.class);
        Root<Lead> root = query.from(Lead.class);
        List<Predicate> predicates = new java.util.ArrayList<>();

        predicates.add(criteriaBuilder.equal(root.get("company").get("id"), companyId));
        predicates.add(criteriaBuilder.equal(root.get("status"), LeadStatus.COMPLETED));
        if (from != null) {
            predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("createdAt"), from));
        }
        if (to != null) {
            predicates.add(criteriaBuilder.lessThan(root.get("createdAt"), to));
        }

        query.select(criteriaBuilder.coalesce(
                criteriaBuilder.sum(criteriaBuilder.coalesce(root.<BigDecimal>get("finalPrice"), root.<BigDecimal>get("estimatedPrice"))),
                BigDecimal.ZERO
        ));
        query.where(criteriaBuilder.and(predicates.toArray(Predicate[]::new)));
        return entityManager.createQuery(query).getSingleResult();
    }

    private long countOverdueReminders(Long companyId) {
        Instant now = Instant.now();
        return reminderRepository.count(openReminderSpec(companyId, null, now));
    }

    private long countDueTodayReminders(Long companyId) {
        Instant todayStart = LocalDate.now(ZoneOffset.UTC).atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant tomorrowStart = LocalDate.now(ZoneOffset.UTC).plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        return reminderRepository.count(openReminderSpec(companyId, todayStart, tomorrowStart));
    }

    private Specification<Lead> leadMetricSpec(Long companyId, LeadStatus status, Instant from, Instant to) {
        return DashboardSpecifications.leadCreatedBetween(companyId, from, to)
                .and((root, query, criteriaBuilder) -> status == null
                        ? criteriaBuilder.conjunction()
                        : criteriaBuilder.equal(root.get("status"), status));
    }

    private Specification<Reminder> openReminderSpec(Long companyId, Instant dueFrom, Instant dueTo) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new java.util.ArrayList<>();
            predicates.add(criteriaBuilder.equal(root.get("company").get("id"), companyId));
            predicates.add(criteriaBuilder.equal(root.get("status"), ReminderStatus.OPEN));
            predicates.add(criteriaBuilder.isFalse(root.get("archived")));
            if (dueFrom != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("dueAt"), dueFrom));
            }
            if (dueTo != null) {
                predicates.add(criteriaBuilder.lessThan(root.get("dueAt"), dueTo));
            }
            if (dueFrom == null && dueTo != null) {
                predicates.add(criteriaBuilder.lessThan(root.get("dueAt"), dueTo));
            }
            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private Instant startOfDay(LocalDate date) {
        return date == null ? null : date.atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    private Instant startOfNextDay(LocalDate date) {
        return date == null ? null : date.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
    }
}

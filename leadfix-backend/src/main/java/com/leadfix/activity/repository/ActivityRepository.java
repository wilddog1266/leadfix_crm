package com.leadfix.activity.repository;

import com.leadfix.activity.entity.Activity;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ActivityRepository extends JpaRepository<Activity, Long>, JpaSpecificationExecutor<Activity> {

    @Modifying
    @Query("delete from Activity activity where activity.company.id = :companyId and activity.lead.id = :leadId")
    void deleteAllByCompanyIdAndLeadId(@Param("companyId") Long companyId, @Param("leadId") Long leadId);

    @Modifying
    @Query("delete from Activity activity where activity.company.id = :companyId and activity.client.id = :clientId")
    void deleteAllByCompanyIdAndClientId(@Param("companyId") Long companyId, @Param("clientId") Long clientId);
}

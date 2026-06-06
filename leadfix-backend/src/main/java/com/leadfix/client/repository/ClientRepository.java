package com.leadfix.client.repository;

import com.leadfix.client.entity.Client;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;



public interface ClientRepository extends JpaRepository<Client, Long>, JpaSpecificationExecutor<Client> {

    Optional<Client> findByIdAndCompanyId(Long id, Long companyId);

    List<Client> findByIdInAndCompanyId(Collection<Long> ids, Long companyId);

    long countByCompanyIdAndArchivedFalse(Long companyId);

    boolean existsByCompanyIdAndPhone(Long companyId, String phone);

    boolean existsByCompanyIdAndPhoneAndIdNot(Long companyId, String phone, Long id);

    @Query("""
            select client from Client client
            where client.company.id = :companyId
              and (:archivedFilter is null or client.archived = :archivedFilter)
              and (
                :search is null
                or :search = ''
                or lower(client.fullName) like lower(concat('%', :search, '%'))
                or client.phone like concat('%', :search, '%')
                or lower(client.email) like lower(concat('%', :search, '%'))
              )
            """)
    Page<Client> searchByCompany(
            @Param("companyId") Long companyId,
            @Param("search") String search,
            @Param("archivedFilter") Boolean archivedFilter,
            Pageable pageable
    );

    @Query("""
            select c from Client c
            where c.company.id = :companyId
              and c.archived = false
              and exists (
                  select l.id from Lead l
                  left join l.assignees a
                  where l.client = c
                    and (l.assignedToUser.id = :employeeId or a.user.id = :employeeId)
              )
              and (
                :search is null
                or :search = ''
                or lower(c.fullName) like lower(concat('%', :search, '%'))
                or c.phone like concat('%', :search, '%')
                or lower(c.email) like lower(concat('%', :search, '%'))
              )
            order by lower(c.fullName) asc
            """)
    Page<Client> searchAccessibleByEmployee(
            @Param("companyId") Long companyId,
            @Param("employeeId") Long employeeId,
            @Param("search") String search,
            Pageable pageable
    );
}

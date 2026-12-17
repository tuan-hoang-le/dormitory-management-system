package vn.edu.ktx.dms.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.ktx.dms.domain.Contract;
import vn.edu.ktx.dms.domain.ContractStatus;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ContractRepository extends JpaRepository<Contract, Long> {

    boolean existsByContractCode(String contractCode);

    boolean existsByContractCodeAndIdNot(String contractCode, Long id);

    @Query("select c from Contract c join fetch c.student where c.id = :id")
    Optional<Contract> findDetailById(@Param("id") Long id);

    @Query("select c from Contract c join fetch c.student order by c.createdAt desc")
    List<Contract> findAllWithStudent();

    @Query("select c from Contract c join fetch c.student where c.student.id = :studentId order by c.startDate desc")
    List<Contract> findByStudentIdWithStudent(@Param("studentId") Long studentId);

    @Query("""
            select c from Contract c
            where c.student.id = :studentId
              and c.status in :statuses
              and c.startDate <= :endDate
              and c.endDate >= :startDate
              and (:excludeId is null or c.id <> :excludeId)
            """)
    List<Contract> findOverlapCandidates(@Param("studentId") Long studentId,
                                         @Param("statuses") Collection<ContractStatus> statuses,
                                         @Param("startDate") LocalDate startDate,
                                         @Param("endDate") LocalDate endDate,
                                         @Param("excludeId") Long excludeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Contract c where c.id in :ids order by c.id")
    List<Contract> lockAllByIds(@Param("ids") Collection<Long> ids);

    @Query("select distinct c.student.id from Contract c where c.status in :statuses")
    List<Long> findStudentIdsWithStatus(@Param("statuses") Collection<ContractStatus> statuses);

    @Query("""
            select c from Contract c join fetch c.student
            where c.status in :statuses
              and c.startDate <= :periodEnd
              and c.endDate >= :periodStart
            """)
    List<Contract> findBillable(@Param("statuses") Collection<ContractStatus> statuses,
                                @Param("periodStart") LocalDate periodStart,
                                @Param("periodEnd") LocalDate periodEnd);

    List<Contract> findByStatusAndEndDateBefore(ContractStatus status, LocalDate date);

    List<Contract> findByStatusAndSignedAtIsNotNullAndStartDateLessThanEqual(ContractStatus status, LocalDate date);

    /** Hợp đồng còn hiệu lực nhưng đã được duyệt kết thúc vào một ngày trong tương lai (đến ngày thì chốt). */
    List<Contract> findByStatusAndTerminatedAtLessThanEqual(ContractStatus status, java.time.LocalDateTime time);

    Optional<Contract> findFirstByStudentIdAndStatus(Long studentId, ContractStatus status);

    boolean existsByStudentId(Long studentId);

    boolean existsByCreatedById(Long accountId);
}

package vn.edu.ktx.dms.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import vn.edu.ktx.dms.domain.ApprovalAction;
import vn.edu.ktx.dms.domain.ApprovalRequest;
import vn.edu.ktx.dms.domain.ApprovalStatus;

import java.util.List;
import java.util.Optional;

public interface ApprovalRequestRepository extends JpaRepository<ApprovalRequest, Long> {

    @Query("select a from ApprovalRequest a join fetch a.requestedBy left join fetch a.reviewedBy order by a.createdAt desc, a.id desc")
    List<ApprovalRequest> findAllDetailed();

    @Query("select a from ApprovalRequest a join fetch a.requestedBy left join fetch a.reviewedBy where a.requestedBy.id = :accountId order by a.createdAt desc, a.id desc")
    List<ApprovalRequest> findByRequesterDetailed(@Param("accountId") Long accountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from ApprovalRequest a where a.id = :id")
    Optional<ApprovalRequest> findByIdForUpdate(@Param("id") Long id);

    boolean existsByActionTypeAndTargetIdAndStatus(ApprovalAction actionType, Long targetId, ApprovalStatus status);

    boolean existsByRequestedById(Long accountId);

    void deleteByRequestedById(Long accountId);

    long countByStatus(ApprovalStatus status);
}

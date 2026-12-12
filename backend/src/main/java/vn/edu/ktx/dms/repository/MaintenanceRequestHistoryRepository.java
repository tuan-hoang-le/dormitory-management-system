package vn.edu.ktx.dms.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.ktx.dms.domain.MaintenanceRequestHistory;

import java.util.List;

public interface MaintenanceRequestHistoryRepository extends JpaRepository<MaintenanceRequestHistory, Long> {

    @Query("select h from MaintenanceRequestHistory h join fetch h.updatedBy where h.request.id = :requestId order by h.createdAt, h.id")
    List<MaintenanceRequestHistory> findByRequestId(@Param("requestId") Long requestId);

    boolean existsByUpdatedById(Long accountId);
}

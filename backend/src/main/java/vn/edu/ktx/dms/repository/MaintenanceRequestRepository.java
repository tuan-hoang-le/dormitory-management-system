package vn.edu.ktx.dms.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.ktx.dms.domain.MaintenanceRequest;

import java.util.List;
import java.util.Optional;

public interface MaintenanceRequestRepository extends JpaRepository<MaintenanceRequest, Long> {

    @Query("select r from MaintenanceRequest r join fetch r.student join fetch r.room left join fetch r.assignedTo order by r.createdAt desc")
    List<MaintenanceRequest> findAllDetailed();

    @Query("select r from MaintenanceRequest r join fetch r.student join fetch r.room left join fetch r.assignedTo where r.student.id = :studentId order by r.createdAt desc")
    List<MaintenanceRequest> findByStudentIdDetailed(@Param("studentId") Long studentId);

    @Query("select r from MaintenanceRequest r join fetch r.student join fetch r.room left join fetch r.assignedTo where r.id = :id")
    Optional<MaintenanceRequest> findDetailById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from MaintenanceRequest r where r.id = :id")
    Optional<MaintenanceRequest> findByIdForUpdate(@Param("id") Long id);

    boolean existsByRequestCode(String requestCode);

    boolean existsByStudentId(Long studentId);

    boolean existsByRoomId(Long roomId);

    boolean existsByAssignedToId(Long accountId);
}

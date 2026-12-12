package vn.edu.ktx.dms.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.ktx.dms.domain.RegistrationStatus;
import vn.edu.ktx.dms.domain.RoomRegistration;

import java.util.List;
import java.util.Optional;

public interface RoomRegistrationRepository extends JpaRepository<RoomRegistration, Long> {

    @Query("""
            select r from RoomRegistration r
            join fetch r.student
            left join fetch r.preferredRoom
            left join fetch r.reviewedBy
            order by r.registeredAt desc, r.id desc
            """)
    List<RoomRegistration> findAllDetailed();

    @Query("""
            select r from RoomRegistration r
            join fetch r.student
            left join fetch r.preferredRoom
            left join fetch r.reviewedBy
            where r.student.id = :studentId
            order by r.registeredAt desc, r.id desc
            """)
    List<RoomRegistration> findByStudentIdDetailed(@Param("studentId") Long studentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RoomRegistration r where r.id = :id")
    Optional<RoomRegistration> findByIdForUpdate(@Param("id") Long id);

    boolean existsByStudentIdAndStatus(Long studentId, RegistrationStatus status);

    List<RoomRegistration> findByStudentIdAndStatus(Long studentId, RegistrationStatus status);

    boolean existsByStudentId(Long studentId);

    boolean existsByPreferredRoomId(Long roomId);

    boolean existsByReviewedById(Long accountId);
}

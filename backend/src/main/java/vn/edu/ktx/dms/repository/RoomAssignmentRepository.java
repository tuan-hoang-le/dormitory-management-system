package vn.edu.ktx.dms.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.ktx.dms.domain.AssignmentStatus;
import vn.edu.ktx.dms.domain.RoomAssignment;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RoomAssignmentRepository extends JpaRepository<RoomAssignment, Long> {

    @Query("select a from RoomAssignment a join fetch a.room where a.student.id = :studentId and a.status = :status")
    Optional<RoomAssignment> findByStudentIdAndStatus(@Param("studentId") Long studentId, @Param("status") AssignmentStatus status);

    @Query("select a from RoomAssignment a join fetch a.room join fetch a.student where a.status = vn.edu.ktx.dms.domain.AssignmentStatus.ACTIVE")
    List<RoomAssignment> findAllActive();

    @Query("select a from RoomAssignment a join fetch a.student where a.contract.id = :contractId")
    List<RoomAssignment> findByContractId(@Param("contractId") Long contractId);

    long countByRoomIdAndStatus(Long roomId, AssignmentStatus status);

    @Query("select a.room.id, count(a) from RoomAssignment a where a.status = vn.edu.ktx.dms.domain.AssignmentStatus.ACTIVE group by a.room.id")
    List<Object[]> countActiveGroupedByRoom();

    @Query("""
            select a from RoomAssignment a join fetch a.student
            where a.room.id = :roomId
              and a.startDate <= :periodEnd
              and (a.endDate is null or a.endDate >= :periodStart)
            """)
    List<RoomAssignment> findInRoomDuring(@Param("roomId") Long roomId,
                                          @Param("periodStart") LocalDate periodStart,
                                          @Param("periodEnd") LocalDate periodEnd);

    @Query("""
            select a from RoomAssignment a join fetch a.room
            where a.student.id = :studentId
              and a.startDate <= :periodEnd
              and (a.endDate is null or a.endDate >= :periodStart)
            order by a.startDate desc
            """)
    List<RoomAssignment> findForStudentDuring(@Param("studentId") Long studentId,
                                              @Param("periodStart") LocalDate periodStart,
                                              @Param("periodEnd") LocalDate periodEnd);

    @Query("select distinct a.student.id from RoomAssignment a")
    List<Long> findStudentIdsEverAssigned();
}

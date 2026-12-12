package vn.edu.ktx.dms.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.ktx.dms.domain.UtilityReading;
import vn.edu.ktx.dms.domain.UtilityType;

import java.util.List;
import java.util.Optional;

public interface UtilityReadingRepository extends JpaRepository<UtilityReading, Long> {

    boolean existsByRoomIdAndUtilityTypeAndBillingPeriodGreaterThan(Long roomId, UtilityType type, String billingPeriod);

    Optional<UtilityReading> findByRoomIdAndUtilityTypeAndBillingPeriod(Long roomId, UtilityType type, String billingPeriod);

    Optional<UtilityReading> findFirstByRoomIdAndUtilityTypeAndBillingPeriodLessThanOrderByBillingPeriodDesc(Long roomId, UtilityType type, String billingPeriod);

    @Query("select r from UtilityReading r join fetch r.room where r.billingPeriod = :period order by r.room.roomCode, r.utilityType")
    List<UtilityReading> findByBillingPeriod(@Param("period") String period);

    boolean existsByRoomId(Long roomId);

    boolean existsByRecordedById(Long accountId);
}

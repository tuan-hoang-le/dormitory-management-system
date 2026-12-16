package vn.edu.ktx.dms.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.ktx.dms.domain.Invoice;
import vn.edu.ktx.dms.domain.InvoiceStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    @Query("select i.contract.id from Invoice i where i.billingPeriod = :period and i.status <> vn.edu.ktx.dms.domain.InvoiceStatus.CANCELLED")
    List<Long> findInvoicedContractIds(@Param("period") String period);

    @Query("select i.invoiceCode from Invoice i where i.invoiceCode like concat(:prefix, '%')")
    List<String> findCodesStartingWith(@Param("prefix") String prefix);

    @Query("""
            select case when count(i) > 0 then true else false end from Invoice i
            where i.student.id in :studentIds and i.billingPeriod = :period
              and i.status <> vn.edu.ktx.dms.domain.InvoiceStatus.CANCELLED
            """)
    boolean existsOpenForStudentsInPeriod(@Param("studentIds") Collection<Long> studentIds, @Param("period") String period);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.id = :id")
    Optional<Invoice> findByIdForUpdate(@Param("id") Long id);

    @Query("select i from Invoice i join fetch i.student join fetch i.contract where i.id = :id")
    Optional<Invoice> findDetailById(@Param("id") Long id);

    @Query("select distinct i from Invoice i join fetch i.student join fetch i.contract left join fetch i.payments order by i.billingPeriod desc, i.invoiceCode")
    List<Invoice> findAllWithStudentAndPayments();

    @Query("select distinct i from Invoice i join fetch i.student join fetch i.contract left join fetch i.payments where i.student.id = :studentId order by i.billingPeriod desc")
    List<Invoice> findByStudentIdWithPayments(@Param("studentId") Long studentId);

    @Query("select distinct i from Invoice i join fetch i.student left join fetch i.payments where i.billingPeriod = :period")
    List<Invoice> findByBillingPeriodWithPayments(@Param("period") String period);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select i from Invoice i
            where i.student.id in :studentIds and i.billingPeriod = :period
              and i.status <> vn.edu.ktx.dms.domain.InvoiceStatus.CANCELLED
            order by i.id
            """)
    List<Invoice> lockOpenForStudents(@Param("studentIds") Collection<Long> studentIds, @Param("period") String period);

    @Query("select distinct i from Invoice i left join fetch i.payments where i.contract.id = :contractId and i.status <> vn.edu.ktx.dms.domain.InvoiceStatus.CANCELLED")
    List<Invoice> findActiveByContractId(@Param("contractId") Long contractId);

    @Query("select distinct i from Invoice i join fetch i.student left join fetch i.payments where i.billingPeriod between :fromPeriod and :toPeriod")
    List<Invoice> findByPeriodRangeWithPayments(@Param("fromPeriod") String fromPeriod, @Param("toPeriod") String toPeriod);

    @Query("""
            select distinct i from Invoice i join fetch i.student join fetch i.contract left join fetch i.payments
            where i.transferClaimedAt is not null
              and i.status in (vn.edu.ktx.dms.domain.InvoiceStatus.UNPAID, vn.edu.ktx.dms.domain.InvoiceStatus.PARTIALLY_PAID)
            """)
    List<Invoice> findClaimedTransfers();

    boolean existsByStudentId(Long studentId);

    boolean existsByCreatedById(Long accountId);
}

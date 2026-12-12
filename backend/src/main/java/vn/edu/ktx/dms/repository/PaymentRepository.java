package vn.edu.ktx.dms.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.ktx.dms.domain.Payment;

import java.time.LocalDateTime;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    boolean existsByTransactionCode(String transactionCode);

    @Query("select p from Payment p left join fetch p.recordedBy where p.invoice.id = :invoiceId order by p.paidAt")
    List<Payment> findByInvoiceId(@Param("invoiceId") Long invoiceId);

    @Query("""
            select p from Payment p join fetch p.invoice i join fetch i.student
            where p.paidAt >= :from and p.paidAt < :to and i.status <> vn.edu.ktx.dms.domain.InvoiceStatus.CANCELLED
            """)
    List<Payment> findPaidBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    boolean existsByRecordedById(Long accountId);
}

package vn.edu.ktx.dms.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.ktx.dms.domain.InvoiceItem;

import java.util.Collection;
import java.util.List;

public interface InvoiceItemRepository extends JpaRepository<InvoiceItem, Long> {

    @Query("select it from InvoiceItem it where it.invoice.id in :invoiceIds")
    List<InvoiceItem> findByInvoiceIds(@Param("invoiceIds") Collection<Long> invoiceIds);
}

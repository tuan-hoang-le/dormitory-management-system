package vn.edu.ktx.dms.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.ktx.dms.domain.ContractHistory;

import java.util.List;

public interface ContractHistoryRepository extends JpaRepository<ContractHistory, Long> {

    @Query("select h from ContractHistory h left join fetch h.changedBy where h.contract.id = :contractId order by h.createdAt, h.id")
    List<ContractHistory> findByContractId(@Param("contractId") Long contractId);

    boolean existsByChangedById(Long accountId);
}

package vn.edu.ktx.dms.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.ktx.dms.domain.Account;
import vn.edu.ktx.dms.domain.AccountRole;
import vn.edu.ktx.dms.domain.AccountStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByUsername(String username);

    Optional<Account> findFirstByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCaseAndIdNot(String username, Long id);

    List<Account> findByRoleInAndStatusOrderByFullName(Collection<AccountRole> roles, AccountStatus status);
}

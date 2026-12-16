package vn.edu.ktx.dms.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.ktx.dms.domain.Account;
import vn.edu.ktx.dms.domain.AccountStatus;
import vn.edu.ktx.dms.domain.Student;
import vn.edu.ktx.dms.repository.AccountRepository;
import vn.edu.ktx.dms.repository.StudentRepository;

@Service
@RequiredArgsConstructor
public class AccountUserDetailsService implements UserDetailsService {

    private final AccountRepository accountRepository;
    private final StudentRepository studentRepository;

    @Override
    @Transactional(readOnly = true)
    public AccountPrincipal loadUserByUsername(String username) {
        Account account = accountRepository.findByUsername(username)
                .or(() -> accountRepository.findFirstByUsernameIgnoreCase(username))
                .orElseThrow(() -> new UsernameNotFoundException(username));
        Long studentId = studentRepository.findByAccountId(account.getId()).map(Student::getId).orElse(null);
        return new AccountPrincipal(account.getId(), account.getUsername(), account.getPasswordHash(),
                account.getFullName(), account.getRole(), account.getStatus() == AccountStatus.ACTIVE, studentId);
    }
}

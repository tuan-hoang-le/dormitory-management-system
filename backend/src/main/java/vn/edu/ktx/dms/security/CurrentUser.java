package vn.edu.ktx.dms.security;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.domain.Account;

@Component
@RequiredArgsConstructor
public class CurrentUser {

    private final EntityManager entityManager;

    public AccountPrincipal get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AccountPrincipal principal)) {
            throw new BusinessException(org.springframework.http.HttpStatus.UNAUTHORIZED, "Bạn cần đăng nhập");
        }
        return principal;
    }

    public Account accountRef() {
        return entityManager.getReference(Account.class, get().accountId());
    }

    public Long requireStudentId() {
        Long studentId = get().studentId();
        if (studentId == null) throw BusinessException.forbidden("Tài khoản chưa được liên kết với hồ sơ sinh viên");
        return studentId;
    }
}

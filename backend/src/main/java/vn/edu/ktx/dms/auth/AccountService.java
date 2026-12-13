package vn.edu.ktx.dms.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vn.edu.ktx.dms.auth.AccountDtos.*;
import vn.edu.ktx.dms.common.BusinessException;
import vn.edu.ktx.dms.domain.*;
import vn.edu.ktx.dms.repository.*;
import vn.edu.ktx.dms.security.CurrentUser;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;
    private final StudentRepository studentRepository;
    private final RoomRegistrationRepository registrationRepository;
    private final RoomAssignmentRepository assignmentRepository;
    private final ContractRepository contractRepository;
    private final ContractHistoryRepository contractHistoryRepository;
    private final UtilityReadingRepository utilityReadingRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final MaintenanceRequestRepository maintenanceRepository;
    private final MaintenanceRequestHistoryRepository maintenanceHistoryRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUser currentUser;
    private final vn.edu.ktx.dms.notification.NotificationService notifications;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<AccountResponse> list(AccountRole role, AccountStatus status, String keyword) {
        Map<Long, Student> studentByAccount = studentRepository.findAllWithAccount().stream()
                .filter(s -> s.getAccount() != null)
                .collect(Collectors.toMap(s -> s.getAccount().getId(), s -> s, (a, b) -> a));
        String q = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        return accountRepository.findAll().stream()
                .sorted(Comparator.comparing(Account::getId))
                .filter(a -> role == null || a.getRole() == role)
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> q.isEmpty()
                        || a.getUsername().toLowerCase(Locale.ROOT).contains(q)
                        || a.getFullName().toLowerCase(Locale.ROOT).contains(q))
                .map(a -> toResponse(a, studentByAccount.get(a.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse get(Long id) {
        Account account = load(id);
        Student student = studentRepository.findByAccountId(id).orElse(null);
        return toResponse(account, student);
    }

    @Transactional
    public AccountResponse create(CreateRequest req) {
        String username = req.username().trim();
        if (accountRepository.existsByUsernameIgnoreCase(username)) {
            throw BusinessException.conflict("Tên đăng nhập " + username + " đã tồn tại");
        }
        if (req.studentId() != null && req.role() != AccountRole.STUDENT) {
            throw BusinessException.badRequest("Chỉ tài khoản vai trò STUDENT mới được liên kết với hồ sơ sinh viên");
        }

        Account account = new Account();
        account.setUsername(username);
        account.setPasswordHash(passwordEncoder.encode(req.password()));
        account.setFullName(req.fullName().trim());
        account.setRole(req.role());
        account.setStatus(AccountStatus.ACTIVE);
        account.setCreatedAt(LocalDateTime.now(clock));
        accountRepository.save(account);

        Student linked = null;
        if (req.studentId() != null) {
            linked = linkStudent(account, req.studentId());
        }
        return toResponse(account, linked);
    }

    @Transactional
    public AccountResponse update(Long id, UpdateRequest req) {
        Account account = load(id);
        boolean isSelf = account.getId().equals(currentUser.get().accountId());
        if (isSelf && req.status() == AccountStatus.LOCKED) {
            throw BusinessException.badRequest("Không thể tự khóa tài khoản của chính mình");
        }
        if (isSelf && req.role() != account.getRole()) {
            throw BusinessException.badRequest("Không thể tự thay đổi vai trò của chính mình");
        }
        if (req.studentId() != null && req.role() != AccountRole.STUDENT) {
            throw BusinessException.badRequest("Chỉ tài khoản vai trò STUDENT mới được liên kết với hồ sơ sinh viên");
        }

        account.setFullName(req.fullName().trim());
        account.setRole(req.role());
        account.setStatus(req.status());
        if (StringUtils.hasText(req.newPassword())) {
            account.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        }

        Student existingLink = studentRepository.findByAccountId(id).orElse(null);
        Student linked = existingLink;
        if (req.role() != AccountRole.STUDENT) {
            if (existingLink != null) {
                existingLink.setAccount(null);
                linked = null;
            }
        } else if (req.studentId() == null) {
            if (existingLink != null) {
                existingLink.setAccount(null);
                linked = null;
            }
        } else if (existingLink == null || !existingLink.getId().equals(req.studentId())) {
            if (existingLink != null) {
                existingLink.setAccount(null);
                studentRepository.flush();
            }
            linked = linkStudent(account, req.studentId());
        }

        return toResponse(account, linked);
    }

    @Transactional
    public AccountResponse changeStatus(Long id, AccountStatus status) {
        Account account = load(id);
        if (account.getId().equals(currentUser.get().accountId()) && status == AccountStatus.LOCKED) {
            throw BusinessException.badRequest("Không thể tự khóa tài khoản của chính mình");
        }
        account.setStatus(status);
        return toResponse(account, studentRepository.findByAccountId(id).orElse(null));
    }

    @Transactional
    public AccountResponse changeRole(Long id, AccountRole role) {
        Account account = load(id);
        if (account.getId().equals(currentUser.get().accountId())) {
            throw BusinessException.badRequest("Không thể tự thay đổi vai trò của chính mình");
        }
        if (role != AccountRole.STUDENT) {
            studentRepository.findByAccountId(id).ifPresent(s -> s.setAccount(null));
        }
        account.setRole(role);
        return toResponse(account, studentRepository.findByAccountId(id).orElse(null));
    }

    @Transactional
    public DeleteResult delete(Long id) {
        Account account = load(id);
        if (account.getId().equals(currentUser.get().accountId())) {
            throw BusinessException.badRequest("Không thể xóa tài khoản của chính mình");
        }
        if (hasReferences(id)) {
            account.setStatus(AccountStatus.LOCKED);
            return new DeleteResult(account.getId(), account.getUsername(), false, AccountStatus.LOCKED,
                    "Tài khoản đã phát sinh dữ liệu nghiệp vụ nên không xóa vĩnh viễn mà chuyển sang trạng thái khóa (LOCKED)");
        }
        notifications.deleteForAccount(id);
        accountRepository.delete(account);
        return new DeleteResult(id, account.getUsername(), true, null, "Đã xóa tài khoản thành công");
    }

    private Student linkStudent(Account account, Long studentId) {
        Student student = studentRepository.findByIdForUpdate(studentId)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy sinh viên"));
        if (student.getStatus() != StudentStatus.ACTIVE) {
            throw BusinessException.badRequest("Hồ sơ sinh viên " + student.getStudentCode()
                    + " đã ngừng hoạt động, không thể liên kết tài khoản");
        }
        if (student.getAccount() != null && !student.getAccount().getId().equals(account.getId())) {
            throw BusinessException.conflict("Sinh viên " + student.getStudentCode() + " đã được liên kết với tài khoản khác");
        }
        student.setAccount(account);
        return student;
    }

    public boolean hasReferences(Long accountId) {
        return studentRepository.existsByAccountId(accountId)
                || registrationRepository.existsByReviewedById(accountId)
                || assignmentRepository.existsByAssignedById(accountId)
                || contractRepository.existsByCreatedById(accountId)
                || contractHistoryRepository.existsByChangedById(accountId)
                || utilityReadingRepository.existsByRecordedById(accountId)
                || invoiceRepository.existsByCreatedById(accountId)
                || paymentRepository.existsByRecordedById(accountId)
                || maintenanceRepository.existsByAssignedToId(accountId)
                || maintenanceHistoryRepository.existsByUpdatedById(accountId)
                || existsSql("SELECT COUNT(*) FROM staff_buildings WHERE account_id = ?", accountId)
                || existsSql("SELECT COUNT(*) FROM approval_requests WHERE requested_by = ? OR reviewed_by = ?", accountId, accountId)
                || existsSql("SELECT COUNT(*) FROM contract_requests WHERE requested_by = ? OR handled_by = ?", accountId, accountId);
    }

    private boolean existsSql(String sql, Object... args) {
        Integer count = jdbc.queryForObject(sql, Integer.class, args);
        return count != null && count > 0;
    }

    private Account load(Long id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy tài khoản"));
    }

    private AccountResponse toResponse(Account a, Student s) {
        return new AccountResponse(
                a.getId(), a.getUsername(), a.getFullName(), a.getRole(), a.getStatus(),
                s == null ? null : s.getId(),
                s == null ? null : s.getStudentCode(),
                s == null ? null : s.getFullName(),
                a.getCreatedAt(), a.getLastLoginAt());
    }
}

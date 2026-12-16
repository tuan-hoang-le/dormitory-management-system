package vn.edu.ktx.dms;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.edu.ktx.dms.NewFeaturesTest.json;

/** Quản trị tài khoản với 2000 tài khoản: phân trang, tìm kiếm, đặt lại mật khẩu, thao tác hàng loạt, thu hồi phiên. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
@Import(BusinessFlowTest.FixedClock.class)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:accountadmin;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1")
class AccountAdminTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired jakarta.persistence.EntityManager em;

    static final org.springframework.test.web.servlet.request.RequestPostProcessor ADMIN = NewFeaturesTest.ADMIN;

    private void seed(int n) {
        String hash = encoder.encode("abc12345");
        List<Object[]> rows = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            rows.add(new Object[]{String.format("load%04d", i), hash, "Tải Thử " + i, i % 10 == 0 ? "STAFF" : "STUDENT",
                    i % 7 == 0 ? "LOCKED" : "ACTIVE"});
        }
        jdbc.batchUpdate("INSERT INTO accounts (username, password_hash, full_name, role, status, created_at) VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP)", rows);
    }

    private String body(org.springframework.test.web.servlet.ResultActions r) throws Exception {
        return r.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void pagesThroughTwoThousandAccountsWithFiltersAndSearch() throws Exception {
        seed(2000);
        long all = jdbc.queryForObject("SELECT COUNT(*) FROM accounts", Long.class);
        long start = System.currentTimeMillis();
        mvc.perform(get("/api/accounts/page").param("offset", "0").param("limit", "40").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value((int) all))
                .andExpect(jsonPath("$.items", hasSize(40)))
                .andExpect(jsonPath("$.items[0].username").value("admin"));
        // Trang 3 (100/trang), phần tải ngầm thứ hai của trang
        mvc.perform(get("/api/accounts/page").param("offset", "260").param("limit", "20").with(ADMIN))
                .andExpect(jsonPath("$.items", hasSize(20)));
        // Giới hạn tối đa 200 dòng mỗi lần
        mvc.perform(get("/api/accounts/page").param("limit", "5000").with(ADMIN)).andExpect(jsonPath("$.items", hasSize(200)));
        // Lọc + đếm
        mvc.perform(get("/api/accounts/page").param("role", "STAFF").param("status", "LOCKED").with(ADMIN))
                .andExpect(jsonPath("$.items[*].role", everyItem(is("STAFF"))))
                .andExpect(jsonPath("$.items[*].status", everyItem(is("LOCKED"))))
                .andExpect(jsonPath("$.total").value(28));                 // bội của 70 trong 1..2000
        // Tìm kiếm theo tên đăng nhập, họ tên, mã SV; ký tự % không bị coi là đại diện
        mvc.perform(get("/api/accounts/page").param("q", "load199").with(ADMIN)).andExpect(jsonPath("$.total").value(10));
        mvc.perform(get("/api/accounts/page").param("q", "thử 1999").with(ADMIN)).andExpect(jsonPath("$.items[0].username").value("load1999"));
        mvc.perform(get("/api/accounts/page").param("q", "sv001").with(ADMIN)).andExpect(jsonPath("$.items[0].studentCode").value("SV001"));
        mvc.perform(get("/api/accounts/page").param("q", "%").with(ADMIN)).andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/api/accounts/page").param("sort", "newest").param("limit", "1").with(ADMIN)).andExpect(status().isOk());
        assertTrue(System.currentTimeMillis() - start < 5000, "Truy vấn phân trang phải nhanh");
        // Không phải quản trị viên thì không xem được
        mvc.perform(get("/api/accounts/page").with(NewFeaturesTest.STAFF)).andExpect(status().isForbidden());
        // Xuất CSV không chứa mật khẩu / bản băm
        String csv = body(mvc.perform(get("/api/accounts/export").param("role", "STAFF").with(ADMIN)).andExpect(status().isOk()));
        assertTrue(csv.contains("load0010"));
        assertFalse(csv.contains("$2a$"));
    }

    @Test
    void resetPasswordShowsNewPasswordOnceAndRevokesSessions() throws Exception {
        // sv001 đăng nhập thật (có phiên)
        MockHttpSession session = (MockHttpSession) mvc.perform(json(post("/api/auth/login"), "{\"username\":\"sv001\",\"password\":\"123456\"}"))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
        mvc.perform(get("/api/contracts").session(session)).andExpect(status().isOk());

        String c = body(mvc.perform(json(post("/api/accounts/4/reset-password"), "{}").with(ADMIN)).andExpect(status().isOk()));
        String pw = JsonPath.read(c, "$.password");
        em.flush();
        assertTrue(pw.matches("^(?=.*[A-Za-z])(?=.*\\d)[A-Za-z0-9]{10}$"), pw);
        assertTrue(encoder.matches(pw, jdbc.queryForObject("SELECT password_hash FROM accounts WHERE account_id = 4", String.class)));
        // Phiên cũ bị hủy, mật khẩu cũ hết tác dụng, mật khẩu mới đăng nhập được
        mvc.perform(get("/api/contracts").session(session)).andExpect(status().isUnauthorized());
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"sv001\",\"password\":\"123456\"}")).andExpect(status().isUnauthorized());
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"sv001\",\"password\":\"" + pw + "\"}")).andExpect(status().isOk());
        // Mật khẩu tự chọn phải đủ mạnh; không tự đặt lại cho chính mình
        mvc.perform(json(post("/api/accounts/4/reset-password"), "{\"password\":\"abcdefgh\"}").with(ADMIN)).andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/accounts/1/reset-password"), "{}").with(ADMIN)).andExpect(status().isBadRequest());
    }

    @Test
    void newStaffCanLogInFromTabThatRemembersAnotherAccount() throws Exception {
        mvc.perform(json(post("/api/accounts"),
                "{\"username\":\"nhanvienmoi\",\"password\":\"matkhau1\",\"fullName\":\"Nhân Viên Mới\",\"role\":\"STAFF\"}").with(ADMIN))
                .andExpect(status().isCreated());
        MockHttpSession otherTab = (MockHttpSession) mvc.perform(json(post("/api/auth/login"), "{\"username\":\"sv001\",\"password\":\"123456\"}"))
                .andExpect(status().isOk()).andReturn().getRequest().getSession(false);
        mvc.perform(get("/api/auth/me").header("X-Account-Id", "1").session(otherTab)).andExpect(status().isUnauthorized());
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"NhanVienMoi\",\"password\":\"matkhau1\"}")
                        .header("X-Account-Id", "1").session(otherTab))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("nhanvienmoi"))
                .andExpect(jsonPath("$.role").value("STAFF"));
    }

    @Test
    void usernameAllowsOnlyLowercaseLettersAndDigits() throws Exception {
        for (String bad : List.of("NhanVien", "nhan_vien", "nhan.vien", "nhan vien", "nhânviên", "nhanvien@1")) {
            mvc.perform(json(post("/api/accounts"),
                    "{\"username\":\"" + bad + "\",\"password\":\"matkhau1\",\"fullName\":\"Thử Tên\",\"role\":\"STAFF\"}").with(ADMIN))
                    .andExpect(status().isBadRequest());
            mvc.perform(json(post("/api/auth/register"),
                    "{\"studentCode\":\"SVTEN1\",\"fullName\":\"Thử Tên\",\"dateOfBirth\":\"2004-05-20\",\"gender\":\"Nữ\","
                            + "\"email\":\"thuten@student.edu.vn\",\"username\":\"" + bad + "\",\"password\":\"matkhau123\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message", containsString("Tên đăng nhập")));
        }
        mvc.perform(json(post("/api/students"), "{\"studentCode\":\"SV-TEN_01\",\"fullName\":\"Thử Tên\",\"gender\":\"Nam\",\"createAccount\":true}")
                        .with(NewFeaturesTest.STAFF))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("svten01"));
    }

    @Test
    void forgottenStudentPasswordReturnsToDefaultOnlyAfterAdminApproves() throws Exception {
        String hash = encoder.encode("matkhaucu1");
        jdbc.update("UPDATE accounts SET password_hash = ? WHERE username = 'sv001'", hash);
        String login = "{\"username\":\"sv001\",\"password\":\"123456\"}";
        for (int i = 0; i < 5; i++) mvc.perform(json(post("/api/auth/login"), login)).andExpect(status().isUnauthorized());

        mvc.perform(json(post("/api/auth/forgot-password"), "{\"studentCode\":\"sv001\"}")).andExpect(status().isOk());
        mvc.perform(json(post("/api/auth/forgot-password"), "{\"studentCode\":\"SV001\"}")).andExpect(status().isOk());
        mvc.perform(json(post("/api/auth/forgot-password"), "{\"studentCode\":\"KHONGCO\"}")).andExpect(status().isOk());
        mvc.perform(json(post("/api/auth/forgot-password"), "{\"studentCode\":\" \"}")).andExpect(status().isBadRequest());

        String list = body(mvc.perform(get("/api/approvals").param("status", "PENDING").with(ADMIN)).andExpect(status().isOk()));
        List<Integer> ids = JsonPath.read(list, "$[?(@.actionType=='PASSWORD_RESET')].id");
        assertEquals(1, ids.size(), list);
        String url = "/api/approvals/" + ids.get(0) + "/approve";
        mvc.perform(get("/api/approvals").with(NewFeaturesTest.STAFF))
                .andExpect(jsonPath("$[?(@.actionType=='PASSWORD_RESET')]", hasSize(0)));
        mvc.perform(post(url).with(NewFeaturesTest.STAFF)).andExpect(status().isForbidden());
        em.flush();
        assertEquals(hash, jdbc.queryForObject("SELECT password_hash FROM accounts WHERE username = 'sv001'", String.class));

        mvc.perform(post(url).with(ADMIN)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        em.flush();
        mvc.perform(json(post("/api/auth/login"), login)).andExpect(status().isOk());
        mvc.perform(post(url).with(ADMIN)).andExpect(status().isBadRequest());
    }

    @Test
    void bulkLockUnlockAndResetOverFilteredResults() throws Exception {
        seed(300);
        // Khóa toàn bộ kết quả tìm "load01" (load0100..load0199 → 100 tài khoản)
        mvc.perform(json(post("/api/accounts/bulk"), "{\"action\":\"LOCK\",\"allMatching\":true,\"q\":\"load01\"}").with(ADMIN))
                .andExpect(jsonPath("$.affected").value(100));
        em.flush();
        assertEquals(100L, jdbc.queryForObject("SELECT COUNT(*) FROM accounts WHERE username LIKE 'load01%' AND status = 'LOCKED'", Long.class));
        // Theo danh sách id; tài khoản của chính mình luôn bị bỏ qua
        List<Long> ids = jdbc.queryForList("SELECT account_id FROM accounts WHERE username LIKE 'load02%' ORDER BY account_id", Long.class);
        List<Long> withSelf = new ArrayList<>(ids);
        withSelf.add(1L);
        String r = body(mvc.perform(json(post("/api/accounts/bulk"),
                "{\"action\":\"RESET_PASSWORD\",\"ids\":" + withSelf + "}").with(ADMIN)).andExpect(status().isOk()));
        assertEquals(100, (int) JsonPath.read(r, "$.affected"));
        assertEquals(100, ((List<?>) JsonPath.read(r, "$.credentials")).size());
        assertEquals(1, ((List<?>) JsonPath.read(r, "$.skipped")).size());
        String first = JsonPath.read(r, "$.credentials[0].password");
        em.flush();
        assertTrue(encoder.matches(first, jdbc.queryForObject("SELECT password_hash FROM accounts WHERE account_id = ?", String.class, ids.get(0))));
        mvc.perform(json(post("/api/accounts/bulk"), "{\"action\":\"UNLOCK\",\"allMatching\":true,\"status\":\"LOCKED\",\"q\":\"load01\"}").with(ADMIN))
                .andExpect(jsonPath("$.affected").value(100));
        mvc.perform(json(post("/api/accounts/bulk"), "{\"action\":\"LOCK\",\"ids\":[]}").with(ADMIN)).andExpect(status().isBadRequest());
    }
}

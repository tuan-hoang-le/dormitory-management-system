package vn.edu.ktx.dms;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.ktx.dms.domain.AccountRole;
import vn.edu.ktx.dms.security.AccountPrincipal;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Đề xuất – duyệt, đăng ký tài khoản, chống dò mật khẩu, VietQR, trang tổng quan. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
@Import(BusinessFlowTest.FixedClock.class)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:newfeatures;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1")
class NewFeaturesTest {

    @Autowired
    MockMvc mvc;

    static final RequestPostProcessor ADMIN = as(1L, "admin", "Quản trị viên", AccountRole.ADMIN, null);
    static final RequestPostProcessor STAFF = as(2L, "staff", "Nguyễn Thị Lan", AccountRole.STAFF, null);
    static final RequestPostProcessor SV001 = as(4L, "sv001", "Nguyễn Văn An", AccountRole.STUDENT, 1L);

    static RequestPostProcessor as(Long id, String username, String name, AccountRole role, Long studentId) {
        return user(new AccountPrincipal(id, username, "x", name, role, true, studentId));
    }

    static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder b, String body) {
        return b.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    void staffProposesAndAdminApprovesContractTermination() throws Exception {
        // Kết thúc ngay mà sinh viên còn nợ: chặn ngay khi nhân viên gửi đề xuất
        mvc.perform(json(post("/api/approvals"),
                        "{\"actionType\":\"CONTRACT_TERMINATE\",\"targetId\":3,\"terminatedDate\":\"2026-12-06\",\"reason\":\"Ra trường\"}").with(STAFF))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("còn nợ")));
        mvc.perform(json(post("/api/invoices/6/payments"), "{\"amount\":780000,\"paymentMethod\":\"CASH\"}").with(STAFF))
                .andExpect(status().isOk());
        String created = mvc.perform(json(post("/api/approvals"),
                        "{\"actionType\":\"CONTRACT_TERMINATE\",\"targetId\":3,\"terminatedDate\":\"2026-12-06\",\"reason\":\"Ra trường\"}").with(STAFF))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.targetLabel", startsWith("HD2026-0003")))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String id = String.valueOf(JsonPath.<Integer>read(created, "$.id"));

        // Không gửi trùng đề xuất, nhân viên không tự duyệt
        mvc.perform(json(post("/api/approvals"),
                        "{\"actionType\":\"CONTRACT_TERMINATE\",\"targetId\":3,\"terminatedDate\":\"2026-12-06\",\"reason\":\"x\"}").with(STAFF))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/approvals/" + id + "/approve").with(STAFF)).andExpect(status().isForbidden());

        mvc.perform(json(post("/api/approvals/" + id + "/approve"), "{\"note\":\"Đồng ý\"}").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.reviewedByName").value("Quản trị viên"));
        mvc.perform(get("/api/contracts/3").with(ADMIN))
                .andExpect(jsonPath("$.contract.status").value("TERMINATED"));

        // Nhân viên chỉ thấy đề xuất của mình, quản trị viên thấy tất cả
        mvc.perform(get("/api/approvals").with(STAFF)).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/approvals").with(SV001)).andExpect(status().isForbidden());
    }

    @Test
    void adminRejectsInvoiceCancelProposal() throws Exception {
        String created = mvc.perform(json(post("/api/approvals"),
                        "{\"actionType\":\"INVOICE_CANCEL\",\"targetId\":6,\"reason\":\"Lập nhầm\"}").with(STAFF))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String id = String.valueOf(JsonPath.<Integer>read(created, "$.id"));
        mvc.perform(json(post("/api/approvals/" + id + "/reject"), "{\"note\":\"\"}").with(ADMIN))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/approvals/" + id + "/reject"), "{\"note\":\"Hóa đơn đúng\"}").with(ADMIN))
                .andExpect(jsonPath("$.status").value("REJECTED"));
        mvc.perform(get("/api/invoices/6").with(ADMIN))
                .andExpect(jsonPath("$.invoice.status").value("UNPAID"));
    }

    @Test
    void studentSignUpCreatesOrLinksProfileAndLogsIn() throws Exception {
        String base = "\"fullName\":\"Phạm Minh Dũng\",\"email\":\"dung@student.edu.vn\",\"username\":\"dungpm\",\"password\":\"matkhau123\"";
        // Hồ sơ SV004 đã có trong hệ thống: ngày sinh phải khớp
        mvc.perform(json(post("/api/auth/register"), "{\"studentCode\":\"SV004\",\"dateOfBirth\":\"2005-01-01\"," + base + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Ngày sinh không khớp")));
        mvc.perform(json(post("/api/auth/register"), "{\"studentCode\":\"SV004\",\"dateOfBirth\":\"2005-01-30\"," + base + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.studentId").value(4));
        // Mã SV đã có tài khoản
        mvc.perform(json(post("/api/auth/register"), "{\"studentCode\":\"SV001\",\"dateOfBirth\":\"2004-03-12\","
                        + base.replace("dungpm", "khac123") + "}"))
                .andExpect(status().isConflict());
        // Sinh viên mới hoàn toàn
        mvc.perform(json(post("/api/auth/register"), "{\"studentCode\":\"SV100\",\"dateOfBirth\":\"2006-02-02\",\"fullName\":\"Ngô Lan\","
                        + "\"email\":\"lan@student.edu.vn\",\"username\":\"lanngo\",\"password\":\"matkhau123\"}"))
                .andExpect(status().isCreated());
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"lanngo\",\"password\":\"matkhau123\"}"))
                .andExpect(status().isOk());
        // Mật khẩu yếu bị từ chối
        mvc.perform(json(post("/api/auth/register"), "{\"studentCode\":\"SV101\",\"dateOfBirth\":\"2006-02-02\",\"fullName\":\"A\","
                        + "\"email\":\"a@b.vn\",\"username\":\"yeuyeu\",\"password\":\"12345678\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void repeatedWrongPasswordsAreThrottled() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(json(post("/api/auth/login"), "{\"username\":\"sv002\",\"password\":\"sai-mat-khau\"}")
                            .with(r -> { r.setRemoteAddr("10.0.0." + 1); return r; }))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"sv002\",\"password\":\"123456\"}"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void invoiceHasVietQrForRemainingAmount() throws Exception {
        mvc.perform(get("/api/invoices/6/payment-qr").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(780000))
                .andExpect(jsonPath("$.transferContent").value(startsWith("KTX INV")))
                .andExpect(jsonPath("$.imageUrl", startsWith("https://img.vietqr.io/image/")))
                .andExpect(jsonPath("$.imageUrl", containsString("amount=780000")));
        mvc.perform(get("/api/invoices/6/payment-qr").with(SV001)).andExpect(status().isForbidden());
    }

    @Test
    void dashboardIsRoleAware() throws Exception {
        mvc.perform(get("/api/dashboard").with(SV001))
                .andExpect(jsonPath("$.roomCode").value("A101"))
                .andExpect(jsonPath("$.building").value("A"))
                .andExpect(jsonPath("$.currentContract.contractCode").value("HD2026-0001"));
        mvc.perform(get("/api/dashboard").with(STAFF))
                .andExpect(jsonPath("$.buildings", contains("A", "B")))
                .andExpect(jsonPath("$.rooms.totalRooms").value(4));
        mvc.perform(get("/api/dashboard").with(ADMIN))
                .andExpect(jsonPath("$.buildings").doesNotExist())
                .andExpect(jsonPath("$.rooms.totalRooms").value(5));
    }
}

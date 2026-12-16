package vn.edu.ktx.dms;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.ktx.dms.domain.AccountRole;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.edu.ktx.dms.NewFeaturesTest.as;
import static vn.edu.ktx.dms.NewFeaturesTest.json;

/** Phòng của sinh viên, yêu cầu gia hạn / chấm dứt hợp đồng qua 3 vai trò, xác nhận chuyển khoản VietQR. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
@Import(BusinessFlowTest.FixedClock.class)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:selfservice;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1")
class StudentSelfServiceTest {

    @Autowired
    MockMvc mvc;

    static final RequestPostProcessor ADMIN = NewFeaturesTest.ADMIN;
    static final RequestPostProcessor STAFF = NewFeaturesTest.STAFF;
    static final RequestPostProcessor SV001 = NewFeaturesTest.SV001;
    static final RequestPostProcessor SV002 = as(5L, "sv002", "Trần Thị Bình", AccountRole.STUDENT, 2L);
    static final RequestPostProcessor SV004 = as(99L, "sv004", "Phạm Minh Dũng", AccountRole.STUDENT, 4L);

    String body(org.springframework.test.web.servlet.ResultActions r) throws Exception {
        return r.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void studentSeesOnlyOwnRoomOrRoomsToRegister() throws Exception {
        mvc.perform(get("/api/rooms").with(SV001))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].roomCode").value("A101"));
        mvc.perform(get("/api/rooms/1").with(SV001)).andExpect(status().isOk());
        mvc.perform(get("/api/rooms/3").with(SV001)).andExpect(status().isForbidden());
        // Chưa có phòng: thấy các phòng đang nhận người, không thấy phòng bảo trì
        mvc.perform(get("/api/rooms").with(SV004))
                .andExpect(jsonPath("$[*].roomCode", not(hasItem("B202"))))
                .andExpect(jsonPath("$", hasSize(greaterThan(1))));
        mvc.perform(get("/api/rooms").with(ADMIN)).andExpect(jsonPath("$", hasSize(5)));
    }

    @Test
    void extendRequestFlowsFromStudentToStaff() throws Exception {
        String endDate = JsonPath.read(body(mvc.perform(get("/api/contracts/1").with(SV001))), "$.contract.endDate");
        String newEnd = LocalDate.parse(endDate).plusMonths(6).toString();

        String created = body(mvc.perform(json(post("/api/contract-requests/contract/1"),
                "{\"type\":\"EXTEND\",\"requestedDate\":\"" + newEnd + "\",\"reason\":\"Ở thêm học kỳ sau\"}").with(SV001))
                .andExpect(status().isCreated()));
        int id = JsonPath.read(created, "$.id");
        // Không gửi trùng, không gửi cho hợp đồng người khác
        mvc.perform(json(post("/api/contract-requests/contract/1"), "{\"type\":\"TERMINATE\",\"reason\":\"x\"}").with(SV001))
                .andExpect(status().isConflict());
        mvc.perform(json(post("/api/contract-requests/contract/1"), "{\"type\":\"TERMINATE\",\"reason\":\"x\"}").with(SV002))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/notifications").with(STAFF))
                .andExpect(jsonPath("$.items[0].type").value("CONTRACT_REQUEST_NEW"))
                .andExpect(jsonPath("$.items[0].link").value("contracts.html?request=" + id));

        mvc.perform(json(post("/api/contract-requests/" + id + "/approve"), "{}").with(STAFF))
                .andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(get("/api/contracts/1").with(SV001)).andExpect(jsonPath("$.contract.endDate").value(newEnd));
        mvc.perform(get("/api/notifications").with(SV001))
                .andExpect(jsonPath("$.items[*].type", hasItem("CONTRACT_REQUEST_APPROVED")));
    }

    @Test
    void terminateRequestGoesStudentToStaffToAdmin() throws Exception {
        int id = JsonPath.read(body(mvc.perform(json(post("/api/contract-requests/contract/1"),
                "{\"type\":\"TERMINATE\",\"reason\":\"Chuyển ra ngoài ở\"}").with(SV001))), "$.id");
        // Nhân viên chấp nhận → tự tạo đề xuất cho quản trị viên
        String forwarded = body(mvc.perform(json(post("/api/contract-requests/" + id + "/approve"), "{\"date\":\"2026-12-20\"}").with(STAFF))
                .andExpect(jsonPath("$.status").value("FORWARDED")));
        int approvalId = JsonPath.read(forwarded, "$.approvalId");
        mvc.perform(get("/api/notifications").with(ADMIN))
                .andExpect(jsonPath("$.items[0].type").value("APPROVAL_NEW"));
        mvc.perform(get("/api/notifications").with(SV001))
                .andExpect(jsonPath("$.items[0].type").value("CONTRACT_REQUEST_FORWARDED"));

        // Quản trị viên từ chối đề xuất → yêu cầu của sinh viên cũng bị từ chối, sinh viên được báo
        mvc.perform(json(post("/api/approvals/" + approvalId + "/reject"), "{\"note\":\"Chưa đến cuối kỳ\"}").with(ADMIN))
                .andExpect(status().isOk());
        mvc.perform(get("/api/contract-requests").with(SV001))
                .andExpect(jsonPath("$[0].status").value("REJECTED"))
                .andExpect(jsonPath("$[0].handleNote").value("Chưa đến cuối kỳ"));
        mvc.perform(get("/api/notifications").with(SV001))
                .andExpect(jsonPath("$.items[0].type").value("CONTRACT_REQUEST_REJECTED"));
    }

    @Test
    void staffInboxCollectsStudentRequestsUntilHandled() throws Exception {
        int requestId = JsonPath.read(body(mvc.perform(json(post("/api/contract-requests/contract/1"),
                "{\"type\":\"TERMINATE\",\"requestedDate\":\"2026-12-25\",\"reason\":\"Chuyển ra ngoài ở\"}").with(SV001))), "$.id");
        List<Map<String, Object>> invoices = JsonPath.read(body(mvc.perform(get("/api/invoices").with(SV001))), "$[?(@.remainingAmount > 0)]");
        int invoiceId = (Integer) invoices.get(0).get("id");
        mvc.perform(post("/api/invoices/" + invoiceId + "/claim-transfer").with(SV001)).andExpect(status().isOk());

        String inbox = "/api/approvals/student-requests";
        mvc.perform(get(inbox).with(SV001)).andExpect(status().isForbidden());
        mvc.perform(get(inbox).with(ADMIN)).andExpect(jsonPath("$[?(@.category=='CONTRACT')].id", hasItem(requestId)));
        mvc.perform(get(inbox).with(STAFF))
                .andExpect(jsonPath("$[?(@.category=='CONTRACT')].id", hasItem(requestId)))
                .andExpect(jsonPath("$[?(@.category=='PAYMENT')].id", hasItem(invoiceId)));

        mvc.perform(json(post("/api/contract-requests/" + requestId + "/approve"), "{}").with(ADMIN)).andExpect(status().isForbidden());
        String rejectUrl = "/api/invoices/" + invoiceId + "/reject-transfer";
        mvc.perform(json(post(rejectUrl), "{\"note\":\"Chưa thấy tiền\"}").with(SV001)).andExpect(status().isForbidden());
        mvc.perform(json(post(rejectUrl), "{\"note\":\"\"}").with(STAFF)).andExpect(status().isBadRequest());
        mvc.perform(json(post(rejectUrl), "{\"note\":\"Chưa thấy tiền\"}").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoice.transferClaimedAt", nullValue()));
        mvc.perform(get("/api/notifications").with(SV001)).andExpect(jsonPath("$.items[0].type").value("PAYMENT_CLAIM_REJECTED"));
        mvc.perform(json(post(rejectUrl), "{\"note\":\"Lặp lại\"}").with(STAFF)).andExpect(status().isBadRequest());

        String forwarded = body(mvc.perform(json(post("/api/contract-requests/" + requestId + "/approve"), "{}").with(STAFF)));
        mvc.perform(get(inbox).with(STAFF))
                .andExpect(jsonPath("$[?(@.category=='CONTRACT')]", hasSize(0)))
                .andExpect(jsonPath("$[?(@.category=='PAYMENT')]", hasSize(0)));
        mvc.perform(get("/api/approvals").with(ADMIN))
                .andExpect(jsonPath("$[?(@.id==" + JsonPath.<Integer>read(forwarded, "$.approvalId") + ")].terminatedDate", hasItem("2026-12-25")));
    }

    @Test
    void studentClaimsQrTransferAndStaffConfirms() throws Exception {
        List<Map<String, Object>> invoices = JsonPath.read(body(mvc.perform(get("/api/invoices").with(SV001))), "$[?(@.remainingAmount > 0)]");
        int invoiceId = (Integer) invoices.get(0).get("id");

        mvc.perform(post("/api/invoices/" + invoiceId + "/claim-transfer").with(SV002)).andExpect(status().isForbidden());
        mvc.perform(post("/api/invoices/" + invoiceId + "/confirm-transfer").with(SV001)).andExpect(status().isForbidden());
        mvc.perform(post("/api/invoices/" + invoiceId + "/claim-transfer").with(SV001))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoice.transferClaimedAt", notNullValue()))
                .andExpect(jsonPath("$.invoice.status", not("PAID")));
        mvc.perform(get("/api/notifications").with(STAFF))
                .andExpect(jsonPath("$.items[0].type").value("PAYMENT_CLAIMED"))
                .andExpect(jsonPath("$.items[0].link").value("payments.html?id=" + invoiceId));

        mvc.perform(post("/api/invoices/" + invoiceId + "/confirm-transfer").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoice.status").value("PAID"))
                .andExpect(jsonPath("$.invoice.remainingAmount").value(0))
                .andExpect(jsonPath("$.invoice.transferClaimedAt", nullValue()));
        mvc.perform(get("/api/notifications").with(SV001))
                .andExpect(jsonPath("$.items[0].type").value("PAYMENT_RECORDED"));
    }
}

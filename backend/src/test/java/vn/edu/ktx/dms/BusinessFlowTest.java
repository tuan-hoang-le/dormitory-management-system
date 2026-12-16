package vn.edu.ktx.dms;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.ktx.dms.domain.AccountRole;
import vn.edu.ktx.dms.security.AccountPrincipal;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
class BusinessFlowTest {

    /** Nhân viên gửi đề xuất, trả về mã đề xuất để quản trị viên duyệt. */
    long propose(String body) throws Exception {
        String res = mvc.perform(json(post("/api/approvals"), body).with(STAFF)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        return ((Number) com.jayway.jsonpath.JsonPath.read(res, "$.id")).longValue();
    }

    @TestConfiguration
    public static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
            return Clock.fixed(ZonedDateTime.of(2026, 12, 6, 10, 0, 0, 0, zone).toInstant(), zone);
        }
    }

    @Autowired
    MockMvc mvc;

    static final RequestPostProcessor ADMIN = as(1L, "admin", "Quản trị viên", AccountRole.ADMIN, null);
    static final RequestPostProcessor STAFF = as(2L, "staff", "Nguyễn Thị Lan", AccountRole.STAFF, null);
    static final RequestPostProcessor TECH = as(3L, "kythuat", "Trần Văn Kỹ", AccountRole.STAFF, null);
    static final RequestPostProcessor SV001 = as(4L, "sv001", "Nguyễn Văn An", AccountRole.STUDENT, 1L);

    static RequestPostProcessor as(Long id, String username, String name, AccountRole role, Long studentId) {
        return user(new AccountPrincipal(id, username, "x", name, role, true, studentId));
    }

    static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder b, String body) {
        return b.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    void loginWithDemoAccountAndRejectWrongPassword() throws Exception {
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"sv001\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.studentId").value(1));
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"sv001\",\"password\":\"sai\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/contracts")).andExpect(status().isUnauthorized());
    }

    @Test
    void contractRulesAreEnforced() throws Exception {
        mvc.perform(get("/api/contracts").param("expiring", "true").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].contractCode", contains("HD2026-0003")))
                .andExpect(jsonPath("$[0].daysRemaining").value(25));

        mvc.perform(json(post("/api/contracts"), "{\"studentId\":4,\"startDate\":\"2026-12-10\",\"endDate\":\"2027-06-30\",\"monthlyFee\":600000}").with(STAFF))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("chưa được phân phòng")));

        mvc.perform(json(post("/api/contracts"), "{\"studentId\":1,\"startDate\":\"2027-01-01\",\"endDate\":\"2027-12-31\",\"monthlyFee\":600000}").with(STAFF))
                .andExpect(status().isConflict());

        mvc.perform(json(post("/api/contracts"), "{\"studentId\":1,\"startDate\":\"2027-07-01\",\"endDate\":\"2027-06-30\",\"monthlyFee\":600000}").with(STAFF))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/contracts/5/sign").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.signedAt", notNullValue()));

        mvc.perform(json(post("/api/contracts/3/extend"), "{\"newEndDate\":\"2027-06-30\",\"note\":\"Gia hạn\"}").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.endDate").value("2027-06-30"));
        mvc.perform(get("/api/contracts/3").with(STAFF))
                .andExpect(jsonPath("$.history[-1].action").value("EXTEND"))
                .andExpect(jsonPath("$.history[-1].oldValue").value("2026-12-31"));

        // Quản trị viên không tự thao tác nghiệp vụ: kết thúc / hủy đi qua đề xuất của nhân viên
        mvc.perform(json(post("/api/contracts/3/terminate"), "{\"terminatedDate\":\"2026-12-06\",\"reason\":\"Ra trường\"}").with(ADMIN))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/contracts/3/terminate"), "{\"terminatedDate\":\"2026-12-06\",\"reason\":\"Ra trường\"}").with(STAFF))
                .andExpect(status().isForbidden());
        // Còn nợ thì không đề xuất kết thúc ngay được
        mvc.perform(json(post("/api/approvals"), "{\"actionType\":\"CONTRACT_TERMINATE\",\"targetId\":3,\"terminatedDate\":\"2026-12-06\",\"reason\":\"Ra trường\"}").with(STAFF))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("còn nợ")));

        long cancel = propose("{\"actionType\":\"CONTRACT_CANCEL\",\"targetId\":5,\"reason\":\"Không ký\"}");
        mvc.perform(post("/api/approvals/" + cancel + "/approve").with(ADMIN)).andExpect(status().isOk());
        mvc.perform(get("/api/contracts/5").with(ADMIN)).andExpect(jsonPath("$.contract.status").value("CANCELLED"));
    }

    @Test
    void terminatingPaidContractEndsAssignmentAndUpdatesRoom() throws Exception {
        mvc.perform(json(post("/api/invoices/6/payments"), "{\"amount\":780000,\"paymentMethod\":\"CASH\"}").with(STAFF))
                .andExpect(jsonPath("$.invoice.status").value("PAID"));
        long id = propose("{\"actionType\":\"CONTRACT_TERMINATE\",\"targetId\":3,\"terminatedDate\":\"2026-12-06\",\"reason\":\"Ra trường\"}");
        mvc.perform(post("/api/approvals/" + id + "/approve").with(ADMIN)).andExpect(status().isOk());
        mvc.perform(get("/api/contracts/3").with(ADMIN)).andExpect(jsonPath("$.contract.status").value("TERMINATED"));
        mvc.perform(get("/api/reports/available-rooms").with(STAFF))
                .andExpect(jsonPath("$[?(@.roomCode=='A101')].occupied", contains(1)));
    }

    @Test
    void studentOnlySeesOwnData() throws Exception {
        mvc.perform(get("/api/contracts").with(SV001))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].roomCode").value("A101"));
        mvc.perform(get("/api/contracts/2").with(SV001)).andExpect(status().isForbidden());
        mvc.perform(get("/api/invoices/5").with(SV001)).andExpect(status().isForbidden());
        mvc.perform(json(post("/api/contracts"), "{}").with(SV001)).andExpect(status().isForbidden());
        mvc.perform(get("/api/reports/finance").with(SV001)).andExpect(status().isForbidden());
        mvc.perform(get("/api/invoices").with(SV001))
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void billingFlow() throws Exception {
        mvc.perform(json(post("/api/invoices/generate"), "{\"billingPeriod\":\"2026-11\"}").with(STAFF))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.created").value(0))
                .andExpect(jsonPath("$.skipped", hasSize(3)));

        mvc.perform(json(post("/api/utility-readings"), "{\"roomId\":1,\"utilityType\":\"ELECTRICITY\",\"billingPeriod\":\"2026-12\",\"currentIndex\":1250,\"unitPrice\":2000}").with(STAFF))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/utility-readings"), "{\"roomId\":1,\"utilityType\":\"ELECTRICITY\",\"billingPeriod\":\"2026-12\",\"currentIndex\":1400,\"unitPrice\":2000}").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.previousIndex").value(1300))
                .andExpect(jsonPath("$.totalAmount").value(200000));

        mvc.perform(json(post("/api/invoices/generate"), "{\"billingPeriod\":\"2026-12\"}").with(STAFF))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.created").value(3))
                .andExpect(jsonPath("$.warnings", hasItem(containsString("A101 chưa có chỉ số nước"))))
                .andExpect(jsonPath("$.invoices[?(@.studentCode=='SV001')].totalAmount", contains(700000.0)));

        mvc.perform(json(post("/api/invoices/4/payments"), "{\"amount\":500000,\"paymentMethod\":\"CASH\"}").with(STAFF))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("vượt quá")));
        mvc.perform(json(post("/api/invoices/4/payments"), "{\"amount\":100000,\"paymentMethod\":\"BANK_TRANSFER\",\"transactionCode\":\"FT26120300456\"}").with(STAFF))
                .andExpect(status().isConflict());
        mvc.perform(json(post("/api/invoices/4/payments"), "{\"amount\":380000,\"paymentMethod\":\"CASH\"}").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoice.status").value("PAID"))
                .andExpect(jsonPath("$.invoice.remainingAmount").value(0));

        mvc.perform(get("/api/invoices").param("overdue", "true").with(STAFF))
                .andExpect(jsonPath("$[*].invoiceCode", contains("INV202611-0003")));

        mvc.perform(json(post("/api/invoices/6/items"), "{\"description\":\"Phí gửi xe\",\"amount\":50000}").with(STAFF))
                .andExpect(jsonPath("$.invoice.totalAmount").value(830000));
        mvc.perform(json(post("/api/approvals"), "{\"actionType\":\"INVOICE_CANCEL\",\"targetId\":5,\"reason\":\"x\"}").with(STAFF))
                .andExpect(status().isBadRequest());
    }

    @Test
    void maintenanceFlow() throws Exception {
        String created = mvc.perform(json(post("/api/maintenance-requests"),
                        "{\"title\":\"Ổ cắm bị cháy\",\"category\":\"ELECTRICAL\",\"description\":\"Ổ cắm cạnh giường bị cháy đen\"}").with(SV001))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roomCode").value("A101"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String id = String.valueOf(JsonPath.<Integer>read(created, "$.id"));

        mvc.perform(json(post("/api/maintenance-requests"), "{\"title\":\"\",\"category\":\"OTHER\",\"description\":\"x\"}").with(SV001))
                .andExpect(status().isBadRequest());

        mvc.perform(json(post("/api/maintenance-requests/" + id + "/accept"), "{\"priority\":\"HIGH\",\"assignedTo\":3}").with(ADMIN))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.assignedToName").value("Trần Văn Kỹ"));
        mvc.perform(json(post("/api/maintenance-requests/" + id + "/progress"), "{\"note\":\"Đang xem\"}").with(STAFF))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/maintenance-requests/" + id + "/cancel").with(SV001))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/maintenance-requests/" + id + "/resolve"), "{\"resolutionNote\":\"Đã thay ổ cắm mới\"}").with(TECH))
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedAt", notNullValue()));
        mvc.perform(get("/api/maintenance-requests/" + id).with(SV001))
                .andExpect(jsonPath("$.history", hasSize(3)));

        mvc.perform(json(post("/api/maintenance-requests/3/reject"), "{\"reason\":\"Không rõ\"}").with(ADMIN))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/maintenance-requests/3/reject"), "{\"reason\":\"\"}").with(TECH))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/maintenance-requests/3/cancel").with(SV001))
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(get("/api/maintenance-requests/2").with(SV001)).andExpect(status().isForbidden());
    }

    @Test
    void reportsMatchSeedData() throws Exception {
        mvc.perform(get("/api/reports/students").with(TECH))
                .andExpect(jsonPath("$.total").value(6))
                .andExpect(jsonPath("$.residing").value(4))
                .andExpect(jsonPath("$.unassigned").value(1))
                .andExpect(jsonPath("$.ended").value(1));
        mvc.perform(get("/api/reports/rooms").with(TECH))
                .andExpect(jsonPath("$.totalRooms").value(5))
                .andExpect(jsonPath("$.maintenanceRooms").value(1))
                .andExpect(jsonPath("$.availableCapacity").value(16))
                .andExpect(jsonPath("$.occupiedBeds").value(4))
                .andExpect(jsonPath("$.utilizationRate").value(25.0));
        mvc.perform(get("/api/reports/available-rooms").with(TECH))
                .andExpect(jsonPath("$[*].roomCode", contains("A101", "A102", "B201", "C301")));
        mvc.perform(get("/api/reports/finance").param("from", "2026-10").param("to", "2026-11").with(ADMIN))
                .andExpect(jsonPath("$.totalInvoiced").value(4480000))
                .andExpect(jsonPath("$.paidOnInvoices").value(3320000))
                .andExpect(jsonPath("$.outstanding").value(1160000))
                .andExpect(jsonPath("$.overdueAmount").value(780000))
                .andExpect(jsonPath("$.debtors", hasSize(2)));
    }

    @Test
    void cancelledInvoiceCanBeReissued() throws Exception {
        long id = propose("{\"actionType\":\"INVOICE_CANCEL\",\"targetId\":6,\"reason\":\"Lập nhầm\"}");
        mvc.perform(post("/api/approvals/" + id + "/approve").with(ADMIN)).andExpect(status().isOk());
        mvc.perform(get("/api/invoices/6").with(ADMIN)).andExpect(jsonPath("$.invoice.status").value("CANCELLED"));
        mvc.perform(json(post("/api/invoices/generate"), "{\"billingPeriod\":\"2026-11\"}").with(STAFF))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.created").value(1))
                .andExpect(jsonPath("$.invoices[0].studentCode").value("SV003"))
                .andExpect(jsonPath("$.invoices[0].totalAmount").value(760000));
        mvc.perform(json(post("/api/invoices/generate"), "{\"billingPeriod\":\"2026-11\"}").with(STAFF))
                .andExpect(jsonPath("$.created").value(0));
    }

    @Test
    void utilityReadingsCannotBreakBilledOrLaterPeriods() throws Exception {
        mvc.perform(json(post("/api/utility-readings"), "{\"roomId\":1,\"utilityType\":\"ELECTRICITY\",\"billingPeriod\":\"2026-10\",\"currentIndex\":1250,\"unitPrice\":2000}").with(STAFF))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("kỳ sau")));
        mvc.perform(json(post("/api/utility-readings"), "{\"roomId\":1,\"utilityType\":\"ELECTRICITY\",\"billingPeriod\":\"2026-11\",\"currentIndex\":1350,\"unitPrice\":2000}").with(STAFF))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("đã được lập hóa đơn")));
    }

    @Test
    void bankTransferRequiresTransactionCode() throws Exception {
        mvc.perform(json(post("/api/invoices/6/payments"), "{\"amount\":100000,\"paymentMethod\":\"BANK_TRANSFER\"}").with(STAFF))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("mã giao dịch")));
    }

    @Test
    void maintenanceImageMustBeHttpLink() throws Exception {
        mvc.perform(json(post("/api/maintenance-requests"),
                        "{\"title\":\"Hỏng đèn\",\"category\":\"ELECTRICAL\",\"description\":\"Đèn không sáng\",\"imageUrl\":\"javascript:alert(1)\"}").with(SV001))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/maintenance-requests"),
                        "{\"title\":\"Hỏng đèn\",\"category\":\"ELECTRICAL\",\"description\":\"Đèn không sáng\",\"imageUrl\":\"https://example.com/a.jpg\"}").with(SV001))
                .andExpect(status().isCreated());
    }

    @Test
    void invoiceSearchByContractCode() throws Exception {
        mvc.perform(get("/api/invoices").param("q", "HD2026-0003").with(STAFF))
                .andExpect(jsonPath("$[*].studentCode", everyItem(is("SV003"))))
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void staffCannotPerformAdminOnlyActions() throws Exception {
        // Hợp đồng: kết thúc sớm, hủy bản nháp, sửa tiền phòng hợp đồng đang hiệu lực
        mvc.perform(json(post("/api/contracts/3/terminate"), "{\"terminatedDate\":\"2026-12-06\",\"reason\":\"x\"}").with(STAFF))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/contracts/5/cancel"), "{\"reason\":\"x\"}").with(STAFF))
                .andExpect(status().isForbidden());
        mvc.perform(json(put("/api/contracts/3"), "{\"monthlyFee\":700000}").with(STAFF))
                .andExpect(status().isForbidden());
        mvc.perform(json(put("/api/contracts/3"), "{\"monthlyFee\":700000}").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthlyFee").value(700000));

        // Thu phí: hủy hóa đơn, xóa khoản phí, sửa chỉ số đã nhập
        mvc.perform(post("/api/invoices/6/cancel").with(STAFF)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/invoices/6/items/1").with(STAFF)).andExpect(status().isForbidden());
        String reading = "{\"roomId\":1,\"utilityType\":\"ELECTRICITY\",\"billingPeriod\":\"2026-12\",\"currentIndex\":1400,\"unitPrice\":2000}";
        mvc.perform(json(post("/api/utility-readings"), reading).with(STAFF)).andExpect(status().isOk());
        mvc.perform(json(post("/api/utility-readings"), reading).with(STAFF))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("quản trị viên")));
        mvc.perform(json(post("/api/utility-readings"), reading).with(ADMIN)).andExpect(status().isOk());

        // Sự cố: nhân viên chỉ tự nhận việc, không phân công/đổi người
        mvc.perform(json(post("/api/maintenance-requests/3/accept"), "{\"priority\":\"LOW\",\"assignedTo\":3}").with(STAFF))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/maintenance-requests/3/accept"), "{\"priority\":\"LOW\"}").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedToName").value("Nguyễn Thị Lan"));
        mvc.perform(json(post("/api/maintenance-requests/3/reassign"), "{\"assignedTo\":3}").with(STAFF))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/maintenance-requests/3/reassign"), "{\"assignedTo\":3}").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedToName").value("Trần Văn Kỹ"));

        // Báo cáo: staff xem được báo cáo vận hành, không xem báo cáo tài chính
        mvc.perform(get("/api/reports/rooms").with(STAFF)).andExpect(status().isOk());
        mvc.perform(get("/api/reports/finance").with(STAFF)).andExpect(status().isForbidden());
    }

    @Test
    void tabShowingAnotherAccountIsRejected() throws Exception {
        mvc.perform(get("/api/contracts").header("X-Account-Id", "4").with(ADMIN))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", containsString("tài khoản khác")));
        mvc.perform(get("/api/contracts").header("X-Account-Id", "1").with(ADMIN))
                .andExpect(status().isOk());
    }

    @Test
    void staffOnlyWorksInAssignedBuildings() throws Exception {
        // "staff" phụ trách tòa A, B: không thấy và không thao tác được tòa C
        mvc.perform(get("/api/rooms").with(STAFF))
                .andExpect(jsonPath("$[*].building", everyItem(org.hamcrest.Matchers.oneOf("A", "B"))))
                .andExpect(jsonPath("$", hasSize(4)));
        mvc.perform(get("/api/rooms/5").with(STAFF))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("ngoài khu bạn phụ trách")));
        mvc.perform(json(post("/api/rooms"), "{\"roomCode\":\"C302\",\"capacity\":2}").with(STAFF))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/rooms"), "{\"roomCode\":\"A103\",\"capacity\":2}").with(STAFF))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.building").value("A"));
        mvc.perform(get("/api/lookups/rooms").with(STAFF))
                .andExpect(jsonPath("$[*].roomCode", not(hasItem("C301"))));
        // Quản trị viên và nhân viên chưa được giao tòa thì thấy tất cả
        // (5 phòng mẫu + A103 vừa tạo)
        mvc.perform(get("/api/rooms").with(ADMIN)).andExpect(jsonPath("$", hasSize(6)));
        mvc.perform(get("/api/rooms").with(TECH)).andExpect(jsonPath("$", hasSize(6)));
    }

    @Test
    void otherFeeAppliesOnlyToChosenStudentsOnce() throws Exception {
        mvc.perform(json(post("/api/invoices/generate"), "{\"billingPeriod\":\"2026-12\"}").with(TECH)).andExpect(status().isCreated());
        mvc.perform(get("/api/fees/candidates").param("billingPeriod", "2026-12").with(SV001)).andExpect(status().isForbidden());
        mvc.perform(get("/api/fees/candidates").param("billingPeriod", "2026-12").with(TECH))
                .andExpect(jsonPath("$[?(@.studentCode=='SV001' && @.roomCode=='A101' && @.state=='OK')]").isNotEmpty());
        mvc.perform(get("/api/fees/candidates").param("billingPeriod", "2026-10").with(TECH))
                .andExpect(jsonPath("$[?(@.studentCode=='SV001' && @.state=='LOCKED')]").isNotEmpty());

        String fee = "{\"billingPeriod\":\"2026-12\",\"description\":\"Phí vệ sinh\",\"amount\":20000,\"studentIds\":";
        mvc.perform(json(post("/api/fees/other"), fee + "[]}").with(TECH)).andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/fees/other"), fee + "[1,2,2]}").with(TECH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(2))
                .andExpect(jsonPath("$.skipped.length()").value(0));
        mvc.perform(json(post("/api/fees/other"), fee + "[1,3]}").with(TECH))
                .andExpect(jsonPath("$.applied").value(1))
                .andExpect(jsonPath("$.skipped.length()").value(1));
        mvc.perform(json(post("/api/fees/other"), fee.replace("2026-12", "2026-10") + "[1]}").with(TECH))
                .andExpect(jsonPath("$.applied").value(0));
    }
}

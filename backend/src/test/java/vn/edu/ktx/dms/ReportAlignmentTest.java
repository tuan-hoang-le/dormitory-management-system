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

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.edu.ktx.dms.NewFeaturesTest.as;
import static vn.edu.ktx.dms.NewFeaturesTest.json;

/** Chức năng theo báo cáo phân tích thiết kế: vi phạm, thiết bị, hồ sơ + diện ưu tiên, giá phòng; QTV giám sát. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
@Import(BusinessFlowTest.FixedClock.class)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:reportalign;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1")
class ReportAlignmentTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired
    vn.edu.ktx.dms.contract.ContractService contractService;

    static final RequestPostProcessor ADMIN = NewFeaturesTest.ADMIN;
    static final RequestPostProcessor STAFF = NewFeaturesTest.STAFF;   // tòa A, B
    static final RequestPostProcessor SV001 = NewFeaturesTest.SV001;   // ở A101
    static final RequestPostProcessor SV004 = as(98L, "sv004", "Phạm Minh Dũng", AccountRole.STUDENT, 4L);
    static final RequestPostProcessor SV006 = as(97L, "sv006", "Đỗ Minh Khôi", AccountRole.STUDENT, 6L);

    @Test
    void adminSupervisesButDoesNotOperate() throws Exception {
        mvc.perform(json(post("/api/students"), "{\"studentCode\":\"SV900\",\"fullName\":\"A B\"}").with(ADMIN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("giám sát")));
        mvc.perform(json(post("/api/violations"), "{\"studentId\":1,\"violationDate\":\"2026-12-01\",\"ruleViolated\":\"x\"}").with(ADMIN))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/students").with(ADMIN)).andExpect(status().isOk());
        // Giao việc là việc giám sát: được phép, nhưng phải chọn nhân viên
        mvc.perform(json(post("/api/maintenance-requests/3/accept"), "{\"priority\":\"LOW\"}").with(ADMIN))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/maintenance-requests/3/accept"), "{\"priority\":\"LOW\",\"assignedTo\":1}").with(ADMIN))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/maintenance-requests/3/accept"), "{\"priority\":\"LOW\",\"assignedTo\":2}").with(ADMIN))
                .andExpect(jsonPath("$.assignedToName").value("Nguyễn Thị Lan"));
    }

    @Test
    void violationsAreRecordedByStaffAndLookedUpByStudent() throws Exception {
        String created = mvc.perform(json(post("/api/violations"),
                        "{\"studentId\":1,\"violationDate\":\"2026-12-01\",\"ruleViolated\":\"Gây mất trật tự\",\"penalty\":\"Nhắc nhở\"}").with(STAFF))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.violationCode", startsWith("VP261201-")))
                .andExpect(jsonPath("$.roomCode").value("A101"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        int id = JsonPath.read(created, "$.id");
        mvc.perform(json(post("/api/violations"), "{\"studentId\":1,\"violationDate\":\"2026-12-01\",\"ruleViolated\":\"x\"}").with(SV001))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/violations").with(SV001))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].ruleViolated").value("Gây mất trật tự"));
        mvc.perform(get("/api/notifications").with(SV001))
                .andExpect(jsonPath("$.items[0].type").value("VIOLATION_NEW"))
                .andExpect(jsonPath("$.items[0].link").value("violations.html?id=" + id));
        mvc.perform(json(post("/api/violations/" + id + "/resolve"), "{\"note\":\"Đã cam kết\"}").with(STAFF))
                .andExpect(jsonPath("$.status").value("RESOLVED"));
        mvc.perform(delete("/api/violations/" + id).with(STAFF)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/violations").with(ADMIN)).andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    void equipmentFollowsRoomsAndScopes() throws Exception {
        mvc.perform(get("/api/equipment").with(SV001))
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].roomCode", everyItem(is("A101"))));
        mvc.perform(get("/api/equipment").with(SV004)).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(json(post("/api/equipment"), "{\"name\":\"Bàn học\",\"roomId\":1,\"quantity\":4,\"unitValue\":500000}").with(STAFF))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalValue").value(2000000))
                .andExpect(jsonPath("$.status").value("GOOD"));
        mvc.perform(json(post("/api/equipment"), "{\"name\":\"Bàn học\",\"roomId\":5,\"quantity\":1}").with(STAFF))
                .andExpect(status().isForbidden());
        mvc.perform(json(post("/api/equipment"), "{\"name\":\"Bàn học\",\"roomId\":1,\"quantity\":1}").with(ADMIN))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/equipment").param("status", "BROKEN").with(ADMIN))
                .andExpect(jsonPath("$[*].equipmentCode", contains("TB-B201-02")));
    }

    @Test
    void roomPricesAreConfiguredByAdmin() throws Exception {
        mvc.perform(get("/api/rooms/1").with(SV001)).andExpect(jsonPath("$.room.monthlyPrice").value(600000));
        String body = "{\"roomType\":\"Tiêu chuẩn 4 người\",\"monthlyPrice\":650000}";
        mvc.perform(json(put("/api/room-types"), body).with(STAFF)).andExpect(status().isForbidden());
        mvc.perform(json(put("/api/room-types"), body).with(ADMIN)).andExpect(jsonPath("$.monthlyPrice").value(650000));
        mvc.perform(get("/api/rooms/1").with(SV001)).andExpect(jsonPath("$.room.monthlyPrice").value(650000));
        mvc.perform(get("/api/room-types").with(SV001)).andExpect(jsonPath("$[?(@.roomType=='Phòng đôi')].monthlyPrice", contains(900000.0)));
    }

    @Test
    void profileAndPriorityOrderTheRegistrationQueue() throws Exception {
        mvc.perform(json(put("/api/students/me"), "{\"email\":\"khoi@student.edu.vn\",\"hometown\":\"Bắc Ninh\",\"idNumber\":\"027203001111\"}").with(SV006))
                .andExpect(jsonPath("$.hometown").value("Bắc Ninh"));
        mvc.perform(json(put("/api/students/me"), "{\"idNumber\":\"123\"}").with(SV006)).andExpect(status().isBadRequest());
        Long sv006 = jdbc.queryForObject("SELECT student_id FROM students WHERE student_code = 'SV006'", Long.class);
        mvc.perform(json(put("/api/students/" + sv006), "{\"fullName\":\"Sinh viên sáu\",\"priorityGroup\":\"CHINH_SACH\"}").with(STAFF)).andExpect(status().isOk());
        mvc.perform(json(post("/api/registrations"), "{\"preferredRoomId\":2}").with(SV004)).andExpect(status().isCreated());
        mvc.perform(json(post("/api/registrations"), "{\"preferredRoomId\":2}").with(SV006)).andExpect(status().isCreated());
        // SV006 gửi sau nhưng thuộc diện ưu tiên nên đứng đầu hàng chờ
        mvc.perform(get("/api/registrations").param("status", "PENDING").with(STAFF))
                .andExpect(jsonPath("$[0].studentCode").value("SV006"))
                .andExpect(jsonPath("$[0].priorityGroup").value("CHINH_SACH"))
                .andExpect(jsonPath("$[1].studentCode").value("SV004"));
    }

    /** Sinh viên xin trả phòng vào ngày sắp tới: duyệt xong hợp đồng rút ngắn, đến ngày thì tự kết thúc và trả phòng. */
    @Test
    void futureTerminationIsScheduledThenFinalized() throws Exception {
        jdbc.update("UPDATE invoices SET status = 'CANCELLED' WHERE contract_id = 3"); // bỏ công nợ mẫu
        String ap = mvc.perform(json(post("/api/approvals"),
                        "{\"actionType\":\"CONTRACT_TERMINATE\",\"targetId\":3,\"terminatedDate\":\"2026-12-20\",\"reason\":\"Ra ngoài\"}").with(STAFF))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        int apId = JsonPath.read(ap, "$.id");
        mvc.perform(json(post("/api/approvals/" + apId + "/approve"), "{}").with(ADMIN)).andExpect(status().isOk());
        mvc.perform(get("/api/contracts/3").with(STAFF))
                .andExpect(jsonPath("$.contract.status").value("ACTIVE"))
                .andExpect(jsonPath("$.contract.endDate").value("2026-12-20"))
                .andExpect(jsonPath("$.contract.terminatedAt", startsWith("2026-12-20")));
        mvc.perform(json(post("/api/contracts/3/extend"), "{\"newEndDate\":\"2027-06-30\"}").with(STAFF))
                .andExpect(status().isBadRequest());
        // Giả lập đã tới ngày trả phòng
        jdbc.update("UPDATE contracts SET terminated_at = '2026-12-06 00:00:00' WHERE contract_id = 3");
        contractService.synchronizeStatuses();
        mvc.perform(get("/api/contracts/3").with(STAFF)).andExpect(jsonPath("$.contract.status").value("TERMINATED"));
        org.junit.jupiter.api.Assertions.assertEquals(0L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM room_assignments WHERE student_id = 3 AND status = 'ACTIVE'", Long.class));
    }

    /** Sinh viên xin hủy hợp đồng nháp (không ở nữa): khi quản trị viên duyệt, chỗ ở được trả lại. */
    @Test
    void studentCancelOfDraftContractReleasesTheBed() throws Exception {
        RequestPostProcessor sv005 = as(7L, "sv005", "Võ Thu Hà", AccountRole.STUDENT, 5L);
        int reqId = JsonPath.read(mvc.perform(json(post("/api/contract-requests/contract/5"),
                        "{\"type\":\"TERMINATE\",\"reason\":\"Không ở nữa\"}").with(sv005))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), "$.id");
        mvc.perform(json(post("/api/contract-requests/" + reqId + "/approve"), "{}").with(STAFF)).andExpect(status().isOk());
        Long apId = jdbc.queryForObject("SELECT approval_id FROM contract_requests WHERE request_id = ?", Long.class, reqId);
        mvc.perform(json(post("/api/approvals/" + apId + "/approve"), "{}").with(ADMIN)).andExpect(status().isOk());
        mvc.perform(get("/api/contracts/5").with(STAFF)).andExpect(jsonPath("$.contract.status").value("CANCELLED"));
        org.junit.jupiter.api.Assertions.assertEquals(0L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM room_assignments WHERE student_id = 5 AND status = 'ACTIVE'", Long.class));
    }
}

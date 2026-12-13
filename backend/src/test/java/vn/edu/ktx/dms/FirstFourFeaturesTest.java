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

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:dormitory_first4;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
class FirstFourFeaturesTest {

    @TestConfiguration
    static class FixedClock {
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
    // Nhân viên không bị giới hạn tòa (không có dòng trong staff_buildings); phân khu được kiểm tra ở BusinessFlowTest
    static final RequestPostProcessor STAFF = as(3L, "kythuat", "Trần Văn Kỹ", AccountRole.STAFF, null);
    static final RequestPostProcessor SV001 = as(4L, "sv001", "Nguyễn Văn An", AccountRole.STUDENT, 1L);

    static RequestPostProcessor as(Long id, String username, String name, AccountRole role, Long studentId) {
        return user(new AccountPrincipal(id, username, "x", name, role, true, studentId));
    }

    static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder b, String body) {
        return b.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    void accountManagementAndAuthorizationFlow() throws Exception {
        // Chỉ ADMIN được truy cập /api/accounts
        mvc.perform(get("/api/accounts").with(STAFF)).andExpect(status().isForbidden());
        mvc.perform(get("/api/accounts").with(SV001)).andExpect(status().isForbidden());
        mvc.perform(get("/api/accounts").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(7)));

        // Mật khẩu yếu (<8 ký tự hoặc thiếu chữ/số) -> 400 (T9)
        mvc.perform(json(post("/api/accounts"),
                        "{\"username\":\"weak01\",\"password\":\"123456\",\"fullName\":\"Yếu\",\"role\":\"STAFF\"}").with(ADMIN))
                .andExpect(status().isBadRequest());

        // ADMIN tạo tài khoản nhân viên mới
        String created = mvc.perform(json(post("/api/accounts"),
                        "{\"username\":\"staff02\",\"password\":\"Staff1234\",\"fullName\":\"Nhân viên Hai\",\"role\":\"STAFF\"}").with(ADMIN))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String newId = String.valueOf(JsonPath.<Integer>read(created, "$.id"));

        // Trùng username -> 409
        mvc.perform(json(post("/api/accounts"),
                        "{\"username\":\"staff02\",\"password\":\"Staff1234\",\"fullName\":\"Trùng\",\"role\":\"STAFF\"}").with(ADMIN))
                .andExpect(status().isConflict());

        // Khóa tài khoản -> đăng nhập bị từ chối (403)
        mvc.perform(json(post("/api/accounts/" + newId + "/status"), "{\"status\":\"LOCKED\"}").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOCKED"));
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"staff02\",\"password\":\"Staff1234\"}"))
                .andExpect(status().isForbidden());

        // Mở khóa và đổi vai trò
        mvc.perform(json(post("/api/accounts/" + newId + "/status"), "{\"status\":\"ACTIVE\"}").with(ADMIN))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/accounts/" + newId + "/role"), "{\"role\":\"ADMIN\"}").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));

        // Không thể tự khóa chính mình
        mvc.perform(json(post("/api/accounts/1/status"), "{\"status\":\"LOCKED\"}").with(ADMIN))
                .andExpect(status().isBadRequest());

        // Xóa tài khoản chưa phát sinh dữ liệu -> xóa vĩnh viễn
        mvc.perform(delete("/api/accounts/" + newId).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));
    }

    @Test
    void studentManagementAndSoftDeleteRules() throws Exception {
        // Danh sách sinh viên đang cư trú (4 người theo data.sql)
        mvc.perform(get("/api/students/residents").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[*].residing", everyItem(is(true))));

        // Tìm kiếm theo từ khóa
        mvc.perform(get("/api/students").param("q", "CNTT01").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].studentCode", containsInAnyOrder("SV001", "SV006")));

        // Thêm sinh viên mới kèm tài khoản
        String created = mvc.perform(json(post("/api/students"),
                        "{\"studentCode\":\"SV099\",\"fullName\":\"Phạm Thị Mới\",\"gender\":\"Nữ\",\"className\":\"CNTT03\",\"faculty\":\"CNTT\",\"createAccount\":true,\"password\":\"Student123\"}").with(STAFF))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.residing").value(false))
                .andExpect(jsonPath("$.username").value("sv099"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String newStudentId = String.valueOf(JsonPath.<Integer>read(created, "$.id"));

        // Trùng mã SV -> 409
        mvc.perform(json(post("/api/students"),
                        "{\"studentCode\":\"SV099\",\"fullName\":\"Trùng\"}").with(STAFF))
                .andExpect(status().isConflict());

        // Sinh viên chỉ xem/cập nhật hồ sơ của mình
        mvc.perform(get("/api/students/me").with(SV001))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentCode").value("SV001"))
                .andExpect(jsonPath("$.roomCode").value("A101"));
        mvc.perform(get("/api/students/2").with(SV001)).andExpect(status().isForbidden());
        mvc.perform(json(put("/api/students/me"), "{\"phoneNumber\":\"0988888888\",\"email\":\"an.new@student.edu.vn\",\"address\":\"Cầu Giấy, Hà Nội\"}").with(SV001))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phoneNumber").value("0988888888"));

        // Không được xóa SV đang ở KTX (SV001)
        mvc.perform(delete("/api/students/1").with(STAFF)).andExpect(status().isConflict());

        // SV006 đã trả phòng nhưng có lịch sử hợp đồng/phân phòng -> soft delete (INACTIVE)
        mvc.perform(delete("/api/students/6").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(false))
                .andExpect(jsonPath("$.status").value("INACTIVE"));

        // SV099 chưa có dữ liệu liên quan -> xóa vĩnh viễn
        mvc.perform(delete("/api/students/" + newStudentId).with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));
    }

    @Test
    void roomManagementAndStatusRules() throws Exception {
        // Thêm phòng mới mặc định EMPTY
        String created = mvc.perform(json(post("/api/rooms"),
                        "{\"roomCode\":\"D401\",\"roomName\":\"Phòng D401\",\"roomType\":\"Phòng đôi\",\"floorNumber\":4,\"capacity\":2}").with(STAFF))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("EMPTY"))
                .andExpect(jsonPath("$.occupied").value(0))
                .andExpect(jsonPath("$.freeSlots").value(2))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String newRoomId = String.valueOf(JsonPath.<Integer>read(created, "$.id"));

        // Kiểm tra phòng còn chỗ (C4: SV đang ở phòng A101 không xem được phòng khác)
        mvc.perform(get("/api/rooms/4/availability").with(SV001))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/rooms/4/availability").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false)); // B202 đang MAINTENANCE
        mvc.perform(get("/api/rooms/1/availability").with(SV001))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.occupied").value(2))
                .andExpect(jsonPath("$.freeSlots").value(2));

        // Không được giảm sức chứa phòng A101 (đang có 2 người) xuống 1
        mvc.perform(json(put("/api/rooms/1"),
                        "{\"roomCode\":\"A101\",\"roomName\":\"Phòng A101\",\"capacity\":1}").with(STAFF))
                .andExpect(status().isBadRequest());

        // Không được đưa phòng A101 (đang có người ở) sang MAINTENANCE
        mvc.perform(json(post("/api/rooms/1/status"), "{\"status\":\"MAINTENANCE\"}").with(STAFF))
                .andExpect(status().isBadRequest());

        // Phòng trống D401 chuyển sang MAINTENANCE rồi trở về EMPTY
        mvc.perform(json(post("/api/rooms/" + newRoomId + "/status"), "{\"status\":\"MAINTENANCE\"}").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("MAINTENANCE"));
        mvc.perform(json(post("/api/rooms/" + newRoomId + "/status"), "{\"status\":\"EMPTY\"}").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EMPTY"));

        // Xóa phòng A102 (trống nhưng từng có lịch sử phân phòng của SV006) -> INACTIVE
        mvc.perform(delete("/api/rooms/2").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(false))
                .andExpect(jsonPath("$.status").value("INACTIVE"));

        // Xóa phòng D401 (chưa có lịch sử) -> xóa vĩnh viễn
        mvc.perform(delete("/api/rooms/" + newRoomId).with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));
    }

    @Test
    void registrationAssignmentAndTransferFlow() throws Exception {
        // SV001 đang cư trú -> không được đăng ký mới
        mvc.perform(json(post("/api/registrations"), "{\"preferredRoomId\":2}").with(SV001))
                .andExpect(status().isConflict());

        // Tạo tài khoản cho SV004 (đang chưa có phòng)
        String acc = mvc.perform(json(post("/api/accounts"),
                        "{\"username\":\"sv004\",\"password\":\"Student123\",\"fullName\":\"Phạm Minh Dũng\",\"role\":\"STUDENT\",\"studentId\":4}").with(ADMIN))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        Long sv004AccId = ((Number) JsonPath.read(acc, "$.id")).longValue();
        RequestPostProcessor SV004 = as(sv004AccId, "sv004", "Phạm Minh Dũng", AccountRole.STUDENT, 4L);

        // Đăng ký vào phòng bảo trì (B202, id=4) -> bị từ chối
        mvc.perform(json(post("/api/registrations"), "{\"preferredRoomId\":4}").with(SV004))
                .andExpect(status().isBadRequest());

        // Đăng ký vào phòng A102 (id=2, đang EMPTY) -> PENDING
        String reg = mvc.perform(json(post("/api/registrations"), "{\"preferredRoomId\":2}").with(SV004))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String regId = String.valueOf(JsonPath.<Integer>read(reg, "$.id"));

        // Không được tạo thêm đơn PENDING thứ 2
        mvc.perform(json(post("/api/registrations"), "{\"preferredRoomId\":5}").with(SV004))
                .andExpect(status().isConflict());

        // Nhân viên duyệt đơn & phân vào phòng A102 -> phòng A102 tự động chuyển OCCUPIED
        mvc.perform(json(post("/api/registrations/" + regId + "/approve"), "{\"reason\":\"Duyệt đơn\"}").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.assignedRoomCode").value("A102"));
        mvc.perform(get("/api/rooms/2/availability").with(STAFF))
                .andExpect(jsonPath("$.status").value("OCCUPIED"))
                .andExpect(jsonPath("$.occupied").value(1));

        // Chuyển SV004 từ A102 (id=2) sang C301 (id=5, đang EMPTY) -> T2: không copy registrationId
        mvc.perform(json(post("/api/assignments/transfer"),
                        "{\"studentId\":4,\"newRoomId\":5,\"reason\":\"Đổi sang phòng đôi\"}").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roomCode").value("C301"))
                .andExpect(jsonPath("$.registrationId").value(nullValue()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        // Đơn đăng ký cũ vẫn giữ phòng được phân ban đầu (A102)
        mvc.perform(get("/api/registrations").with(SV004))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].assignedRoomCode").value("A102"));

        // A102 trở về EMPTY, C301 lên OCCUPIED, lịch sử phân phòng của SV004 có 2 bản ghi (1 ACTIVE, 1 ENDED)
        mvc.perform(get("/api/rooms/2/availability").with(STAFF))
                .andExpect(jsonPath("$.status").value("EMPTY"))
                .andExpect(jsonPath("$.occupied").value(0));
        mvc.perform(get("/api/rooms/5/availability").with(STAFF))
                .andExpect(jsonPath("$.status").value("OCCUPIED"))
                .andExpect(jsonPath("$.occupied").value(1));
        mvc.perform(get("/api/assignments").param("studentId", "4").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // Trả phòng C301 -> C301 quay về EMPTY
        mvc.perform(json(post("/api/assignments/checkout"),
                        "{\"studentId\":4,\"reason\":\"Kết thúc cư trú\"}").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENDED"));
        mvc.perform(get("/api/rooms/5/availability").with(STAFF))
                .andExpect(jsonPath("$.status").value("EMPTY"));
    }

    @Test
    void auditBugFixesAreEnforced() throws Exception {
        RequestPostProcessor STAFF_AB = as(2L, "staff", "Nguyễn Thị Lan", AccountRole.STAFF, null);

        // C1: Chặn trả phòng trực tiếp khi sinh viên còn hợp đồng ACTIVE (SV001 -> HD2026-0001)
        mvc.perform(json(post("/api/assignments/checkout"), "{\"studentId\":1,\"reason\":\"Trả sớm\"}").with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("hợp đồng hiệu lực")));
        mvc.perform(get("/api/assignments").param("studentId", "1").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].hasActiveContract").value(true));

        // C2: Xóa tài khoản chỉ có tham chiếu ở staff_buildings -> tự chuyển sang LOCKED (không lỗi 409)
        String staffBody = mvc.perform(json(post("/api/accounts"),
                        "{\"username\":\"staff_b\",\"password\":\"Staff1234\",\"fullName\":\"NV Tòa B\",\"role\":\"STAFF\"}").with(ADMIN))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String staffBId = String.valueOf(JsonPath.<Integer>read(staffBody, "$.id"));
        mvc.perform(json(put("/api/accounts/" + staffBId + "/buildings"), "{\"buildings\":[\"B\"]}").with(ADMIN))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/accounts/" + staffBId).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(false))
                .andExpect(jsonPath("$.status").value("LOCKED"));

        // C5: Tài khoản đã bị khóa -> phiên hiện có bị từ chối ngay (401)
        RequestPostProcessor LOCKED_STAFF = as(Long.parseLong(staffBId), "staff_b", "NV Tòa B", AccountRole.STAFF, null);
        mvc.perform(get("/api/rooms").with(LOCKED_STAFF))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", containsString("bị khóa")));

        // C4: Nhân viên tòa A, B không xem được phòng tòa C qua availability và không thao tác SV/đơn tòa C
        mvc.perform(get("/api/rooms/5/availability").with(STAFF_AB))
                .andExpect(status().isForbidden());
        String acc4 = mvc.perform(json(post("/api/accounts"),
                        "{\"username\":\"sv004_c\",\"password\":\"Student123\",\"fullName\":\"Dũng\",\"role\":\"STUDENT\",\"studentId\":4}").with(ADMIN))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        Long acc4Id = ((Number) JsonPath.read(acc4, "$.id")).longValue();
        RequestPostProcessor SV004 = as(acc4Id, "sv004_c", "Dũng", AccountRole.STUDENT, 4L);
        String regC = mvc.perform(json(post("/api/registrations"), "{\"preferredRoomId\":5}").with(SV004))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String regCId = String.valueOf(JsonPath.<Integer>read(regC, "$.id"));
        // STAFF_AB không thấy và không từ chối được đơn tòa C
        mvc.perform(get("/api/registrations").with(STAFF_AB))
                .andExpect(jsonPath("$[*].id", not(hasItem(Integer.parseInt(regCId)))));
        mvc.perform(json(post("/api/registrations/" + regCId + "/reject"), "{\"reason\":\"Không hợp lệ\"}").with(STAFF_AB))
                .andExpect(status().isForbidden());
        // Duyệt SV004 vào C301 (tòa C) -> STAFF_AB không thấy/sửa được SV004
        mvc.perform(json(post("/api/registrations/" + regCId + "/approve"), "{}").with(ADMIN))
                .andExpect(status().isOk());
        mvc.perform(get("/api/students").with(STAFF_AB))
                .andExpect(jsonPath("$[*].studentCode", not(hasItem("SV004"))));
        mvc.perform(get("/api/students/4").with(STAFF_AB))
                .andExpect(status().isForbidden());

        // C3: Xóa hẳn SV chưa có lịch sử nhưng tài khoản có thông báo (signUp tạo tài khoản + notification)
        mvc.perform(json(post("/api/auth/register"),
                        "{\"studentCode\":\"SV088\",\"fullName\":\"Test Xóa\",\"dateOfBirth\":\"2005-05-05\",\"email\":\"sv088@student.edu.vn\",\"username\":\"sv088test\",\"password\":\"Student123\"}"))
                .andExpect(status().isCreated());
        String list88 = mvc.perform(get("/api/students").param("q", "SV088").with(ADMIN))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String stu88Id = String.valueOf(JsonPath.<Integer>read(list88, "$[0].id"));
        mvc.perform(delete("/api/students/" + stu88Id).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));

        // T3: Báo cáo phòng bảo trì B202 có free = 0
        mvc.perform(get("/api/reports/rooms").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rooms[?(@.roomCode=='B202')].free", contains(0)));

        // T4: Tổng quan hiển thị sự cố ưu tiên cao đang xử lý (YC261128-0002)
        mvc.perform(get("/api/dashboard").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.urgentRequests[*].requestCode", hasItem("YC261128-0002")));

        // T6 & L4: Hợp đồng hết hạn HD2025-0004 giữ mã phòng A102; hợp đồng bản nháp HD2026-0005 có daysRemaining = null
        mvc.perform(get("/api/contracts").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.contractCode=='HD2025-0004')].roomCode", contains("A102")))
                .andExpect(jsonPath("$[?(@.contractCode=='HD2026-0005')].daysRemaining", contains(nullValue())));

        // T10: Không gắn tài khoản vào hồ sơ sinh viên INACTIVE
        mvc.perform(delete("/api/students/6").with(ADMIN)).andExpect(status().isOk());
        mvc.perform(json(post("/api/accounts"),
                        "{\"username\":\"sv006_inactive\",\"password\":\"Student123\",\"fullName\":\"Khôi\",\"role\":\"STUDENT\",\"studentId\":6}").with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("ngừng hoạt động")));

        // L10: Mã phòng bắt đầu bằng số mà bỏ trống tòa -> 400
        mvc.perform(json(post("/api/rooms"), "{\"roomCode\":\"101\",\"capacity\":4}").with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("tòa nhà")));
    }
}

package vn.edu.ktx.dms;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.ktx.dms.domain.AccountRole;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.edu.ktx.dms.BusinessFlowTest.*;

/** Giữ lại các lỗi đã sửa ở luồng nhân viên: phân khu sinh viên, đăng ký, báo cáo; trả phòng khi còn hợp đồng. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:staff_guard;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Import(BusinessFlowTest.FixedClock.class)
@Transactional
class StaffGuardTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    /** STAFF phụ trách tòa A, B; TECH phụ trách tất cả. SV004 được xếp vào C301. */
    @Test
    void staffOnlySeesAndEditsStudentsInOwnBuildings() throws Exception {
        // Chưa từng có phòng: mọi nhân viên đều thấy, để còn xếp phòng
        mvc.perform(get("/api/students/page").param("q", "SV004").with(STAFF)).andExpect(jsonPath("$.total").value(1));
        mvc.perform(json(post("/api/assignments"), "{\"studentId\":4,\"roomId\":5}").with(TECH)).andExpect(status().isCreated());

        String body = "{\"studentCode\":\"SV004\",\"fullName\":\"Phạm Minh Dũng\",\"status\":\"ACTIVE\"}";
        mvc.perform(get("/api/students/page").param("q", "SV004").with(STAFF)).andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/api/students/4").with(STAFF)).andExpect(status().isForbidden());
        mvc.perform(json(put("/api/students/4"), body).with(STAFF)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/students/4").with(STAFF)).andExpect(status().isForbidden());

        mvc.perform(get("/api/students/1").with(STAFF)).andExpect(status().isOk());
        mvc.perform(get("/api/students/page").param("q", "SV004").with(ADMIN)).andExpect(jsonPath("$.total").value(1));
        mvc.perform(json(put("/api/students/4"), body).with(TECH)).andExpect(status().isOk());
    }

    @Test
    void studentReportOnlyCountsOwnBuildings() throws Exception {
        // Chưa có phòng: vẫn nằm trong báo cáo của mọi nhân viên
        mvc.perform(get("/api/reports/students").with(STAFF)).andExpect(jsonPath("$.students[*].studentCode", hasItem("SV004")));
        mvc.perform(json(post("/api/assignments"), "{\"studentId\":4,\"roomId\":5}").with(TECH)).andExpect(status().isCreated());

        mvc.perform(get("/api/reports/students").with(STAFF)).andExpect(status().isOk())
                .andExpect(jsonPath("$.students[*].studentCode", not(hasItem("SV004"))))
                .andExpect(jsonPath("$.students[*].studentCode", hasItem("SV001")))
                .andExpect(jsonPath("$.residing").value(4));
        mvc.perform(get("/api/reports/students").with(ADMIN))
                .andExpect(jsonPath("$.students[*].studentCode", hasItem("SV004")))
                .andExpect(jsonPath("$.residing").value(5));
    }

    @Test
    void staffOnlySeesAndApprovesRegistrationsInOwnBuildings() throws Exception {
        RequestPostProcessor sv004 = as(99L, "sv004", "Phạm Minh Dũng", AccountRole.STUDENT, 4L);
        String res = mvc.perform(json(post("/api/registrations"), "{\"preferredRoomId\":5}").with(sv004))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        int id = JsonPath.<Integer>read(res, "$.id");

        mvc.perform(get("/api/registrations").with(STAFF)).andExpect(jsonPath("$[*].id", not(hasItem(id))));
        mvc.perform(get("/api/dashboard").with(STAFF)).andExpect(jsonPath("$.pendingRegistrations").value(0));
        mvc.perform(json(post("/api/registrations/" + id + "/approve"), "{\"roomId\":2}").with(STAFF)).andExpect(status().isForbidden());

        mvc.perform(get("/api/registrations").with(sv004)).andExpect(jsonPath("$[*].id", hasItem(id)));
        mvc.perform(get("/api/registrations").with(TECH)).andExpect(jsonPath("$[*].id", hasItem(id)));
        mvc.perform(json(post("/api/registrations/" + id + "/approve"), "{}").with(TECH)).andExpect(status().isOk());
    }

    @Test
    void checkoutIsBlockedWhileContractIsActive() throws Exception {
        mvc.perform(json(post("/api/assignments/checkout"), "{\"studentId\":1}").with(STAFF))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("HD2026-0001")));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM room_assignments WHERE student_id = 1 AND status = 'ACTIVE'", Integer.class));

        // Không có hợp đồng hiệu lực thì vẫn trả phòng bình thường
        mvc.perform(json(post("/api/assignments"), "{\"studentId\":4,\"roomId\":2}").with(STAFF)).andExpect(status().isCreated());
        mvc.perform(json(post("/api/assignments/checkout"), "{\"studentId\":4}").with(STAFF))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ENDED"));
    }
}

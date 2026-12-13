package vn.edu.ktx.dms;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** API phân đoạn cho bảng tải dần: cắt đúng đoạn, giữ phân quyền / phạm vi tòa, đếm theo trạng thái. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
@Import(BusinessFlowTest.FixedClock.class)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:pagedendpoints;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1")
class PagedEndpointsTest {

    @Autowired MockMvc mvc;

    @Test
    void everyListHasAPagedVariant() throws Exception {
        // Phòng: nhân viên chỉ thấy tòa A, B; tóm tắt theo tòa
        mvc.perform(get("/api/rooms/page").param("limit", "2").with(NewFeaturesTest.STAFF))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.total").value(4))
                .andExpect(jsonPath("$.summary.byBuilding", aMapWithSize(2)))
                .andExpect(jsonPath("$.summary.byBuilding.A.capacity").value(8));
        mvc.perform(get("/api/rooms/page").param("offset", "2").param("limit", "10").param("building", "B").with(NewFeaturesTest.STAFF))
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.total").value(2));
        mvc.perform(get("/api/rooms/page").param("availableOnly", "true").with(NewFeaturesTest.ADMIN))
                .andExpect(jsonPath("$.items[*].freeSlots", everyItem(greaterThan(0))));
        // Sinh viên: đếm đang ở / chưa có phòng; lọc theo tòa
        mvc.perform(get("/api/students/page").with(NewFeaturesTest.ADMIN))
                .andExpect(jsonPath("$.summary.all").value(6))
                .andExpect(jsonPath("$.summary.residing").value(4));
        mvc.perform(get("/api/students/page").param("residing", "true").param("building", "B").with(NewFeaturesTest.ADMIN))
                .andExpect(jsonPath("$.items[*].roomCode", everyItem(startsWith("B"))));
        mvc.perform(get("/api/students/page").with(NewFeaturesTest.SV001)).andExpect(status().isForbidden());
        // Hợp đồng / hóa đơn / thanh toán / thiết bị / vi phạm / sự cố
        mvc.perform(get("/api/contracts/page").param("status", "ACTIVE").with(NewFeaturesTest.ADMIN))
                .andExpect(jsonPath("$.items[*].status", everyItem(is("ACTIVE"))))
                .andExpect(jsonPath("$.summary.byStatus.ACTIVE").value(3))
                .andExpect(jsonPath("$.summary.byStatus.DRAFT").value(1));
        mvc.perform(get("/api/contracts/page").with(NewFeaturesTest.SV001))
                .andExpect(jsonPath("$.items[*].studentCode", everyItem(is("SV001"))));
        mvc.perform(get("/api/invoices/page").param("limit", "1").with(NewFeaturesTest.STAFF))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.summary.debt").isNumber());
        mvc.perform(get("/api/payments/page").param("limit", "1").with(NewFeaturesTest.ADMIN))
                .andExpect(jsonPath("$.items", hasSize(1)));
        mvc.perform(get("/api/equipment/page").param("status", "BROKEN").with(NewFeaturesTest.STAFF))
                .andExpect(jsonPath("$.items[*].status", everyItem(is("BROKEN"))))
                .andExpect(jsonPath("$.summary.totalValue").isNumber());
        mvc.perform(get("/api/violations/page").with(NewFeaturesTest.ADMIN))
                .andExpect(jsonPath("$.summary.all").value(2));
        mvc.perform(get("/api/maintenance-requests/page").param("sort", "oldest").with(NewFeaturesTest.ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.byStatus").exists());
    }
}

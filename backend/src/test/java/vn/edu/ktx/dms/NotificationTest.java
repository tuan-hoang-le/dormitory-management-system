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
import vn.edu.ktx.dms.dashboard.DashboardService;
import vn.edu.ktx.dms.domain.AccountRole;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static vn.edu.ktx.dms.NewFeaturesTest.as;
import static vn.edu.ktx.dms.NewFeaturesTest.json;

/** Thông báo theo cá nhân, số liệu tổng quan luôn mới, quản lý nhân viên. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
@Import(BusinessFlowTest.FixedClock.class)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:notifications;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1")
class NotificationTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    DashboardService dashboardService;

    static final RequestPostProcessor ADMIN = NewFeaturesTest.ADMIN;
    static final RequestPostProcessor STAFF_AB = NewFeaturesTest.STAFF;              // chỉ tòa A, B
    static final RequestPostProcessor KYTHUAT = as(3L, "kythuat", "Trần Văn Kỹ", AccountRole.STAFF, null); // tất cả các tòa
    static final RequestPostProcessor SV001 = NewFeaturesTest.SV001;
    static final RequestPostProcessor SV004 = as(99L, "sv004", "Phạm Minh Dũng", AccountRole.STUDENT, 4L);

    @Test
    void registrationNotifiesBuildingTeamAndDashboardUpdatesImmediately() throws Exception {
        dashboardService.evictCache();
        int before = JsonPath.read(mvc.perform(get("/api/dashboard").with(ADMIN)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), "$.pendingRegistrations");

        String created = mvc.perform(json(post("/api/registrations"), "{\"preferredRoomId\":5}").with(SV004))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        int regId = JsonPath.read(created, "$.id");

        // Tổng quan phản ánh ngay đơn mới, không chờ hết hạn bộ đệm
        mvc.perform(get("/api/dashboard").with(ADMIN))
                .andExpect(jsonPath("$.pendingRegistrations").value(before + 1));

        // Phòng C301 thuộc tòa C: quản trị viên và nhân viên phụ trách tất cả nhận; nhân viên chỉ tòa A, B thì không
        mvc.perform(get("/api/notifications").with(ADMIN))
                .andExpect(jsonPath("$.unread").value(1))
                .andExpect(jsonPath("$.items[0].type").value("REGISTRATION_NEW"))
                .andExpect(jsonPath("$.items[0].link").value("registrations.html?id=" + regId));
        mvc.perform(get("/api/notifications/unread-count").with(KYTHUAT)).andExpect(jsonPath("$.unread").value(1));
        mvc.perform(get("/api/notifications/unread-count").with(STAFF_AB)).andExpect(jsonPath("$.unread").value(0));
        // Người gửi không nhận thông báo về chính hành động của mình
        mvc.perform(get("/api/notifications/unread-count").with(SV004)).andExpect(jsonPath("$.unread").value(0));
    }

    @Test
    void maintenanceAssignmentNotifiesAssigneeAndStudentWithDeepLink() throws Exception {
        mvc.perform(json(post("/api/maintenance-requests/3/accept"), "{\"priority\":\"HIGH\",\"assignedTo\":2}").with(ADMIN))
                .andExpect(status().isOk());

        String staffList = mvc.perform(get("/api/notifications").with(STAFF_AB))
                .andExpect(jsonPath("$.items[0].type").value("REQUEST_ASSIGNED"))
                .andExpect(jsonPath("$.items[0].link").value("requests.html?id=3"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        mvc.perform(get("/api/notifications").with(SV001))
                .andExpect(jsonPath("$.items[0].type").value("REQUEST_ACCEPTED"))
                .andExpect(jsonPath("$.items[0].title", containsString("YC261204-0003")));

        // Chỉ đánh dấu được thông báo của chính mình
        int nid = JsonPath.read(staffList, "$.items[0].id");
        mvc.perform(post("/api/notifications/" + nid + "/read").with(SV001)).andExpect(status().isNotFound());
        mvc.perform(post("/api/notifications/" + nid + "/read").with(STAFF_AB)).andExpect(jsonPath("$.unread").value(0));
        mvc.perform(post("/api/notifications/read-all").with(SV001)).andExpect(status().isOk());
        mvc.perform(get("/api/notifications/unread-count").with(SV001)).andExpect(jsonPath("$.unread").value(0));
    }

    @Test
    void approvalRoundTripNotifiesAdminsThenRequester() throws Exception {
        String created = mvc.perform(json(post("/api/approvals"), "{\"actionType\":\"INVOICE_CANCEL\",\"targetId\":6,\"reason\":\"Lập nhầm\"}").with(STAFF_AB))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        int id = JsonPath.read(created, "$.id");
        mvc.perform(get("/api/notifications").with(ADMIN))
                .andExpect(jsonPath("$.items[0].type").value("APPROVAL_NEW"))
                .andExpect(jsonPath("$.items[0].link").value("approvals.html?id=" + id));
        mvc.perform(json(post("/api/approvals/" + id + "/reject"), "{\"note\":\"Hóa đơn đúng\"}").with(ADMIN)).andExpect(status().isOk());
        mvc.perform(get("/api/notifications").with(STAFF_AB))
                .andExpect(jsonPath("$.items[0].type").value("APPROVAL_REJECTED"))
                .andExpect(jsonPath("$.items[0].message", containsString("Hóa đơn đúng")));
    }

    @Test
    void adminManagesStaffBuildingsAndWorkload() throws Exception {
        mvc.perform(get("/api/staff-members").with(STAFF_AB)).andExpect(status().isForbidden());
        mvc.perform(get("/api/staff-members").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.staff", hasSize(2)))
                .andExpect(jsonPath("$.staff[?(@.username=='kythuat')].inProgressRequests").value(contains(1)))
                .andExpect(jsonPath("$.buildings[?(@.building=='C')].dedicatedStaff[*]", empty()))
                .andExpect(jsonPath("$.pendingRequests", hasSize(1)));

        mvc.perform(json(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/accounts/3/buildings"),
                        "{\"buildings\":[\"C\"]}").with(ADMIN))
                .andExpect(status().isOk());
        mvc.perform(get("/api/notifications").with(KYTHUAT))
                .andExpect(jsonPath("$.items[0].type").value("STAFF_BUILDINGS"))
                .andExpect(jsonPath("$.items[0].message", containsString("C")));

        // Không giao được sự cố ở tòa A cho nhân viên chỉ phụ trách tòa C
        mvc.perform(json(post("/api/maintenance-requests/3/accept"), "{\"priority\":\"LOW\",\"assignedTo\":3}").with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("chỉ phụ trách tòa C")));
    }
}

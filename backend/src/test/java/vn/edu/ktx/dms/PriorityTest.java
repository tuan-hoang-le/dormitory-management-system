package vn.edu.ktx.dms;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.ktx.dms.domain.AccountRole;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static vn.edu.ktx.dms.NewFeaturesTest.as;
import static vn.edu.ktx.dms.NewFeaturesTest.json;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
@Import(BusinessFlowTest.FixedClock.class)
@TestPropertySource(properties = {"app.upload-dir=target/test-uploads",
        "spring.datasource.url=jdbc:h2:mem:priority;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1"})
class PriorityTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    static final RequestPostProcessor ADMIN = NewFeaturesTest.ADMIN;
    static final RequestPostProcessor STAFF = NewFeaturesTest.STAFF;
    static final RequestPostProcessor SV001 = NewFeaturesTest.SV001;
    static final RequestPostProcessor SV002 = as(5L, "sv002", "Trần Thị Bình", AccountRole.STUDENT, 2L);
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};

    ResultActions send(RequestPostProcessor who, String group, String fileName, byte[] content) throws Exception {
        return mvc.perform(multipart("/api/priority-requests")
                .file(new MockMultipartFile("file", fileName, "image/png", content))
                .param("priorityGroup", group).with(who));
    }

    int idOf(ResultActions r) throws Exception {
        return JsonPath.read(r.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), "$.id");
    }

    String groupOfStudent1() {
        return jdbc.queryForObject("SELECT priority_group FROM students WHERE student_id = 1", String.class);
    }

    @Test
    void groupTakesEffectOnlyAfterStaffChecksProof() throws Exception {
        mvc.perform(json(put("/api/students/me"), "{\"email\":\"a@student.edu.vn\",\"priorityGroup\":\"CHINH_SACH\"}").with(SV001))
                .andExpect(status().isOk()).andExpect(jsonPath("$.priorityGroup", nullValue()));

        int id = idOf(send(SV001, "HO_NGHEO", "C:\\giấy tờ\\sổ hộ nghèo.PNG", PNG).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.fileName").value("sổ hộ nghèo.png")));
        send(SV001, "MO_COI", "b.png", PNG).andExpect(status().isConflict());
        mvc.perform(get("/api/students/me").with(SV001)).andExpect(jsonPath("$.priorityGroup", nullValue()));

        mvc.perform(get("/api/notifications").with(STAFF))
                .andExpect(jsonPath("$.items[0].type").value("PRIORITY_REQUEST_NEW"))
                .andExpect(jsonPath("$.items[0].link").value("approvals.html?priority=" + id));
        mvc.perform(get("/api/approvals/student-requests").with(STAFF))
                .andExpect(jsonPath("$[?(@.category=='PRIORITY')].id", contains(id)));

        String file = "/api/priority-requests/" + id + "/file";
        mvc.perform(get(file).with(STAFF)).andExpect(status().isOk())
                .andExpect(content().contentType("image/png")).andExpect(content().bytes(PNG))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, startsWith("inline")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        mvc.perform(get(file).with(ADMIN)).andExpect(status().isOk());
        mvc.perform(get(file).with(SV002)).andExpect(status().isForbidden());
        mvc.perform(get(file)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/priority-requests").param("studentId", "1").with(SV002)).andExpect(jsonPath("$", hasSize(0)));

        String approve = "/api/priority-requests/" + id + "/approve";
        mvc.perform(json(post(approve), "{}").with(SV001)).andExpect(status().isForbidden());
        mvc.perform(json(post(approve), "{}").with(ADMIN)).andExpect(status().isForbidden());
        mvc.perform(json(post(approve), "{}").with(STAFF)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        assertEquals("HO_NGHEO", groupOfStudent1());
        mvc.perform(json(post(approve), "{}").with(STAFF)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/notifications").with(SV001))
                .andExpect(jsonPath("$.items[0].type").value("PRIORITY_REQUEST_APPROVED"))
                .andExpect(jsonPath("$.items[0].message", containsString("30%")));
        send(SV001, "HO_NGHEO", "lai.png", PNG).andExpect(status().isConflict());
        mvc.perform(json(put("/api/students/me"), "{\"email\":\"b@student.edu.vn\"}").with(SV001))
                .andExpect(jsonPath("$.priorityGroup").value("HO_NGHEO"));
    }

    @Test
    void rejectedOrWithdrawnProofCanBeSentAgain() throws Exception {
        int first = idOf(send(SV001, "MO_COI", "a.png", PNG));
        mvc.perform(json(post("/api/priority-requests/" + first + "/reject"), "{\"note\":\" \"}").with(STAFF)).andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/priority-requests/" + first + "/reject"), "{\"note\":\"Ảnh mờ\"}").with(STAFF))
                .andExpect(jsonPath("$.status").value("REJECTED"));
        mvc.perform(get("/api/notifications").with(SV001)).andExpect(jsonPath("$.items[0].message", containsString("Ảnh mờ")));
        mvc.perform(delete("/api/priority-requests/" + first).with(SV001)).andExpect(status().isBadRequest());

        int second = idOf(send(SV001, "MO_COI", "a.pdf", "%PDF-1.7 test".getBytes(StandardCharsets.US_ASCII))
                .andExpect(jsonPath("$.contentType").value("application/pdf")));
        mvc.perform(delete("/api/priority-requests/" + second).with(SV002)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/priority-requests/" + second).with(SV001)).andExpect(status().isNoContent());
        mvc.perform(get("/api/priority-requests").with(SV001)).andExpect(jsonPath("$[*].id", contains(first)));
        send(SV001, "MO_COI", "a.png", PNG).andExpect(status().isCreated());
    }

    @Test
    void proofFileIsValidated() throws Exception {
        mvc.perform(multipart("/api/priority-requests").param("priorityGroup", "MO_COI").with(SV001)).andExpect(status().isBadRequest());
        send(SV001, "", "a.png", PNG).andExpect(status().isBadRequest());
        send(SV001, "KHONG_CO", "a.png", PNG).andExpect(status().isBadRequest());
        send(SV001, "MO_COI", "a.png", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8)).andExpect(status().isBadRequest());
        byte[] big = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(PNG, 0, big, 0, PNG.length);
        send(SV001, "MO_COI", "a.png", big).andExpect(status().isBadRequest());
        send(STAFF, "MO_COI", "a.png", PNG).andExpect(status().isForbidden());
    }

    @Test
    void roomFeeIsReducedByConfiguredPercent() throws Exception {
        mvc.perform(json(put("/api/priority-discounts/HO_NGHEO"), "{\"percent\":40}").with(STAFF)).andExpect(status().isForbidden());
        mvc.perform(json(put("/api/priority-discounts/HO_NGHEO"), "{\"percent\":101}").with(ADMIN)).andExpect(status().isBadRequest());
        mvc.perform(json(put("/api/priority-discounts/HO_NGHEO"), "{\"percent\":40}").with(ADMIN)).andExpect(jsonPath("$.percent").value(40));
        mvc.perform(get("/api/priority-discounts").with(SV001)).andExpect(jsonPath("$", hasSize(7)));

        jdbc.update("UPDATE students SET priority_group = 'HO_NGHEO' WHERE student_id IN (1, 2)");
        jdbc.update("""
                INSERT INTO priority_requests (student_id, priority_group, file_name, stored_name, content_type, file_size, status)
                VALUES (1, 'HO_NGHEO', 'a.png', 'a.png', 'image/png', 1, 'APPROVED'),
                       (2, 'MO_COI', 'b.png', 'b.png', 'image/png', 1, 'APPROVED'),
                       (2, 'HO_NGHEO', 'c.png', 'c.png', 'image/png', 1, 'PENDING')""");
        jdbc.update("UPDATE contracts SET start_date = '2026-09-01', end_date = '2027-06-30', status = 'ACTIVE', monthly_fee = 600000 WHERE contract_id IN (1, 2)");
        mvc.perform(json(post("/api/invoices/generate"), "{\"billingPeriod\":\"2027-03\"}").with(STAFF)).andExpect(status().is2xxSuccessful());
        assertEquals(360000, roomAmount(1));
        assertEquals(600000, roomAmount(2));

        mvc.perform(json(put("/api/priority-discounts/HO_NGHEO"), "{\"percent\":100}").with(ADMIN)).andExpect(status().isOk());
        assertEquals(360000, roomAmount(1));
        mvc.perform(json(post("/api/invoices/generate"), "{\"billingPeriod\":\"2027-04\"}").with(STAFF)).andExpect(status().is2xxSuccessful());
        List<String> states = jdbc.queryForList("SELECT status FROM invoices WHERE contract_id = 1 AND billing_period = '2027-04' AND total_amount = 0", String.class);
        assertEquals(List.of("PAID"), states);
    }

    int roomAmount(int contractId) {
        Integer amount = jdbc.queryForObject("""
                SELECT i.amount FROM invoice_items i JOIN invoices v ON v.invoice_id = i.invoice_id
                WHERE v.contract_id = ? AND v.billing_period = '2027-03' AND i.fee_type = 'ROOM'""", Integer.class, contractId);
        return amount == null ? -1 : amount;
    }
}

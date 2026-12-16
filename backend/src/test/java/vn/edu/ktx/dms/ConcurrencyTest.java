package vn.edu.ktx.dms;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import vn.edu.ktx.dms.domain.AccountRole;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Import(BusinessFlowTest.FixedClock.class)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:concurrency;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1;INIT=SET SESSION CHARACTERISTICS AS TRANSACTION ISOLATION LEVEL REPEATABLE READ")
class ConcurrencyTest {

    private static final RequestPostProcessor TECH = BusinessFlowTest.as(3L, "kythuat", "Trần Văn Kỹ", AccountRole.STAFF, null);

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @Test
    void roomIsNeverOverbooked() throws Exception {
        Long roomId = jdbc.queryForObject("SELECT room_id FROM rooms WHERE room_code = 'C301'", Long.class);
        List<Callable<MockHttpServletResponse>> calls = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            MockHttpServletResponse created = send("/api/students",
                    "{\"studentCode\":\"SVX" + i + "\",\"fullName\":\"Sinh viên " + i + "\",\"gender\":\"Nam\",\"createAccount\":false}");
            assertEquals(201, created.getStatus(), created.getContentAsString(StandardCharsets.UTF_8));
            Number studentId = JsonPath.read(created.getContentAsString(StandardCharsets.UTF_8), "$.id");
            calls.add(() -> send("/api/assignments", "{\"studentId\":" + studentId + ",\"roomId\":" + roomId + "}"));
        }
        List<Integer> statuses = statuses(together(calls));
        assertEquals(2, statuses.stream().filter(s -> s == 201).count(), statuses.toString());
        assertEquals(10, statuses.stream().filter(s -> s == 409).count(), statuses.toString());
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM room_assignments WHERE status = 'ACTIVE' AND room_id = ?", Integer.class, roomId));
    }

    @Test
    void simultaneousInvoiceGenerationCreatesEachInvoiceOnce() throws Exception {
        List<Callable<MockHttpServletResponse>> calls = new ArrayList<>();
        for (int i = 0; i < 5; i++) calls.add(() -> send("/api/invoices/generate", "{\"billingPeriod\":\"2026-12\"}"));
        List<MockHttpServletResponse> responses = together(calls);
        assertEquals(List.of(201, 201, 201, 201, 201), statuses(responses));
        int created = 0;
        for (MockHttpServletResponse r : responses) created += JsonPath.<Integer>read(r.getContentAsString(StandardCharsets.UTF_8), "$.created");
        assertEquals(3, created);
        assertEquals(3, jdbc.queryForObject("SELECT COUNT(*) FROM invoices WHERE billing_period = '2026-12'", Integer.class));
    }

    private MockHttpServletResponse send(String url, String body) throws Exception {
        return mvc.perform(BusinessFlowTest.json(post(url), body).with(TECH)).andReturn().getResponse();
    }

    private static List<Integer> statuses(List<MockHttpServletResponse> responses) {
        return responses.stream().map(MockHttpServletResponse::getStatus).toList();
    }

    private static List<MockHttpServletResponse> together(List<Callable<MockHttpServletResponse>> calls) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(calls.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<MockHttpServletResponse>> futures = new ArrayList<>();
            for (Callable<MockHttpServletResponse> call : calls) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return call.call();
                }));
            }
            start.countDown();
            List<MockHttpServletResponse> responses = new ArrayList<>();
            for (Future<MockHttpServletResponse> future : futures) responses.add(future.get());
            return responses;
        } finally {
            pool.shutdownNow();
        }
    }
}

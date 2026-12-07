package org.example.ishtirak.client.api;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.example.ishtirak.common.dto.ErrorResponse;
import org.example.ishtirak.common.reading.ReadingBatchRequest;
import org.example.ishtirak.common.reading.ReadingEntry;
import org.example.ishtirak.common.report.CashupResponse;
import org.example.ishtirak.common.tariff.TariffResponse;
import org.example.ishtirak.common.user.Role;
import org.example.ishtirak.common.user.UserCreateRequest;
import org.example.ishtirak.common.user.UserResponse;
import org.example.ishtirak.common.zone.ZoneRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The JSON the client writes and reads must match what the server expects and sends. */
class JsonContractTest {
    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    @Test
    void zoneRequestUsesTheProposalFieldNames() throws Exception {
        assertEquals("{\"name\":\"Miziara\",\"isRural\":true}", mapper.writeValueAsString(new ZoneRequest("Miziara", true)));
    }

    @Test
    void monthsTravelAsYearMonthText() throws Exception {
        String json = mapper.writeValueAsString(new ReadingBatchRequest(YearMonth.of(2026, 8),
                List.of(new ReadingEntry(7, new BigDecimal("620.5")))));
        assertEquals("{\"month\":\"2026-08\",\"entries\":[{\"subscriptionId\":7,\"value\":620.5}]}", json);
    }

    @Test
    void readsAServerResponseCopiedFromARealRun() throws Exception {
        TariffResponse t = mapper.readValue("{\"id\":3,\"billingMonth\":\"2026-08\",\"pricePerKwh\":48241,\"fee5a\":385000,"
                + "\"fee10a\":685000,\"feePerExtra5a\":300000,\"ruralUpliftPct\":10.0,\"locked\":false}", TariffResponse.class);
        assertEquals(YearMonth.of(2026, 8), t.billingMonth());
        assertEquals(0, new BigDecimal("48241").compareTo(t.pricePerKwh()));
    }

    @Test
    void newUserRequestSendsTheRoleAsText() throws Exception {
        String json = mapper.writeValueAsString(new UserCreateRequest("rami", "Rami Collector", Role.COLLECTOR, "secret77"));
        assertEquals("{\"username\":\"rami\",\"fullName\":\"Rami Collector\",\"role\":\"COLLECTOR\",\"password\":\"secret77\"}", json);
    }

    @Test
    void readsAUserFromTheServer() throws Exception {
        UserResponse u = mapper.readValue("{\"id\":4,\"username\":\"rami\",\"fullName\":\"Rami Collector\","
                + "\"role\":\"COLLECTOR\",\"active\":true}", UserResponse.class);
        assertEquals(Role.COLLECTOR, u.role());
        assertTrue(u.active());
    }

    @Test
    void readsACashupWithItsDayAndCollectors() throws Exception {
        CashupResponse c = mapper.readValue("{\"date\":\"2026-11-02\",\"cash\":450000,\"transfer\":200000,\"total\":650000,"
                + "\"payments\":4,\"collectors\":[{\"userId\":2,\"collector\":\"Field Collector\",\"cash\":400000,"
                + "\"transfer\":200000,\"total\":600000,\"payments\":3,\"firstReceipt\":\"RC202611-000001\","
                + "\"lastReceipt\":\"RC202611-000003\"}]}", CashupResponse.class);
        assertEquals(LocalDate.of(2026, 11, 2), c.date());
        assertEquals(1, c.collectors().size());
        assertEquals("RC202611-000003", c.collectors().get(0).lastReceipt());
        assertEquals(0, new BigDecimal("650000").compareTo(c.total()));
    }

    @Test
    void readsTheCommonErrorShape() throws Exception {
        ErrorResponse e = mapper.readValue("{\"status\":409,\"code\":\"OVERPAYMENT\",\"message\":\"too much\","
                + "\"fieldErrors\":[],\"timestamp\":\"2026-10-27T11:49:54.825491211\"}", ErrorResponse.class);
        ApiException api = new ApiException(e);
        assertEquals(409, api.getStatus());
        assertEquals("OVERPAYMENT", api.getCode());
        assertFalse(api.isConnectionLost());
    }

    @Test
    void unreachableServerIsReportedAsConnectionLost() {
        ApiClient client = new ApiClient("http://localhost:1");
        ApiException e = assertThrows(ApiException.class, () -> client.login("admin", "admin123"));
        assertTrue(e.isConnectionLost());
        assertEquals("CONNECTION_LOST", e.getCode());
    }
}

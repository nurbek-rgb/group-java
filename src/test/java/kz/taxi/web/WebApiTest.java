package kz.taxi.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import java.nio.file.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.springframework.http.MediaType;

@SpringBootTest(classes=WebApplication.class)
@AutoConfigureMockMvc
class WebApiTest {
    static final Path DATABASE;
    static { try { DATABASE=Files.createTempDirectory("taxi-web-tests").resolve("web.db"); } catch(Exception e) { throw new ExceptionInInitializerError(e); } }
    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) { registry.add("taxi.db",()->DATABASE.toString()); }
    @Autowired MockMvc mvc;
    @Test void servesDashboard() throws Exception { mvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("index.html")); }
    @Test void stateIncludesSerializableDriversAndReport() throws Exception { mvc.perform(get("/api/state")).andExpect(status().isOk()).andExpect(jsonPath("$.drivers[0].name").isString()).andExpect(jsonPath("$.drivers[0].vehicle.model").isString()).andExpect(jsonPath("$.report.drivers").isArray()); }
    @Test void rejectsInvalidOrder() throws Exception { mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content("{\"passengerName\":\"Test\",\"tariff\":\"ECONOMY\",\"minutes\":-1}")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").isString()); }
    @Test void createsOrderThroughExistingService() throws Exception { mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content("{\"passengerName\":\"Web test\",\"fromX\":2,\"fromY\":3,\"toX\":7,\"toY\":6,\"tariff\":\"ECONOMY\",\"minutes\":10}")).andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNumber()).andExpect(jsonPath("$.price").isNumber()); }
    @Test void downloadsCsv() throws Exception { mvc.perform(get("/api/report.csv")).andExpect(status().isOk()).andExpect(header().string("Content-Disposition","attachment; filename=taxi-report.csv")).andExpect(content().string(org.hamcrest.Matchers.containsString("income_kzt"))); }
}

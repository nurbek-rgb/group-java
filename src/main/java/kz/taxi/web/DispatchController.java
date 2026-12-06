package kz.taxi.web;

import kz.taxi.model.*;
import kz.taxi.repository.Database;
import kz.taxi.service.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.*;
import java.util.*;

@RestController
@RequestMapping("/api")
public class DispatchController {
    private final Database db;
    private final DispatchService service;
    private final OrderDispatcher dispatcher;
    public DispatchController(Database db, DispatchService service, OrderDispatcher dispatcher) {
        this.db = db; this.service = service; this.dispatcher = dispatcher;
    }
    public record DriverView(long id, String name, Location location, Vehicle vehicle, DriverStatus status) {}
    public record PassengerView(long id, String name) {}
    public record State(List<DriverView> drivers, List<PassengerView> passengers, List<RideOrder> orders, List<Trip> trips, ReportService.Report report, Instant serverTime) {}
    public record OrderInput(String passengerName, double fromX, double fromY, double toX, double toY, String tariff, BigDecimal minutes) {}
    public record DriverInput(String name, String model, String plate, String tariff, double x, double y) {}
    public record OnlineInput(boolean online) {}
    public record RatingInput(int rating) {}

    @GetMapping("/state") public State state() {
        dispatcher.checkHealth();
        return db.transaction(d -> new State(service.drivers().stream().map(v -> new DriverView(v.id(), v.name(), v.location(), v.vehicle(), v.status())).toList(),
                service.passengers().stream().map(p -> new PassengerView(p.id(), p.name())).toList(), service.orders(), service.trips(),
                new ReportService(service).daily(LocalDate.now(ZoneOffset.UTC)), Instant.now()));
    }
    @PostMapping("/orders") @ResponseStatus(HttpStatus.CREATED) public RideOrder order(@RequestBody OrderInput input) {
        String name = Checks.text(input.passengerName());
        var from = new Location(input.fromX(), input.fromY()); var to = new Location(input.toX(), input.toY());
        var tariff = tariff(input.tariff());
        if (input.minutes() == null) throw new IllegalArgumentException("Укажите длительность поездки");
        Checks.nonNegative(input.minutes());
        var passenger = service.passengers().stream().filter(p -> p.name().equals(name)).findFirst().orElseGet(() -> service.addPassenger(name));
        var order = service.submit(passenger.id(), from, to, tariff, input.minutes());
        dispatcher.enqueue(order.id()); return order;
    }
    @PostMapping("/drivers") @ResponseStatus(HttpStatus.CREATED) public DriverView driver(@RequestBody DriverInput input) {
        var selected = tariff(input.tariff());
        var v = service.addDriver(input.name(), new Location(input.x(), input.y()), new Vehicle(input.model(), input.plate(), selected.name()));
        return new DriverView(v.id(), v.name(), v.location(), v.vehicle(), v.status());
    }
    @PostMapping("/drivers/{id}/online") public void online(@PathVariable long id, @RequestBody OnlineInput input) { service.setOnline(id, input.online()); }
    @PostMapping("/orders/{id}/cancel") public void cancel(@PathVariable long id) { service.cancel(id); }
    @PostMapping("/trips/{id}/accept") public void accept(@PathVariable long id) { service.accept(id); }
    @PostMapping("/trips/{id}/start") public void start(@PathVariable long id) { service.start(id); }
    @PostMapping("/trips/{id}/complete") public void complete(@PathVariable long id) { service.complete(id); }
    @PostMapping("/trips/{id}/rating") public void rating(@PathVariable long id, @RequestBody RatingInput input) { service.rate(id, input.rating()); }
    @GetMapping(value = "/report.csv", produces = "text/csv;charset=UTF-8") public ResponseEntity<byte[]> report() throws java.io.IOException {
        Path file = Files.createTempFile("taxi-report-", ".csv");
        try {
            new ReportService(service).exportCsv(file, LocalDate.now(ZoneOffset.UTC));
            return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=taxi-report.csv").body(Files.readAllBytes(file));
        } finally { Files.deleteIfExists(file); }
    }
    private static Tariff tariff(String name) {
        if ("ECONOMY".equals(name)) return Tariff.ECONOMY;
        if ("COMFORT".equals(name)) return Tariff.COMFORT;
        throw new IllegalArgumentException("Выберите тариф Эконом или Комфорт");
    }
    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<Map<String, String>> invalid(Exception e) {
        String message = e instanceof HttpMessageNotReadableException ? "Проверьте формат введённых данных" : e.getMessage();
        if (message == null || message.contains("Дерекқор")) message = "Не удалось сохранить данные. Проверьте, что номер автомобиля уникален.";
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}

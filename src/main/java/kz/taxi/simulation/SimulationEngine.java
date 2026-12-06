package kz.taxi.simulation;

import kz.taxi.model.*;
import kz.taxi.repository.Database;
import kz.taxi.service.*;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.*;
import java.util.*;

/** Eight requests, two drivers and real dispatcher workers under accelerated time. */
public final class SimulationEngine {
    private final DispatchService service;
    private final SimulationClock clock;
    public SimulationEngine(Database db) {
        clock = new SimulationClock(Instant.now());
        service = new DispatchService(db, clock, Duration.ofSeconds(30));
    }

    public List<Trip> run(Path report) throws Exception {
        String batch = UUID.randomUUID().toString();
        var passenger = service.addPassenger("Simulation");
        service.addDriver("Sim A", new Location(0, 0), new Vehicle("Car", "A-" + batch, "ECONOMY"));
        service.addDriver("Sim B", new Location(5, 0), new Vehicle("Car", "B-" + batch, "ECONOMY"));
        Set<Long> ids = new HashSet<>();
        try (var dispatcher = new OrderDispatcher(service, 3)) {
            for (int tick = 0; tick < 100; tick++) {
                dispatcher.checkHealth();
                if (tick == 0 || tick == 2) {
                    for (int i = 0; i < 4; i++) {
                        var order = service.submit(passenger.id(), new Location(i, 0), new Location(i + 3, 4), Tariff.ECONOMY, BigDecimal.TEN);
                        ids.add(order.id()); dispatcher.enqueue(order.id());
                        System.out.printf("NEW #%d surge=x%s price=%s%n", order.id(), order.surge(), order.price());
                    }
                }
                for (Trip trip : service.trips()) {
                    if (!ids.contains(trip.orderId())) continue;
                    if (trip.status() == TripStatus.CREATED && trip.acceptedAt() == null) {
                        service.accept(trip.id()); service.start(trip.id());
                    } else if (trip.status() == TripStatus.IN_PROGRESS && !clock.instant().isBefore(trip.startedAt().plusSeconds(30))) {
                        service.complete(trip.id()); service.rate(trip.id(), 5);
                    }
                }
                long waiting = ids.stream().map(service::order).filter(o -> o.status() == OrderStatus.WAITING).count();
                long completed = ids.stream().map(service::order).filter(o -> o.status() == OrderStatus.COMPLETED).count();
                System.out.printf("t=%ds waiting=%d completed=%d/%d%n", tick * 10, waiting, completed, ids.size());
                if (ids.size() == 8 && completed == 8) break;
                if (tick == 99) throw new IllegalStateException("Simulation did not finish");
                // Wall-clock pause lets queue workers run; domain time advances in 10-second steps.
                Thread.sleep(150);
                clock.advance(Duration.ofSeconds(10));
            }
        }
        new ReportService(service).exportCsv(report, clock.instant().atZone(ZoneOffset.UTC).toLocalDate());
        return service.trips().stream().filter(t -> ids.contains(t.orderId()) && t.status() == TripStatus.COMPLETED).toList();
    }
}

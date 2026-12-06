package kz.taxi.web;

import kz.taxi.Main;
import kz.taxi.model.*;
import kz.taxi.repository.Database;
import kz.taxi.service.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import java.nio.file.Path;
import java.util.Arrays;

@SpringBootApplication
public class WebApplication {
    public static void main(String[] args) {
        if (Arrays.stream(args).anyMatch(a -> a.equals("--demo") || a.equals("--simulate") || a.equals("--help") || a.equals("--console"))) {
            Main.main(Arrays.stream(args).filter(a -> !a.equals("--console")).toArray(String[]::new));
        } else SpringApplication.run(WebApplication.class, args);
    }
    @Bean(destroyMethod = "close") Database database(@Value("${taxi.db}") String file) { return new Database(Path.of(file)); }
    @Bean DispatchService dispatchService(Database db) { return new DispatchService(db); }
    @Bean(destroyMethod = "close") OrderDispatcher dispatcher(DispatchService service) { return new OrderDispatcher(service, 3); }
    @Bean ApplicationRunner seed(DispatchService service) {
        return args -> {
            if (!service.drivers().isEmpty() || !service.passengers().isEmpty()) return;
            service.addDriver("Арман Сейтов", new Location(2, 3), new Vehicle("Hyundai Accent", "101 JAVA", "ECONOMY"));
            service.addDriver("Дана Омарова", new Location(7, 6), new Vehicle("Toyota Camry", "202 JAVA", "COMFORT"));
            service.addDriver("Алихан Нуров", new Location(5, 2), new Vehicle("Kia Rio", "303 JAVA", "ECONOMY"));
            service.addDriver("Мадина Асан", new Location(3, 8), new Vehicle("Kia K5", "404 JAVA", "COMFORT"));
            service.addPassenger("Нурбек");
        };
    }
}

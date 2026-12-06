package kz.taxi;
import kz.taxi.model.*;
import kz.taxi.repository.Database;
import kz.taxi.service.DispatchService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.math.BigDecimal;
class Fixture {
 @TempDir Path temp;
 Database db; DispatchService service; Passenger passenger;
 @BeforeEach void setup() { db=new Database(temp.resolve("test.db")); service=new DispatchService(db); passenger=service.addPassenger("Passenger"); }
 @AfterEach void close() { db.close(); }
 Driver driver(String name,double x) { return service.addDriver(name,new Location(x,0),new Vehicle("Car",name,"ECONOMY")); }
 RideOrder order() { return service.submit(passenger.id(),new Location(0,0),new Location(3,4),Tariff.ECONOMY,BigDecimal.TEN); }
 Trip completed() { driver("D",0); var t=service.tryAssign(order().id()).orElseThrow();service.accept(t.id());service.start(t.id());service.complete(t.id());return service.trip(t.id()); }
}

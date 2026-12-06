package kz.taxi;
import kz.taxi.simulation.*;
import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;
class SimulationTest extends Fixture {
 @Test void virtualClockSharesTimeAcrossZones() {var c=new SimulationClock(Instant.EPOCH);var zoned=c.withZone(ZoneId.of("Asia/Almaty"));c.advance(Duration.ofSeconds(10));assertEquals(Instant.EPOCH.plusSeconds(10),zoned.instant());assertThrows(IllegalArgumentException.class,()->c.advance(Duration.ofSeconds(-1)));}
 @Test void acceleratedSimulationCompletesEightTrips() throws Exception {var trips=new SimulationEngine(db).run(temp.resolve("simulation.csv"));assertEquals(8,trips.size());assertTrue(trips.stream().allMatch(t->t.rating()==5));}
}

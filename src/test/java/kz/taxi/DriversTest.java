package kz.taxi;
import kz.taxi.model.*;
import kz.taxi.repository.DriverRepository;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DriversTest extends Fixture {
 @Test void distance() { assertEquals(5,new Location(0,0).distanceTo(new Location(3,4))); }
 @Test void rejectsInvalidCoordinates() { assertThrows(IllegalArgumentException.class,()->new Location(Double.NaN,0)); }
 @Test void repositoryRoundTrip() { var d=driver("D",2);assertEquals("D",new DriverRepository(db).findById(d.id()).orElseThrow().name()); }
 @Test void rejectsDuplicatePlateAndRollsBack() { driver("D",0);assertThrows(IllegalStateException.class,()->driver("D",2));assertEquals(1,service.drivers().size()); }
 @Test void onlineStatus() { var d=driver("D",0);service.setOnline(d.id(),false);assertEquals(DriverStatus.OFFLINE,service.drivers().get(0).status());service.setOnline(d.id(),true);assertEquals(DriverStatus.AVAILABLE,service.drivers().get(0).status()); }
}

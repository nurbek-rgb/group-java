package kz.taxi;
import kz.taxi.model.*;
import kz.taxi.pricing.*;
import kz.taxi.service.ReportService;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;
class PricingReportTest extends Fixture {
 @Test void standardFare() {assertEquals(new BigDecimal("1100.00"),new StandardPricing().calculate(Tariff.ECONOMY,new BigDecimal("5"),BigDecimal.TEN));}
 @Test void demandChangesSurgeWithCap() {assertEquals(new BigDecimal("2.00"),SurgePricing.forDemand(4,2));assertEquals(new BigDecimal("3.00"),SurgePricing.forDemand(100,0));assertEquals(BigDecimal.ONE,SurgePricing.forDemand(0,2));}
 @Test void surgeFare() {assertEquals(new BigDecimal("2200.00"),new SurgePricing(new BigDecimal("2")).calculate(Tariff.ECONOMY,new BigDecimal("5"),BigDecimal.TEN));}
 @Test void ratingRecordedOnce() {var t=completed();service.rate(t.id(),5);assertEquals(5,service.trip(t.id()).rating());assertThrows(IllegalStateException.class,()->service.rate(t.id(),4));assertThrows(IllegalArgumentException.class,()->service.rate(t.id(),6));}
 @Test void dailyReportGroupsAndSums() {var t=completed();service.rate(t.id(),4);var r=new ReportService(service).daily(t.completedAt().atZone(ZoneOffset.UTC).toLocalDate());assertEquals(1L,r.tripsByTariff().get("ECONOMY"));assertEquals(t.price(),r.drivers().get(0).income());assertEquals(4,r.drivers().get(0).averageRating());}
 @Test void exportsCsv() throws Exception {var t=completed();var file=temp.resolve("reports/daily.csv");new ReportService(service).exportCsv(file,t.completedAt().atZone(ZoneOffset.UTC).toLocalDate());assertTrue(Files.readString(file).contains("income_kzt"));assertTrue(Files.readString(file).contains("1100.00"));}
 @Test void dataSurvivesReopen() {completed();db.close();db=new kz.taxi.repository.Database(temp.resolve("test.db"));service=new kz.taxi.service.DispatchService(db);assertEquals(1,service.trips().size());assertEquals(TripStatus.COMPLETED,service.trips().get(0).status());}
}

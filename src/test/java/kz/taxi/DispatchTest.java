package kz.taxi;
import kz.taxi.model.*;
import kz.taxi.service.*;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
class DispatchTest extends Fixture {
 @Test void nearestDriver() { driver("Far",10);var near=driver("Near",1);assertEquals(near.id(),service.tryAssign(order().id()).orElseThrow().driverId()); }
 @Test void noDriverKeepsOrderWaiting() {var o=order();assertTrue(service.tryAssign(o.id()).isEmpty());assertEquals(OrderStatus.WAITING,service.order(o.id()).status());}
 @Test void lifecycleReleasesDriverAtDestination() {var t=completed();assertEquals(TripStatus.COMPLETED,t.status());assertEquals(new Location(3,4),service.drivers().get(0).location());assertEquals(DriverStatus.AVAILABLE,service.drivers().get(0).status());}
 @Test void cannotStartWithoutAcceptance() {driver("D",0);var t=service.tryAssign(order().id()).orElseThrow();assertThrows(IllegalStateException.class,()->service.start(t.id()));}
 @Test void cancelsAssignedOrder() {driver("D",0);var o=order();service.tryAssign(o.id());service.cancel(o.id());assertEquals(OrderStatus.CANCELLED,service.order(o.id()).status());assertEquals(DriverStatus.AVAILABLE,service.drivers().get(0).status());}
 @Test void timeoutReassignsToNextDriver() {var first=driver("First",0);var second=driver("Second",5);var o=order();service.tryAssign(o.id());var later=new DispatchService(db,Clock.offset(Clock.systemUTC(),Duration.ofMinutes(1)),Duration.ofSeconds(30));assertEquals(1,later.expireOffers());assertEquals(second.id(),later.tryAssign(o.id()).orElseThrow().driverId());assertEquals(DriverStatus.OFFLINE,service.drivers().stream().filter(d->d.id()==first.id()).findFirst().orElseThrow().status());}
 @Test void hundredConcurrentOrdersReserveOnlyOneDriver() throws Exception {
  driver("Only",0);var orders=new ArrayList<RideOrder>();for(int i=0;i<100;i++)orders.add(order());
  var pool=Executors.newFixedThreadPool(100);var gate=new CountDownLatch(1);var futures=new ArrayList<Future<Boolean>>();
  try {for(var o:orders)futures.add(pool.submit(()->{gate.await();return service.tryAssign(o.id()).isPresent();}));gate.countDown();int assigned=0;for(var f:futures)if(f.get(20,TimeUnit.SECONDS))assigned++;assertEquals(1,assigned);assertEquals(1,service.trips().size());}finally{pool.shutdownNow();assertTrue(pool.awaitTermination(5,TimeUnit.SECONDS));}
 }
 @Test void queueWorkersProcessWaitingOrder() throws Exception {driver("D",0);var o=order();try(var dispatcher=new OrderDispatcher(service,3)){dispatcher.enqueue(o.id());long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);while(service.order(o.id()).status()==OrderStatus.WAITING&&System.nanoTime()<deadline){dispatcher.checkHealth();Thread.sleep(10);}assertEquals(OrderStatus.ASSIGNED,service.order(o.id()).status());}}
}

package kz.taxi.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import kz.taxi.model.*;

/** Low-level CRUD. Application state transitions must use DispatchService. */
public final class DriverRepository extends JdbcRepository<Driver> {

    public DriverRepository(Database db) { super(db, "drivers", DriverRepository::map); }
    public static Driver map(ResultSet rs) throws SQLException {
        return new Driver(rs.getLong("id"), rs.getString("name"), new Location(rs.getDouble("x"), rs.getDouble("y")),
                new Vehicle(rs.getString("model"), rs.getString("plate"), rs.getString("tariff")), DriverStatus.valueOf(rs.getString("status")));
    }
    @Override public void save(Driver driver) {
        db.update("""
                INSERT INTO drivers(id,name,x,y,model,plate,tariff,status) VALUES(?,?,?,?,?,?,?,?)
                ON CONFLICT(id) DO UPDATE SET name=excluded.name,x=excluded.x,y=excluded.y,model=excluded.model,
                  plate=excluded.plate,tariff=excluded.tariff,status=excluded.status
                """, driver.id(), driver.name(), driver.location().x(), driver.location().y(),
                driver.vehicle().model(), driver.vehicle().plate(), driver.vehicle().tariff(), driver.status().name());
    }
}

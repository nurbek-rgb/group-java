package kz.taxi.repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Shared typed SQL operations; table names are restricted, values use parameters. */
public abstract class JdbcRepository<T> implements Repository<T> {
    protected final Database db;
    private final String table;
    private final Database.RowMapper<T> mapper;

    protected JdbcRepository(Database db, String table, Database.RowMapper<T> mapper) {
        if (!Set.of("drivers", "orders").contains(table)) throw new IllegalArgumentException("Unknown table");
        this.db = db;
        this.table = table;
        this.mapper = mapper;
    }

    @Override public Optional<T> findById(long id) {
        return db.query("SELECT * FROM " + table + " WHERE id=?", mapper, id).stream().findFirst();
    }
    @Override public List<T> findAll() { return db.query("SELECT * FROM " + table + " ORDER BY id", mapper); }
    @Override public boolean delete(long id) { return db.update("DELETE FROM " + table + " WHERE id=?", id) > 0; }
}

package com.cloroapp;

import java.sql.DriverManager;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MigrationTest {
    @Test void upgradesExistingAccountsWithoutReseedingOrChangingRoles() throws Exception {
        var url = "jdbc:h2:mem:upgrade;MODE=MySQL;DB_CLOSE_DELAY=-1";
        Flyway.configure().dataSource(url, "sa", "").target("1").load().migrate();
        try (var db = DriverManager.getConnection(url, "sa", ""); var statement = db.createStatement()) {
            statement.executeUpdate("""
                INSERT INTO accounts(id,email,display_name,role_name,farms,password_hash)
                VALUES('original','old@example.invalid','Original','Supervisor','F2','previous-hash')
                """);
            Flyway.configure().dataSource(url, "sa", "").load().migrate();
            try (var row = statement.executeQuery("SELECT * FROM accounts WHERE id='original'")) {
                assertTrue(row.next());
                assertEquals("Supervisor", row.getString("role_name"));
                assertEquals("F2", row.getString("farms"));
                assertEquals("previous-hash", row.getString("password_hash"));
                assertTrue(row.getBoolean("enabled"));
                assertNull(row.getString("reset_hash"));
                assertEquals(0L, row.getLong("session_version"));
            }
            assertThrows(java.sql.SQLException.class,
                () -> statement.executeUpdate("UPDATE accounts SET role_name='Otro'"));
        }
    }
}

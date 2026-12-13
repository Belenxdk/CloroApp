package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

// V1 dejó el CHECK sin nombre. Cada motor genera un identificador diferente.
public class V2__AccountAccess extends BaseJavaMigration {
    @Override public void migrate(Context context) throws Exception {
        var db = context.getConnection();
        boolean mysql = db.getMetaData().getDatabaseProductName().equals("MySQL");
        String schema = mysql ? "DATABASE()" : "CURRENT_SCHEMA()";
        try (var statement = db.createStatement()) {
            String name;
            try (var rows = statement.executeQuery("""
                    SELECT constraint_name FROM information_schema.table_constraints
                    WHERE LOWER(table_name)='accounts' AND constraint_type='CHECK' AND table_schema=
                    """ + schema)) {
                if (!rows.next()) throw new IllegalStateException("Falta el CHECK de roles de V1");
                name = rows.getString(1);
                if (rows.next() || !name.matches("[A-Za-z0-9_]+")) {
                    throw new IllegalStateException("Restricción de roles ambigua");
                }
            }
            statement.execute("ALTER TABLE accounts DROP " + (mysql ? "CHECK " : "CONSTRAINT ") + name);
            statement.execute("""
                ALTER TABLE accounts ADD CONSTRAINT valid_role
                CHECK (role_name IN ('Operario','Supervisor','Jefatura','Administrador'))
                """);
            statement.execute("ALTER TABLE accounts ADD enabled BOOLEAN DEFAULT TRUE NOT NULL");
            statement.execute("ALTER TABLE accounts ADD session_version BIGINT DEFAULT 0 NOT NULL");
        }
    }
}

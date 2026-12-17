package io.github.veekays843.procurement.infrastructure.tenancy;

import org.springframework.jdbc.datasource.DelegatingDataSource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Writes the current {@link TenantScope} into PostgreSQL session settings each time a
 * connection leaves the pool. Both settings are overwritten on every checkout, so a value
 * can never leak from one request to the next through a reused connection. The
 * row-level security policies in V1__schema.sql read these settings.
 */
public class TenantAwareDataSource extends DelegatingDataSource {

    private static final String BIND =
            "select set_config('app.current_tenant_id', ?, false), set_config('app.rls_bypass', ?, false)";

    public TenantAwareDataSource(DataSource target) {
        super(target);
    }

    @Override
    public Connection getConnection() throws SQLException {
        return bind(super.getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return bind(super.getConnection(username, password));
    }

    private static Connection bind(Connection connection) throws SQLException {
        TenantScope.Scope scope = TenantScope.current();
        try (PreparedStatement statement = connection.prepareStatement(BIND)) {
            statement.setString(1, scope != null && scope.tenantId() != null ? scope.tenantId().toString() : "");
            statement.setString(2, scope != null && scope.bypass() ? "on" : "off");
            statement.execute();
            return connection;
        } catch (SQLException | RuntimeException e) {
            connection.close();
            throw e;
        }
    }
}

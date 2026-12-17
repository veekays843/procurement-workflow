package io.github.veekays843.procurement.infrastructure.persistence;

import io.github.veekays843.procurement.domain.Actor;
import io.github.veekays843.procurement.domain.Repositories.AuditLog;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Inserts audit events. The database role this application uses has no UPDATE or DELETE
 * privilege on audit_events, so the trail cannot be rewritten from here.
 */
@Component
class JdbcAuditLog implements AuditLog {

    private final JdbcTemplate jdbc;

    JdbcAuditLog(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void record(Actor actor, String action, String entityType, UUID entityId, String detail) {
        jdbc.update("""
                insert into audit_events (organization_id, actor, action, entity_type, entity_id, detail)
                values (?, ?, ?, ?, ?, ?)
                """, actor.organizationId(), actor.username(), action, entityType, entityId, detail);
    }
}

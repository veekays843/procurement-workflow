package io.github.veekays843.procurement.infrastructure.persistence;

import io.github.veekays843.procurement.domain.Repositories.DocumentNumbers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Numbers documents per organisation and prefix with one atomic upsert. The row lock it
 * takes is held until the transaction ends, so concurrent requests get distinct numbers,
 * and a rolled-back transaction gives its number back.
 */
@Component
class JdbcDocumentNumbers implements DocumentNumbers {

    private static final String NEXT = """
            insert into document_sequences (organization_id, prefix, next_value) values (?, ?, 2)
            on conflict (organization_id, prefix)
            do update set next_value = document_sequences.next_value + 1
            returning next_value - 1
            """;

    private final JdbcTemplate jdbc;

    JdbcDocumentNumbers(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String next(UUID organizationId, String prefix) {
        Long value = jdbc.queryForObject(NEXT, Long.class, organizationId, prefix);
        return "%s-%06d".formatted(prefix, value);
    }
}

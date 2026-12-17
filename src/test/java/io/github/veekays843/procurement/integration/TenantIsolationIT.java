package io.github.veekays843.procurement.integration;

import com.jayway.jsonpath.JsonPath;
import io.github.veekays843.procurement.infrastructure.tenancy.TenantScope;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Proves that isolation is enforced by PostgreSQL itself, not only by application code:
 * the raw SQL below has no organisation filter, and still sees only the current tenant.
 */
class TenantIsolationIT extends IntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    @AfterEach
    void clearScope() {
        TenantScope.clear();
    }

    @Test
    void anotherOrganisationCannotReadARequisitionThroughTheApi() throws Exception {
        String id = createRequisition("nw.requester", 1, 1_000);

        getAs("cs.requester", "/api/requisitions/" + id).andExpect(status().isNotFound());
        getAs("cs.requester", "/api/requisitions")
                .andExpect(jsonPath("$[*].id", everyItem(not(id))));
    }

    @Test
    void databaseHidesOtherOrganisationsRowsEvenFromUnfilteredSql() throws Exception {
        UUID id = UUID.fromString(createRequisition("nw.requester", 1, 1_000));
        String sql = "select count(*) from requisitions where id = ?";

        TenantScope.set(NORTHWIND);
        assertThat(jdbc.queryForObject(sql, Integer.class, id)).isEqualTo(1);

        TenantScope.set(CONTOSO);
        assertThat(jdbc.queryForObject(sql, Integer.class, id)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from requisition_lines where requisition_id = ?",
                Integer.class, id)).isZero();

        TenantScope.clear();
        assertThat(jdbc.queryForObject(sql, Integer.class, id)).isZero();
    }

    @Test
    void databaseRefusesWritesIntoAnotherOrganisation() {
        TenantScope.set(CONTOSO);
        assertThatThrownBy(() -> jdbc.update("""
                insert into requisitions (id, organization_id, number, title, requested_by, status, version, created_at)
                values (gen_random_uuid(), ?, 'PR-999999', 'Sneaky', 'cs.requester', 'DRAFT', 0, now())
                """, NORTHWIND))
                .isInstanceOf(DataAccessException.class)
                .rootCause().hasMessageContaining("violates row-level security policy");
    }

    @Test
    void auditTrailIsAppendOnly() throws Exception {
        createRequisition("nw.requester", 1, 1_000);
        TenantScope.set(NORTHWIND);

        assertThat(jdbc.queryForObject("select count(*) from audit_events", Integer.class)).isPositive();
        assertThatThrownBy(() -> jdbc.update("update audit_events set actor = 'someone else'"))
                .isInstanceOf(DataAccessException.class)
                .rootCause().hasMessageContaining("permission denied");
        assertThatThrownBy(() -> jdbc.update("delete from audit_events"))
                .isInstanceOf(DataAccessException.class)
                .rootCause().hasMessageContaining("permission denied");
    }

    @Test
    void numberingIsPerOrganisation() throws Exception {
        String body = postAs("cs.requester", "/api/requisitions", """
                {"title": "Chalk", "lines": [{"description": "Chalk box", "quantity": 1, "unitPriceCents": 300}]}
                """).andReturn().getResponse().getContentAsString();
        String contosoNumber = JsonPath.read(body, "$.number");

        TenantScope.set(CONTOSO);
        Integer contosoCount = jdbc.queryForObject("select count(*) from requisitions", Integer.class);
        assertThat(contosoNumber).isEqualTo("PR-%06d".formatted(contosoCount));
    }
}

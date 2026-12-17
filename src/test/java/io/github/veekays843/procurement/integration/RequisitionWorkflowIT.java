package io.github.veekays843.procurement.integration;

import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;

/** The requisition-to-purchase-order flow through the real HTTP API and database. */
class RequisitionWorkflowIT extends IntegrationTest {

    @Test
    void requisitionIsApprovedLevelByLevelThenOrdered() throws Exception {
        // 10 x USD 150.00 = USD 1,500.00: needs a manager, then finance (from USD 1,000).
        String id = createRequisition("nw.requester", 10, 15_000);

        postAs("nw.requester", "/api/requisitions/" + id + "/submit", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.totalCents").value(150_000))
                .andExpect(jsonPath("$.approvals", hasSize(2)))
                .andExpect(jsonPath("$.approvals[0].requiredRole").value("MANAGER"))
                .andExpect(jsonPath("$.approvals[1].requiredRole").value("FINANCE"));

        postAs("nw.manager", "/api/requisitions/" + id + "/approve", "{\"comment\": \"Within budget\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        postAs("nw.finance", "/api/requisitions/" + id + "/approve", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        postAs("nw.buyer", "/api/requisitions/" + id + "/purchase-order", "{\"supplierName\": \"Harare Office Supplies\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.number", matchesPattern("PO-\\d{6}")))
                .andExpect(jsonPath("$.totalCents").value(150_000));

        getAs("nw.requester", "/api/requisitions/" + id)
                .andExpect(jsonPath("$.status").value("ORDERED"));

        // Ordering twice is refused.
        postAs("nw.buyer", "/api/requisitions/" + id + "/purchase-order", "{\"supplierName\": \"Another supplier\"}")
                .andExpect(status().isConflict());
    }

    @Test
    void smallRequisitionNeedsOnlyTheManager() throws Exception {
        String id = createRequisition("nw.requester", 2, 2_500);

        postAs("nw.requester", "/api/requisitions/" + id + "/submit", null)
                .andExpect(jsonPath("$.approvals", hasSize(1)));
        postAs("nw.manager", "/api/requisitions/" + id + "/approve", null)
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void returnedRequisitionCanBeEditedAndResubmitted() throws Exception {
        String id = createRequisition("nw.requester", 10, 15_000);
        postAs("nw.requester", "/api/requisitions/" + id + "/submit", null);

        postAs("nw.manager", "/api/requisitions/" + id + "/return", "{\"comment\": \"Order fewer boxes\"}")
                .andExpect(jsonPath("$.status").value("RETURNED"));

        putAs("nw.requester", "/api/requisitions/" + id, """
                {"title": "Office supplies", "lines": [
                  {"description": "Printer paper (box)", "quantity": 4, "unitPriceCents": 15000}]}
                """).andExpect(status().isOk());

        // USD 600.00 is below the finance threshold, so the new chain has one level.
        postAs("nw.requester", "/api/requisitions/" + id + "/submit", null)
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.approvals", hasSize(1)));
    }

    @Test
    void nobodyApprovesTheirOwnRequisition() throws Exception {
        String id = createRequisition("nw.manager", 1, 5_000);
        postAs("nw.manager", "/api/requisitions/" + id + "/submit", null);

        postAs("nw.manager", "/api/requisitions/" + id + "/approve", null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("You cannot approve your own requisition"));
    }

    @Test
    void approverMustHoldTheRoleForTheCurrentLevel() throws Exception {
        String id = createRequisition("nw.requester", 10, 15_000);
        postAs("nw.requester", "/api/requisitions/" + id + "/submit", null);

        // Level 1 needs MANAGER; finance cannot skip ahead.
        postAs("nw.finance", "/api/requisitions/" + id + "/approve", null)
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyProcurementOfficersIssuePurchaseOrders() throws Exception {
        String id = createRequisition("nw.requester", 1, 5_000);
        postAs("nw.requester", "/api/requisitions/" + id + "/submit", null);
        postAs("nw.manager", "/api/requisitions/" + id + "/approve", null);

        postAs("nw.manager", "/api/requisitions/" + id + "/purchase-order", "{\"supplierName\": \"Supplier\"}")
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidInputIsRejectedWithProblemDetails() throws Exception {
        postAs("nw.requester", "/api/requisitions", "{\"title\": \"\", \"lines\": []}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void apiRequiresAValidToken() throws Exception {
        mvc.perform(get("/api/requisitions")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/requisitions").header("Authorization", "Bearer not-a-token"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/token").with(httpBasic("nw.requester", "wrong-password")))
                .andExpect(status().isUnauthorized());
    }
}

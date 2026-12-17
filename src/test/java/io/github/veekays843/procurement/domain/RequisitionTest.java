package io.github.veekays843.procurement.domain;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Business rules of the requisition, tested without Spring or a database. */
class RequisitionTest {

    private static final UUID ORG = UUID.randomUUID();
    private static final Actor REQUESTER = new Actor("ann", ORG, Set.of(Role.REQUESTER));
    private static final Actor MANAGER = new Actor("ben", ORG, Set.of(Role.MANAGER));
    private static final Actor FINANCE = new Actor("cat", ORG, Set.of(Role.FINANCE));
    private static final Actor BUYER = new Actor("dan", ORG, Set.of(Role.PROCUREMENT_OFFICER));

    private static final List<ApprovalRule> RULES = List.of(
            new ApprovalRule(ORG, 2, Role.FINANCE, 100_000),
            new ApprovalRule(ORG, 1, Role.MANAGER, 0));

    private static Requisition requisitionOf(long totalCents) {
        return new Requisition(ORG, "PR-000001", "Laptops", "ann",
                List.of(new LineItem("Item", 1, totalCents)));
    }

    @Test
    void chainDependsOnTheTotalAndRunsInLevelOrder() {
        assertThat(ApprovalRule.chainFor(RULES, 99_999)).extracting(ApprovalRule::requiredRole)
                .containsExactly(Role.MANAGER);
        assertThat(ApprovalRule.chainFor(RULES, 100_000)).extracting(ApprovalRule::requiredRole)
                .containsExactly(Role.MANAGER, Role.FINANCE);
    }

    @Test
    void approvedOnlyWhenEveryLevelHasApproved() {
        Requisition r = requisitionOf(150_000);
        r.submit(REQUESTER, RULES);

        r.approve(MANAGER, null);
        assertThat(r.status()).isEqualTo(Requisition.Status.SUBMITTED);
        assertThat(r.currentStep()).get().extracting(ApprovalStep::requiredRole).isEqualTo(Role.FINANCE);

        r.approve(FINANCE, null);
        assertThat(r.status()).isEqualTo(Requisition.Status.APPROVED);
    }

    @Test
    void noApplicableRulesMeansApprovedOnSubmit() {
        Requisition r = requisitionOf(500);
        r.submit(REQUESTER, List.of());
        assertThat(r.status()).isEqualTo(Requisition.Status.APPROVED);
    }

    @Test
    void cannotSubmitWithoutLines() {
        Requisition r = new Requisition(ORG, "PR-000002", "Empty", "ann", List.of());
        assertThatThrownBy(() -> r.submit(REQUESTER, RULES))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("at least one line");
    }

    @Test
    void returningRequiresACommentAndReopensForEditing() {
        Requisition r = requisitionOf(10_000);
        r.submit(REQUESTER, RULES);

        assertThatThrownBy(() -> r.returnForChanges(MANAGER, " "))
                .isInstanceOf(DomainException.class);

        r.returnForChanges(MANAGER, "Need a quote");
        assertThat(r.status()).isEqualTo(Requisition.Status.RETURNED);

        r.edit(REQUESTER, "Laptops (revised)", List.of(new LineItem("Item", 1, 9_000)));
        r.submit(REQUESTER, RULES);
        assertThat(r.steps()).allMatch(s -> s.status() == ApprovalStep.Status.PENDING);
    }

    @Test
    void submittedRequisitionCannotBeEdited() {
        Requisition r = requisitionOf(10_000);
        r.submit(REQUESTER, RULES);
        assertThatThrownBy(() -> r.edit(REQUESTER, "Changed", r.lines()))
                .isInstanceOf(DomainException.class)
                .extracting(e -> ((DomainException) e).kind())
                .isEqualTo(DomainException.Kind.CONFLICT);
    }

    @Test
    void rejectedIsFinal() {
        Requisition r = requisitionOf(10_000);
        r.submit(REQUESTER, RULES);
        r.reject(MANAGER, "Not needed");

        assertThatThrownBy(() -> r.approve(MANAGER, null)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> r.submit(REQUESTER, RULES)).isInstanceOf(DomainException.class);
    }

    @Test
    void purchaseOrderOnlyFromApprovedRequisitionAndOnlyOnce() {
        Requisition r = requisitionOf(10_000);
        assertThatThrownBy(() -> PurchaseOrder.issue(r, "PO-000001", "Supplier", BUYER))
                .isInstanceOf(DomainException.class);

        r.submit(REQUESTER, RULES);
        r.approve(MANAGER, null);
        PurchaseOrder po = PurchaseOrder.issue(r, "PO-000001", "Supplier", BUYER);

        assertThat(po.totalCents()).isEqualTo(10_000);
        assertThat(r.status()).isEqualTo(Requisition.Status.ORDERED);
        assertThatThrownBy(() -> PurchaseOrder.issue(r, "PO-000002", "Supplier", BUYER))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void lineTotalsUseIntegerCentsAndRejectBadInput() {
        assertThat(new LineItem("Pen", 3, 125).totalCents()).isEqualTo(375);
        assertThatThrownBy(() -> new LineItem("Pen", 0, 125)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> new LineItem("Pen", 1, -1)).isInstanceOf(DomainException.class);
    }
}

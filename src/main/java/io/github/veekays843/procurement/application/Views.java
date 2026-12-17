package io.github.veekays843.procurement.application;

import io.github.veekays843.procurement.domain.ApprovalStep;
import io.github.veekays843.procurement.domain.LineItem;
import io.github.veekays843.procurement.domain.PurchaseOrder;
import io.github.veekays843.procurement.domain.Requisition;
import io.github.veekays843.procurement.domain.Role;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Read models returned by the services. Built inside the transaction, so nothing loads lazily later. */
public final class Views {

    private Views() {
    }

    public record LineView(String description, int quantity, long unitPriceCents, long totalCents) {
        static LineView of(LineItem line) {
            return new LineView(line.description(), line.quantity(), line.unitPriceCents(), line.totalCents());
        }
    }

    public record StepView(int level, Role requiredRole, ApprovalStep.Status status,
                           String decidedBy, Instant decidedAt, String comment) {
        static StepView of(ApprovalStep s) {
            return new StepView(s.level(), s.requiredRole(), s.status(), s.decidedBy(), s.decidedAt(), s.comment());
        }
    }

    public record RequisitionView(UUID id, String number, String title, String requestedBy,
                                  Requisition.Status status, long totalCents, List<LineView> lines,
                                  List<StepView> approvals, Instant createdAt) {
        static RequisitionView of(Requisition r) {
            return new RequisitionView(r.id(), r.number(), r.title(), r.requestedBy(), r.status(), r.totalCents(),
                    r.lines().stream().map(LineView::of).toList(),
                    r.steps().stream().map(StepView::of).toList(),
                    r.createdAt());
        }
    }

    public record PurchaseOrderView(UUID id, String number, UUID requisitionId, String supplierName,
                                    PurchaseOrder.Status status, long totalCents, List<LineView> lines,
                                    String issuedBy, Instant issuedAt) {
        static PurchaseOrderView of(PurchaseOrder po) {
            return new PurchaseOrderView(po.id(), po.number(), po.requisitionId(), po.supplierName(), po.status(),
                    po.totalCents(), po.lines().stream().map(LineView::of).toList(), po.issuedBy(), po.issuedAt());
        }
    }
}

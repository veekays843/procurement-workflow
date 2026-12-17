package io.github.veekays843.procurement.application;

import io.github.veekays843.procurement.application.Views.PurchaseOrderView;
import io.github.veekays843.procurement.domain.Actor;
import io.github.veekays843.procurement.domain.DomainException;
import io.github.veekays843.procurement.domain.PurchaseOrder;
import io.github.veekays843.procurement.domain.Repositories.AuditLog;
import io.github.veekays843.procurement.domain.Repositories.DocumentNumbers;
import io.github.veekays843.procurement.domain.Repositories.PurchaseOrderRepository;
import io.github.veekays843.procurement.domain.Repositories.RequisitionRepository;
import io.github.veekays843.procurement.domain.Requisition;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class PurchaseOrderService {

    private final PurchaseOrderRepository orders;
    private final RequisitionRepository requisitions;
    private final DocumentNumbers numbers;
    private final AuditLog audit;

    public PurchaseOrderService(PurchaseOrderRepository orders, RequisitionRepository requisitions,
                                DocumentNumbers numbers, AuditLog audit) {
        this.orders = orders;
        this.requisitions = requisitions;
        this.numbers = numbers;
        this.audit = audit;
    }

    public PurchaseOrderView issue(Actor actor, UUID requisitionId, String supplierName) {
        Requisition requisition = requisitions.findById(requisitionId)
                .orElseThrow(() -> DomainException.notFound("Requisition"));
        PurchaseOrder order = PurchaseOrder.issue(
                requisition, numbers.next(actor.organizationId(), "PO"), supplierName, actor);
        requisitions.save(requisition);
        orders.save(order);
        audit.record(actor, "PURCHASE_ORDER_ISSUED", "purchase_order", order.id(),
                order.number() + " from " + requisition.number());
        return PurchaseOrderView.of(order);
    }

    @Transactional(readOnly = true)
    public PurchaseOrderView get(UUID id) {
        return PurchaseOrderView.of(orders.findById(id).orElseThrow(() -> DomainException.notFound("Purchase order")));
    }

    @Transactional(readOnly = true)
    public List<PurchaseOrderView> list() {
        return orders.findAllByOrderByIssuedAtDesc().stream().map(PurchaseOrderView::of).toList();
    }
}

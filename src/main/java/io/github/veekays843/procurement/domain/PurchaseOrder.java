package io.github.veekays843.procurement.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** An order issued to a supplier from a fully approved requisition. */
@Entity
@Table(name = "purchase_orders")
public class PurchaseOrder {

    public enum Status { ISSUED }

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @Column(nullable = false, updatable = false)
    private String number;

    @Column(name = "requisition_id", nullable = false, updatable = false)
    private UUID requisitionId;

    @Column(name = "supplier_name", nullable = false)
    private String supplierName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @ElementCollection
    @CollectionTable(name = "purchase_order_lines", joinColumns = @JoinColumn(name = "purchase_order_id"))
    @OrderColumn(name = "position")
    private List<LineItem> lines = new ArrayList<>();

    @Column(name = "issued_by", nullable = false, updatable = false)
    private String issuedBy;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private Instant issuedAt;

    @Version
    private long version;

    protected PurchaseOrder() {
    }

    private PurchaseOrder(Requisition requisition, String number, String supplierName, String issuedBy) {
        this.id = UUID.randomUUID();
        this.organizationId = requisition.organizationId();
        this.number = number;
        this.requisitionId = requisition.id();
        this.supplierName = supplierName.strip();
        this.status = Status.ISSUED;
        this.lines.addAll(requisition.lines());
        this.issuedBy = issuedBy;
        this.issuedAt = Instant.now();
    }

    /**
     * Raises an order for an approved requisition and marks the requisition as ordered,
     * so the same requisition can never be ordered twice.
     */
    public static PurchaseOrder issue(Requisition requisition, String number, String supplierName, Actor actor) {
        if (!actor.has(Role.PROCUREMENT_OFFICER)) {
            throw DomainException.forbidden("Only a procurement officer can issue purchase orders");
        }
        if (supplierName == null || supplierName.isBlank()) {
            throw DomainException.invalid("Supplier name is required");
        }
        requisition.markOrdered();
        return new PurchaseOrder(requisition, number, supplierName, actor.username());
    }

    public long totalCents() {
        return lines.stream().mapToLong(LineItem::totalCents).reduce(0L, Math::addExact);
    }

    public UUID id() { return id; }
    public String number() { return number; }
    public UUID requisitionId() { return requisitionId; }
    public String supplierName() { return supplierName; }
    public Status status() { return status; }
    public List<LineItem> lines() { return List.copyOf(lines); }
    public String issuedBy() { return issuedBy; }
    public Instant issuedAt() { return issuedAt; }
}

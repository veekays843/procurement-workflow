package io.github.veekays843.procurement.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence ports the application layer depends on. Implementations live in
 * infrastructure. None of these queries filter by organisation: PostgreSQL row-level
 * security limits every query to the signed-in user's organisation.
 */
public final class Repositories {

    private Repositories() {
    }

    public interface RequisitionRepository {
        Optional<Requisition> findById(UUID id);

        List<Requisition> findAllByOrderByCreatedAtDesc();

        Requisition save(Requisition requisition);
    }

    public interface PurchaseOrderRepository {
        Optional<PurchaseOrder> findById(UUID id);

        List<PurchaseOrder> findAllByOrderByIssuedAtDesc();

        PurchaseOrder save(PurchaseOrder order);
    }

    public interface ApprovalRuleRepository {
        List<ApprovalRule> findAll();
    }

    /** Gap-free document numbers per organisation, e.g. PR-000001. */
    public interface DocumentNumbers {
        String next(UUID organizationId, String prefix);
    }

    /** Append-only record of who did what. Written in the same transaction as the change. */
    public interface AuditLog {
        void record(Actor actor, String action, String entityType, UUID entityId, String detail);
    }
}

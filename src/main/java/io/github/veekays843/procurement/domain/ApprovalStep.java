package io.github.veekays843.procurement.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * A snapshot of one approval level taken when a requisition is submitted. Snapshotting
 * means later changes to the organisation's rules never alter a chain already in flight.
 */
@Entity
@Table(name = "approval_steps")
public class ApprovalStep {

    public enum Status { PENDING, APPROVED, RETURNED, REJECTED }

    @Id
    private UUID id;

    @Column(nullable = false)
    private int level;

    @Enumerated(EnumType.STRING)
    @Column(name = "required_role", nullable = false)
    private Role requiredRole;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Column(name = "decided_by")
    private String decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    private String comment;

    protected ApprovalStep() {
    }

    ApprovalStep(int level, Role requiredRole) {
        this.id = UUID.randomUUID();
        this.level = level;
        this.requiredRole = requiredRole;
        this.status = Status.PENDING;
    }

    void decide(Status outcome, String actor, String comment) {
        this.status = outcome;
        this.decidedBy = actor;
        this.decidedAt = Instant.now();
        this.comment = comment;
    }

    public int level() {
        return level;
    }

    public Role requiredRole() {
        return requiredRole;
    }

    public Status status() {
        return status;
    }

    public String decidedBy() {
        return decidedBy;
    }

    public Instant decidedAt() {
        return decidedAt;
    }

    public String comment() {
        return comment;
    }
}

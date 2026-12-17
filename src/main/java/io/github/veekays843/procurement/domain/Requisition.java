package io.github.veekays843.procurement.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A request to buy something, and the approval chain it must pass. All state changes go
 * through the methods below, so the rules hold however the requisition is reached.
 *
 * <pre>
 * DRAFT ──submit──▶ SUBMITTED ──approve (last level)──▶ APPROVED ──order──▶ ORDERED
 *   ▲                   │
 *   └──── RETURNED ◀────┤ return for changes (requester edits and resubmits)
 *                       └──reject──▶ REJECTED
 * </pre>
 */
@Entity
@Table(name = "requisitions")
public class Requisition {

    public enum Status { DRAFT, SUBMITTED, RETURNED, APPROVED, REJECTED, ORDERED }

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @Column(nullable = false, updatable = false)
    private String number;

    @Column(nullable = false)
    private String title;

    @Column(name = "requested_by", nullable = false, updatable = false)
    private String requestedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @ElementCollection
    @CollectionTable(name = "requisition_lines", joinColumns = @JoinColumn(name = "requisition_id"))
    @OrderColumn(name = "position")
    private List<LineItem> lines = new ArrayList<>();

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "requisition_id", nullable = false)
    @OrderBy("level")
    private List<ApprovalStep> steps = new ArrayList<>();

    @Version
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Requisition() {
    }

    public Requisition(UUID organizationId, String number, String title, String requestedBy, List<LineItem> lines) {
        this.id = UUID.randomUUID();
        this.organizationId = organizationId;
        this.number = number;
        this.requestedBy = requestedBy;
        this.status = Status.DRAFT;
        this.createdAt = Instant.now();
        setContent(title, lines);
    }

    public void edit(Actor actor, String title, List<LineItem> lines) {
        requireRequester(actor, "edit");
        requireStatus("edited", Status.DRAFT, Status.RETURNED);
        setContent(title, lines);
    }

    /** Snapshots the approval chain that applies to the current total. */
    public void submit(Actor actor, List<ApprovalRule> rules) {
        requireRequester(actor, "submit");
        requireStatus("submitted", Status.DRAFT, Status.RETURNED);
        if (lines.isEmpty()) {
            throw DomainException.invalid("A requisition needs at least one line before it is submitted");
        }
        steps.clear();
        ApprovalRule.chainFor(rules, totalCents())
                .forEach(rule -> steps.add(new ApprovalStep(rule.level(), rule.requiredRole())));
        status = steps.isEmpty() ? Status.APPROVED : Status.SUBMITTED;
    }

    public void approve(Actor actor, String comment) {
        ApprovalStep step = stepActorMayDecide(actor);
        step.decide(ApprovalStep.Status.APPROVED, actor.username(), comment);
        if (currentStep().isEmpty()) {
            status = Status.APPROVED;
        }
    }

    public void returnForChanges(Actor actor, String comment) {
        requireComment(comment, "returning");
        stepActorMayDecide(actor).decide(ApprovalStep.Status.RETURNED, actor.username(), comment);
        status = Status.RETURNED;
    }

    public void reject(Actor actor, String comment) {
        requireComment(comment, "rejecting");
        stepActorMayDecide(actor).decide(ApprovalStep.Status.REJECTED, actor.username(), comment);
        status = Status.REJECTED;
    }

    /** Called when a purchase order is raised from this requisition. */
    void markOrdered() {
        requireStatus("ordered", Status.APPROVED);
        status = Status.ORDERED;
    }

    public long totalCents() {
        return lines.stream().mapToLong(LineItem::totalCents).reduce(0L, Math::addExact);
    }

    /** The first level still waiting for a decision, if the chain is in progress. */
    public Optional<ApprovalStep> currentStep() {
        return steps.stream().filter(s -> s.status() == ApprovalStep.Status.PENDING).findFirst();
    }

    private ApprovalStep stepActorMayDecide(Actor actor) {
        requireStatus("decided on", Status.SUBMITTED);
        if (actor.username().equals(requestedBy)) {
            throw DomainException.forbidden("You cannot approve your own requisition");
        }
        ApprovalStep step = currentStep()
                .orElseThrow(() -> DomainException.conflict("No approval step is pending"));
        if (!actor.has(step.requiredRole())) {
            throw DomainException.forbidden("Level " + step.level() + " needs the " + step.requiredRole() + " role");
        }
        return step;
    }

    private void setContent(String title, List<LineItem> newLines) {
        if (title == null || title.isBlank()) {
            throw DomainException.invalid("Title is required");
        }
        this.title = title.strip();
        this.lines.clear();
        this.lines.addAll(newLines);
    }

    private void requireRequester(Actor actor, String action) {
        if (!actor.username().equals(requestedBy)) {
            throw DomainException.forbidden("Only the requester can " + action + " this requisition");
        }
    }

    private void requireStatus(String action, Status... allowed) {
        for (Status s : allowed) {
            if (status == s) {
                return;
            }
        }
        throw DomainException.conflict("A " + status + " requisition cannot be " + action);
    }

    private static void requireComment(String comment, String action) {
        if (comment == null || comment.isBlank()) {
            throw DomainException.invalid("A comment is required when " + action + " a requisition");
        }
    }

    public UUID id() { return id; }
    public UUID organizationId() { return organizationId; }
    public String number() { return number; }
    public String title() { return title; }
    public String requestedBy() { return requestedBy; }
    public Status status() { return status; }
    public List<LineItem> lines() { return List.copyOf(lines); }
    public List<ApprovalStep> steps() { return List.copyOf(steps); }
    public Instant createdAt() { return createdAt; }
}

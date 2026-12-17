package io.github.veekays843.procurement.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * One level of an organisation's approval chain: "from this amount upwards, someone with
 * this role must approve at this level". Organisations configure rules as data.
 */
@Entity
@Table(name = "approval_rules")
public class ApprovalRule {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(nullable = false)
    private int level;

    @Enumerated(EnumType.STRING)
    @Column(name = "required_role", nullable = false)
    private Role requiredRole;

    @Column(name = "min_amount_cents", nullable = false)
    private long minAmountCents;

    protected ApprovalRule() {
    }

    public ApprovalRule(UUID organizationId, int level, Role requiredRole, long minAmountCents) {
        this.id = UUID.randomUUID();
        this.organizationId = organizationId;
        this.level = level;
        this.requiredRole = requiredRole;
        this.minAmountCents = minAmountCents;
    }

    /** The rules that apply to a document of this total, in the order they must be approved. */
    public static List<ApprovalRule> chainFor(List<ApprovalRule> rules, long totalCents) {
        return rules.stream()
                .filter(rule -> totalCents >= rule.minAmountCents)
                .sorted(Comparator.comparingInt(ApprovalRule::level))
                .toList();
    }

    public int level() {
        return level;
    }

    public Role requiredRole() {
        return requiredRole;
    }

    public long minAmountCents() {
        return minAmountCents;
    }
}

package io.github.veekays843.procurement.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** One line of a requisition or purchase order. Money is held in integer cents. */
@Embeddable
public record LineItem(
        @Column(nullable = false) String description,
        @Column(nullable = false) int quantity,
        @Column(name = "unit_price_cents", nullable = false) long unitPriceCents) {

    public LineItem {
        if (description == null || description.isBlank()) {
            throw DomainException.invalid("Line description is required");
        }
        if (quantity <= 0) {
            throw DomainException.invalid("Line quantity must be positive");
        }
        if (unitPriceCents < 0) {
            throw DomainException.invalid("Line unit price cannot be negative");
        }
    }

    public long totalCents() {
        return Math.multiplyExact(unitPriceCents, (long) quantity);
    }
}

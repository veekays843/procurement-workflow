package io.github.veekays843.procurement.web;

import io.github.veekays843.procurement.domain.Actor;
import io.github.veekays843.procurement.domain.LineItem;
import io.github.veekays843.procurement.domain.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** Request bodies, validated at the edge before they reach the application layer. */
final class Requests {

    private Requests() {
    }

    record Line(@NotBlank @Size(max = 200) String description,
                @Min(1) int quantity,
                @PositiveOrZero long unitPriceCents) {
        LineItem toLineItem() {
            return new LineItem(description, quantity, unitPriceCents);
        }
    }

    record RequisitionBody(@NotBlank @Size(max = 200) String title,
                           @NotEmpty @Size(max = 100) List<@Valid Line> lines) {
        List<LineItem> lineItems() {
            return lines.stream().map(Line::toLineItem).toList();
        }
    }

    record Decision(@Size(max = 1000) String comment) {
    }

    record IssueOrder(@NotBlank @Size(max = 200) String supplierName) {
    }

    /** The domain's view of the caller, taken from the verified access token. */
    static Actor actor(Jwt jwt) {
        return new Actor(jwt.getSubject(), UUID.fromString(jwt.getClaimAsString("org")),
                jwt.getClaimAsStringList("roles").stream().map(Role::valueOf).collect(Collectors.toSet()));
    }
}

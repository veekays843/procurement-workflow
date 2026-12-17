package io.github.veekays843.procurement.domain;

import java.util.Set;
import java.util.UUID;

/** The signed-in user performing an action, as the domain needs to know them. */
public record Actor(String username, UUID organizationId, Set<Role> roles) {

    public Actor {
        roles = Set.copyOf(roles);
    }

    public boolean has(Role role) {
        return roles.contains(role);
    }
}

package io.github.veekays843.procurement.domain;

/** Fixed catalogue of roles. Organisations assign them to users; they never invent new ones. */
public enum Role {
    REQUESTER,
    MANAGER,
    FINANCE,
    DIRECTOR,
    PROCUREMENT_OFFICER
}

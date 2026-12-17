# 3. Keep business rules in the domain layer; allow JPA mapping annotations there

Status: accepted

## Context

The code is split into `web → application → domain ← infrastructure`. A strict reading keeps the domain free of any framework, which means separate persistence entities and mapping code for every aggregate. For a codebase of this size, that doubles the persistence code without changing behaviour.

## Decision

- All business rules live in domain classes (`Requisition`, `PurchaseOrder`, `ApprovalRule`), which can be unit-tested without Spring or a database.
- Domain classes carry JPA mapping annotations, and nothing else from frameworks: no Spring imports, no repositories, no HTTP.
- Repository and port interfaces are declared in the domain (`Repositories`). Spring Data satisfies them in infrastructure because the method signatures match, so the application layer never depends on Spring Data.
- The domain and application layers throw only `DomainException`; the web layer maps its kind to an HTTP status.

## Consequences

- One class per concept, and the rules are easy to find and test (`RequisitionTest` runs in milliseconds).
- The domain is not fully persistence-agnostic. Moving to another persistence technology would mean adding mapping classes, which is an acceptable cost if it ever happens.

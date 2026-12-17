# 1. Enforce tenant isolation in PostgreSQL, not only in application code

Status: accepted

## Context

Every organisation's requisitions, approvals and orders share the same tables. The usual approach is to add `WHERE organization_id = ?` to every query. One forgotten filter, in a new endpoint, a report or a native query, exposes another organisation's data, and nothing fails loudly when it happens.

## Decision

- Every tenant-owned table has an `organization_id` column and a row-level security policy, created in the same migration as the table.
- Child tables (lines, approval steps) are visible exactly when their parent row is visible.
- The application connects as `procurement_app`, a role that does not own the tables, so the policies always apply to it. Migrations run as the owner.
- On every connection checkout, `TenantAwareDataSource` writes the organisation from the verified access token into a session setting that the policies read. Both settings are overwritten each time, so nothing leaks between requests through the pool.
- The only bypass is the sign-in lookup, which runs before the organisation is known.

## Consequences

- Repository queries carry no organisation filter; the database applies it. A missing filter can no longer leak data.
- `TenantIsolationIT` proves this with raw SQL that has no filter at all.
- Policies must be written for every new table. Writes into another organisation are refused by the policy's `WITH CHECK`.
- Cross-organisation work (for example platform-wide reporting) needs a deliberate, separately reviewed path.

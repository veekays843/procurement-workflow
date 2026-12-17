# 2. Snapshot the approval chain when a requisition is submitted

Status: accepted

## Context

Each organisation configures approval rules as data: "a manager approves everything, finance from USD 1,000, a director from USD 10,000". Rules change over time. If a requisition read the current rules at every decision, changing a rule would silently alter chains already in progress, and the record of who was required to approve would be lost.

## Decision

On submit, the requisition copies the rules that apply to its total into its own `approval_steps`, one row per level, in level order. Decisions are recorded against those steps. Returning a requisition for changes and resubmitting it builds a fresh snapshot from the then-current rules and the new total.

Further rules enforced by the aggregate:

- Levels are decided strictly in order; only someone holding the current level's role may decide it.
- Nobody may decide on their own requisition (separation of duties).
- Returning and rejecting require a comment.

## Consequences

- A requisition's approval history is self-contained and auditable.
- Rule changes take effect for new submissions only, which is what approvers expect.
- The total that triggered each level is implied by the snapshot; if amounts change, the requester must resubmit.

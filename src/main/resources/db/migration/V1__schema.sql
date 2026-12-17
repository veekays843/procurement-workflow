-- Every tenant-owned table carries organization_id and a row-level security policy.
-- The application connects as procurement_app, which is not the table owner, so the
-- policies always apply to it. Migrations run as the owner.

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'procurement_app') THEN
        CREATE ROLE procurement_app LOGIN PASSWORD '${app_password}';
    END IF;
END
$$;

-- The tenant a connection may see, set by the application on every connection checkout.
-- 'app.rls_bypass' is only switched on for the sign-in lookup, before the tenant is known.
CREATE FUNCTION current_tenant_visible(org uuid) RETURNS boolean
    LANGUAGE sql STABLE AS $$
    SELECT org = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid
        OR current_setting('app.rls_bypass', true) = 'on'
$$;

CREATE TABLE organizations (
    id   uuid PRIMARY KEY,
    name text NOT NULL
);

CREATE TABLE users (
    username        text PRIMARY KEY,
    organization_id uuid   NOT NULL REFERENCES organizations (id),
    password_hash   text   NOT NULL,
    roles           text[] NOT NULL
);

CREATE TABLE approval_rules (
    id               uuid PRIMARY KEY,
    organization_id  uuid   NOT NULL REFERENCES organizations (id),
    level            int    NOT NULL CHECK (level > 0),
    required_role    text   NOT NULL,
    min_amount_cents bigint NOT NULL CHECK (min_amount_cents >= 0),
    UNIQUE (organization_id, level)
);

CREATE TABLE document_sequences (
    organization_id uuid   NOT NULL REFERENCES organizations (id),
    prefix          text   NOT NULL,
    next_value      bigint NOT NULL,
    PRIMARY KEY (organization_id, prefix)
);

CREATE TABLE requisitions (
    id              uuid PRIMARY KEY,
    organization_id uuid        NOT NULL REFERENCES organizations (id),
    number          text        NOT NULL,
    title           text        NOT NULL,
    requested_by    text        NOT NULL,
    status          text        NOT NULL,
    version         bigint      NOT NULL,
    created_at      timestamptz NOT NULL,
    UNIQUE (organization_id, number)
);

CREATE TABLE requisition_lines (
    requisition_id   uuid   NOT NULL REFERENCES requisitions (id) ON DELETE CASCADE,
    position         int    NOT NULL,
    description      text   NOT NULL,
    quantity         int    NOT NULL CHECK (quantity > 0),
    unit_price_cents bigint NOT NULL CHECK (unit_price_cents >= 0),
    PRIMARY KEY (requisition_id, position)
);

CREATE TABLE approval_steps (
    id             uuid PRIMARY KEY,
    requisition_id uuid NOT NULL REFERENCES requisitions (id) ON DELETE CASCADE,
    level          int  NOT NULL,
    required_role  text NOT NULL,
    status         text NOT NULL,
    decided_by     text,
    decided_at     timestamptz,
    comment        text
);

CREATE TABLE purchase_orders (
    id              uuid PRIMARY KEY,
    organization_id uuid        NOT NULL REFERENCES organizations (id),
    number          text        NOT NULL,
    requisition_id  uuid        NOT NULL UNIQUE REFERENCES requisitions (id),
    supplier_name   text        NOT NULL,
    status          text        NOT NULL,
    issued_by       text        NOT NULL,
    issued_at       timestamptz NOT NULL,
    version         bigint      NOT NULL,
    UNIQUE (organization_id, number)
);

CREATE TABLE purchase_order_lines (
    purchase_order_id uuid   NOT NULL REFERENCES purchase_orders (id) ON DELETE CASCADE,
    position          int    NOT NULL,
    description       text   NOT NULL,
    quantity          int    NOT NULL,
    unit_price_cents  bigint NOT NULL,
    PRIMARY KEY (purchase_order_id, position)
);

CREATE TABLE audit_events (
    id              bigserial PRIMARY KEY,
    organization_id uuid        NOT NULL REFERENCES organizations (id),
    occurred_at     timestamptz NOT NULL DEFAULT now(),
    actor           text        NOT NULL,
    action          text        NOT NULL,
    entity_type     text        NOT NULL,
    entity_id       uuid        NOT NULL,
    detail          text
);

-- Row-level security -------------------------------------------------------------------

ALTER TABLE organizations ENABLE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON organizations
    USING (current_tenant_visible(id)) WITH CHECK (current_tenant_visible(id));

ALTER TABLE users ENABLE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON users
    USING (current_tenant_visible(organization_id)) WITH CHECK (current_tenant_visible(organization_id));

ALTER TABLE approval_rules ENABLE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON approval_rules
    USING (current_tenant_visible(organization_id)) WITH CHECK (current_tenant_visible(organization_id));

ALTER TABLE document_sequences ENABLE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON document_sequences
    USING (current_tenant_visible(organization_id)) WITH CHECK (current_tenant_visible(organization_id));

ALTER TABLE requisitions ENABLE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON requisitions
    USING (current_tenant_visible(organization_id)) WITH CHECK (current_tenant_visible(organization_id));

ALTER TABLE purchase_orders ENABLE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON purchase_orders
    USING (current_tenant_visible(organization_id)) WITH CHECK (current_tenant_visible(organization_id));

ALTER TABLE audit_events ENABLE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON audit_events
    USING (current_tenant_visible(organization_id)) WITH CHECK (current_tenant_visible(organization_id));

-- Child rows are visible exactly when their parent is: the subquery is itself filtered by
-- the parent's policy.
ALTER TABLE requisition_lines ENABLE ROW LEVEL SECURITY;
CREATE POLICY via_parent ON requisition_lines
    USING (EXISTS (SELECT 1 FROM requisitions r WHERE r.id = requisition_id))
    WITH CHECK (EXISTS (SELECT 1 FROM requisitions r WHERE r.id = requisition_id));

ALTER TABLE approval_steps ENABLE ROW LEVEL SECURITY;
CREATE POLICY via_parent ON approval_steps
    USING (EXISTS (SELECT 1 FROM requisitions r WHERE r.id = requisition_id))
    WITH CHECK (EXISTS (SELECT 1 FROM requisitions r WHERE r.id = requisition_id));

ALTER TABLE purchase_order_lines ENABLE ROW LEVEL SECURITY;
CREATE POLICY via_parent ON purchase_order_lines
    USING (EXISTS (SELECT 1 FROM purchase_orders p WHERE p.id = purchase_order_id))
    WITH CHECK (EXISTS (SELECT 1 FROM purchase_orders p WHERE p.id = purchase_order_id));

-- Privileges ---------------------------------------------------------------------------

GRANT USAGE ON SCHEMA public TO procurement_app;
GRANT SELECT ON organizations, users, approval_rules TO procurement_app;
GRANT SELECT, INSERT, UPDATE ON document_sequences TO procurement_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON requisitions, requisition_lines, approval_steps,
    purchase_orders, purchase_order_lines TO procurement_app;
-- The audit trail is append-only: the application may add events but never change them.
GRANT SELECT, INSERT ON audit_events TO procurement_app;
GRANT USAGE ON SEQUENCE audit_events_id_seq TO procurement_app;

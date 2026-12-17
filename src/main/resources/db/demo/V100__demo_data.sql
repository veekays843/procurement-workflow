-- Demo organisations and users. Loaded only when the 'demo' Flyway location is enabled
-- (see application.yml). Every user's password is "password".

INSERT INTO organizations (id, name) VALUES
    ('11111111-1111-1111-1111-111111111111', 'Northwind Trading'),
    ('22222222-2222-2222-2222-222222222222', 'Contoso Schools');

INSERT INTO users (username, organization_id, password_hash, roles) VALUES
    ('nw.requester', '11111111-1111-1111-1111-111111111111', '$2a$10$3lDJLvI6XilwrE5V7MGQ6.IjlGGjR40a2yME0r.x80lgmmZ43aSiq', '{REQUESTER}'),
    ('nw.manager',   '11111111-1111-1111-1111-111111111111', '$2a$10$3lDJLvI6XilwrE5V7MGQ6.IjlGGjR40a2yME0r.x80lgmmZ43aSiq', '{REQUESTER,MANAGER}'),
    ('nw.finance',   '11111111-1111-1111-1111-111111111111', '$2a$10$3lDJLvI6XilwrE5V7MGQ6.IjlGGjR40a2yME0r.x80lgmmZ43aSiq', '{REQUESTER,FINANCE}'),
    ('nw.director',  '11111111-1111-1111-1111-111111111111', '$2a$10$3lDJLvI6XilwrE5V7MGQ6.IjlGGjR40a2yME0r.x80lgmmZ43aSiq', '{REQUESTER,DIRECTOR}'),
    ('nw.buyer',     '11111111-1111-1111-1111-111111111111', '$2a$10$3lDJLvI6XilwrE5V7MGQ6.IjlGGjR40a2yME0r.x80lgmmZ43aSiq', '{REQUESTER,PROCUREMENT_OFFICER}'),
    ('cs.requester', '22222222-2222-2222-2222-222222222222', '$2a$10$3lDJLvI6XilwrE5V7MGQ6.IjlGGjR40a2yME0r.x80lgmmZ43aSiq', '{REQUESTER}'),
    ('cs.manager',   '22222222-2222-2222-2222-222222222222', '$2a$10$3lDJLvI6XilwrE5V7MGQ6.IjlGGjR40a2yME0r.x80lgmmZ43aSiq', '{REQUESTER,MANAGER}');

-- Northwind: a manager approves everything; finance joins from USD 1,000; a director from USD 10,000.
-- Contoso: a manager alone approves.
INSERT INTO approval_rules (id, organization_id, level, required_role, min_amount_cents) VALUES
    ('a0000000-0000-0000-0000-000000000001', '11111111-1111-1111-1111-111111111111', 1, 'MANAGER',  0),
    ('a0000000-0000-0000-0000-000000000002', '11111111-1111-1111-1111-111111111111', 2, 'FINANCE',  100000),
    ('a0000000-0000-0000-0000-000000000003', '11111111-1111-1111-1111-111111111111', 3, 'DIRECTOR', 1000000),
    ('a0000000-0000-0000-0000-000000000004', '22222222-2222-2222-2222-222222222222', 1, 'MANAGER',  0);

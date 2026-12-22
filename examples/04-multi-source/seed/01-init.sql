CREATE DATABASE export_engine;

\connect shop

CREATE TABLE customers (
    id            INT PRIMARY KEY,
    full_name     TEXT NOT NULL,
    email         TEXT NOT NULL,
    phone         TEXT,
    password_hash TEXT NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL
);

CREATE TABLE orders (
    id          INT PRIMARY KEY,
    customer_id INT NOT NULL REFERENCES customers (id),
    placed_at   TIMESTAMPTZ NOT NULL,
    total       NUMERIC(10, 2) NOT NULL
);

CREATE TABLE order_items (
    id       INT PRIMARY KEY,
    order_id INT NOT NULL REFERENCES orders (id),
    product  TEXT NOT NULL,
    quantity INT NOT NULL
);

INSERT INTO customers VALUES
    (42, 'Ada Lovelace', 'ada@example.org', '+44 20 7946 0000', '$2a$10$demo-hash-not-exported', '2024-03-01T09:00:00Z'),
    (43, 'Alan Turing', 'alan@example.org', NULL, '$2a$10$another-demo-hash', '2024-04-12T14:30:00Z');

INSERT INTO orders VALUES
    (1, 42, '2025-01-15T10:00:00Z', 59.80),
    (2, 42, '2025-02-20T16:45:00Z', 12.50),
    (3, 43, '2025-03-02T08:10:00Z', 99.00);

INSERT INTO order_items VALUES
    (1, 1, 'Notebook', 2),
    (2, 1, 'Fountain pen', 1),
    (3, 2, 'Ink cartridge', 5),
    (4, 3, 'Desk lamp', 1);

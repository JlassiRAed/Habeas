CREATE DATABASE export_engine;

\connect shop

-- national_id and phone are encrypted by the (demo) application with AES-256-GCM:
-- Base64(12-byte IV followed by the ciphertext and its authentication tag).
CREATE TABLE customers (
    id            INT PRIMARY KEY,
    full_name     TEXT NOT NULL,
    email         TEXT NOT NULL,
    national_id   TEXT NOT NULL,
    phone         TEXT,
    password_hash TEXT NOT NULL
);

INSERT INTO customers VALUES
    (42, 'Ada Lovelace', 'ada@example.org', 'AJagWgQGJwMQDejz19+7qVskg9tTLl48qUru3CRoeohrFt69oMOV', 'WN0wYAackmcOwp7eqFjYHJOwmPFpioEFb0uh/lFb+4LyCA6lucFP2KKPkik=', '$2a$10$demo-hash-not-exported'),
    (43, 'Alan Turing', 'alan@example.org', 'MJ5pUxv+9+Jhi/k4eocL8GIqz8YEM8iPRbohV9G5F7hWiyfz2wWZ', NULL, '$2a$10$another-demo-hash');

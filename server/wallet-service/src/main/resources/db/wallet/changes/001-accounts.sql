CREATE TABLE accounts (
    id UUID PRIMARY KEY,
    owner_type TEXT NOT NULL,
    owner_id UUID,
    system_code TEXT,
    balance_minor BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE UNIQUE INDEX uq_accounts_user ON accounts (owner_id) WHERE owner_type = 'USER';

CREATE UNIQUE INDEX uq_accounts_system ON accounts (system_code) WHERE owner_type = 'SYSTEM';

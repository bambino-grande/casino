CREATE TABLE jackpot_pools (
    id UUID PRIMARY KEY,
    code TEXT NOT NULL,
    amount_minor BIGINT NOT NULL,
    seed_minor BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_jackpot_pools_code UNIQUE (code)
);

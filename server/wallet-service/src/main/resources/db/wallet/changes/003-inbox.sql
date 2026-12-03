CREATE TABLE inbox_messages (
    consumer TEXT NOT NULL,
    event_id UUID NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_inbox_messages PRIMARY KEY (consumer, event_id)
);

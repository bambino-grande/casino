CREATE TABLE donations (
    id UUID PRIMARY KEY,
    donor_name TEXT,
    message TEXT,
    show_on_wall BOOLEAN NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_donations_payment FOREIGN KEY (id) REFERENCES payments(id)
);

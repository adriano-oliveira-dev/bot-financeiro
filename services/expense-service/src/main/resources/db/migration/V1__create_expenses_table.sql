CREATE TABLE expenses (
    id UUID PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    category VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    expense_date DATE NOT NULL,
    payment_method VARCHAR(30) NOT NULL,
    whatsapp_message_id VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_expenses_amount_positive CHECK (amount > 0),
    CONSTRAINT uk_expenses_whatsapp_message_id UNIQUE (whatsapp_message_id)
);

CREATE INDEX idx_expenses_user_date
    ON expenses (user_id, expense_date);

CREATE INDEX idx_expenses_user_category_date
    ON expenses (user_id, category, expense_date);

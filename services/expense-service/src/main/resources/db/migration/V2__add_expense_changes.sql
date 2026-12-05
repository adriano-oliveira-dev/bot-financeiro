ALTER TABLE expenses ADD COLUMN deleted_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE expenses ADD COLUMN revision BIGINT NOT NULL DEFAULT 0;

CREATE TABLE expense_change_drafts (
    user_id VARCHAR(64) PRIMARY KEY,
    draft_id UUID NOT NULL,
    expense_id UUID NOT NULL REFERENCES expenses (id),
    revision BIGINT NOT NULL,
    operation VARCHAR(6) NOT NULL CHECK (operation IN ('DELETE', 'EDIT')),
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL
);

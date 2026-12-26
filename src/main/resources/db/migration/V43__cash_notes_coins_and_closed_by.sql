ALTER TABLE cash_register ADD COLUMN opening_notes NUMERIC(10,2);
ALTER TABLE cash_register ADD COLUMN opening_coins NUMERIC(10,2);
ALTER TABLE cash_register ADD COLUMN closing_notes NUMERIC(10,2);
ALTER TABLE cash_register ADD COLUMN closing_coins NUMERIC(10,2);
ALTER TABLE cash_register ADD COLUMN left_notes NUMERIC(10,2);
ALTER TABLE cash_register ADD COLUMN left_coins NUMERIC(10,2);
ALTER TABLE cash_register ADD COLUMN closed_by_id BIGINT REFERENCES users(id);

-- Widen existing decimal/double columns without replacing records or relationships.
ALTER TABLE deals MODIFY COLUMN value DECIMAL(28,8);
ALTER TABLE deal_stage_history MODIFY COLUMN value DECIMAL(28,8);

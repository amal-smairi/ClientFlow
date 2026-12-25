-- Preserve existing legacy opportunities while matching the exact Java amount type.
ALTER TABLE opportunities MODIFY COLUMN amount DECIMAL(28,8);

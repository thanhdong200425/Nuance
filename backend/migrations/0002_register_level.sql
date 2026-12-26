-- 1 = very casual, 2 = casual, 3 = neutral, 4 = work, 5 = formal.
-- NULL = saved before this column existed, or the model gave no level.
ALTER TABLE cards ADD COLUMN register_level INTEGER CHECK (register_level BETWEEN 1 AND 5);

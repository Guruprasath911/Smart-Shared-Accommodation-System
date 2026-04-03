-- ============================================
-- Smart Shared Expense Manager - V2 Schema Updates
-- ============================================

-- 1. Create Categories Table
CREATE TABLE IF NOT EXISTS categories (
    id SERIAL PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE,
    icon VARCHAR(50) NOT NULL -- FontAwesome class or emoji
);

-- 2. Seed Default Categories
INSERT INTO categories (name, icon) VALUES
('Food', 'fa-utensils'),
('Travel', 'fa-plane'),
('Utilities', 'fa-bolt'),
('Rent', 'fa-home'),
('Entertainment', 'fa-film'),
('Health', 'fa-medkit'),
('Shopping', 'fa-shopping-bag'),
('Other', 'fa-question-circle')
ON CONFLICT (name) DO NOTHING;

-- 3. Update Expenses Table to link to Categories
-- We will keep the old string 'category' column for now to avoid breaking existing code immediately,
-- but we add category_id for the new functionality.
ALTER TABLE expenses ADD COLUMN IF NOT EXISTS category_id INT;
ALTER TABLE expenses ADD CONSTRAINT fk_category FOREIGN KEY (category_id) REFERENCES categories(id);

-- Optional: Backfill category_id based on name if possible (Safe to run even if empty)
UPDATE expenses e
SET category_id = c.id
FROM categories c
WHERE e.category = c.name
  AND e.category_id IS NULL;

-- 4. Create Comments Table
CREATE TABLE IF NOT EXISTS comments (
    id SERIAL PRIMARY KEY,
    expense_id INT NOT NULL,
    user_id INT NOT NULL,
    message TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (expense_id) REFERENCES expenses(id) ON DELETE CASCADE,
    FOREIGN KEY (user_id) REFERENCES users(id)
);

-- 5. Create Activity Logs Table
CREATE TABLE IF NOT EXISTS activity_logs (
    id SERIAL PRIMARY KEY,
    user_id INT, -- Can be NULL if system action
    action VARCHAR(50) NOT NULL, -- e.g., 'ADDED_EXPENSE', 'SETTLED_UP'
    details TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id)
);

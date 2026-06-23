-- Seed library members. The kata defines no "create user" endpoint,
-- so members are provisioned here to make borrow/return flows testable.
INSERT INTO users (id, name)
SELECT 1, 'Alice Walker' WHERE NOT EXISTS (SELECT 1 FROM users WHERE id = 1);
INSERT INTO users (id, name)
SELECT 2, 'Bob Stevens' WHERE NOT EXISTS (SELECT 1 FROM users WHERE id = 2);

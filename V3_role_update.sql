-- Rename 'Owner' role to 'Admin'
UPDATE users SET role = 'Admin' WHERE role = 'Owner';

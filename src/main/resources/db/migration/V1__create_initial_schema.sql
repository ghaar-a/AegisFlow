
-- Establish the application schema.
-- Flyway executes this migration as the schema owner.
CREATE SCHEMA aegisflow AUTHORIZATION CURRENT_USER;

-- Runtime access is granted explicitly.
-- The application may use objects in this schema but cannot create or alter them.
GRANT USAGE ON SCHEMA aegisflow TO ${app_role};

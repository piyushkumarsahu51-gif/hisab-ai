-- Null means this user cannot sign in yet
alter table app_user add column password_hash text;

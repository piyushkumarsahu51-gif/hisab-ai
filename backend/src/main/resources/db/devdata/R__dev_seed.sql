insert into app_user (id, phone, name)
values ('00000000-0000-0000-0000-000000000001', '0000000000', 'Dev User')
on conflict do nothing;

insert into business (id, name)
values ('00000000-0000-0000-0000-000000000002', 'Sharma General Store')
on conflict do nothing;

insert into business_member (business_id, user_id, role)
values ('00000000-0000-0000-0000-000000000002',
        '00000000-0000-0000-0000-000000000001', 'OWNER')
on conflict do nothing;

-- Local sign-in for the test data: mobile 0000000000, password hisab-dev-1234
update app_user set password_hash = '$2a$10$wIK8Lbti/FJTTF1cQkkCYeaTafH59b0pN1cOo9Ayr/bM1HstB3Qby'
where id = '00000000-0000-0000-0000-000000000001' and password_hash is null;

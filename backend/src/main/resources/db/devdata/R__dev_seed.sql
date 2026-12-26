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

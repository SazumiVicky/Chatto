create extension if not exists pg_cron;

create table public.sazumi_profiles (
  id uuid primary key default auth.uid() references auth.users on delete cascade,
  username text not null unique check (username ~ '^[a-z0-9_]{3,20}$'),
  name text not null check (char_length(name) between 1 and 40),
  about text not null default '' check (char_length(about) <= 100),
  photo text not null default 'cat:sunrise' check (char_length(photo) <= 200),
  created_at timestamptz not null default now()
);

create table public.sazumi_keys (
  user_id uuid primary key references public.sazumi_profiles on delete cascade,
  registration_id int not null,
  identity_key text not null,
  signed_id int not null,
  signed_key text not null,
  signed_signature text not null,
  kyber_id int not null,
  kyber_key text not null,
  kyber_signature text not null,
  updated_at timestamptz not null default now()
);

create table public.sazumi_one_time_keys (
  user_id uuid not null references public.sazumi_profiles on delete cascade,
  key_id int not null,
  public_key text not null,
  primary key (user_id, key_id)
);

create table public.sazumi_pushes (
  user_id uuid primary key default auth.uid() references public.sazumi_profiles on delete cascade,
  token text not null check (char_length(token) <= 4096)
);

create table public.sazumi_blocks (
  owner uuid not null default auth.uid() references public.sazumi_profiles on delete cascade,
  target uuid not null references public.sazumi_profiles on delete cascade,
  primary key (owner, target)
);

create table public.sazumi_envelopes (
  id uuid primary key default gen_random_uuid(),
  seq bigint generated always as identity,
  sender uuid not null default auth.uid() references public.sazumi_profiles on delete cascade,
  recipient uuid not null references public.sazumi_profiles on delete cascade,
  kind smallint not null,
  body text not null check (char_length(body) <= 100000),
  quiet boolean not null default false,
  created_at timestamptz not null default now()
);

create index sazumi_envelopes_inbox on public.sazumi_envelopes (recipient, seq);
create index sazumi_envelopes_age on public.sazumi_envelopes (created_at);

create function public.sazumi_allowed(sazumi_target uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select not exists (
    select 1 from public.sazumi_blocks
    where owner = sazumi_target and target = auth.uid()
  );
$$;

create function public.sazumi_find(sazumi_username text)
returns table (id uuid, username text, name text, about text, photo text)
language sql stable security definer set search_path = '' as $$
  select p.id, p.username, p.name, p.about, p.photo
  from public.sazumi_profiles p
  where p.username = lower(sazumi_username);
$$;

create function public.sazumi_people(sazumi_ids uuid[])
returns table (id uuid, username text, name text, about text, photo text, identity_key text)
language sql stable security definer set search_path = '' as $$
  select p.id, p.username, p.name, p.about, p.photo, k.identity_key
  from public.sazumi_profiles p
  left join public.sazumi_keys k on k.user_id = p.id
  where p.id = any (sazumi_ids[1:200]);
$$;

create function public.sazumi_publish(sazumi_bundle jsonb) returns void
language plpgsql security definer set search_path = '' as $$
declare
  sazumi_old text;
begin
  if auth.uid() is null then
    raise exception 'not signed in';
  end if;
  select identity_key into sazumi_old from public.sazumi_keys where user_id = auth.uid();
  if sazumi_old is distinct from sazumi_bundle->>'identity_key' then
    delete from public.sazumi_one_time_keys where user_id = auth.uid();
    delete from public.sazumi_envelopes where recipient = auth.uid();
    delete from public.sazumi_pushes where user_id = auth.uid();
  end if;
  insert into public.sazumi_keys values (
    auth.uid(),
    (sazumi_bundle->>'registration_id')::int,
    sazumi_bundle->>'identity_key',
    (sazumi_bundle->>'signed_id')::int,
    sazumi_bundle->>'signed_key',
    sazumi_bundle->>'signed_signature',
    (sazumi_bundle->>'kyber_id')::int,
    sazumi_bundle->>'kyber_key',
    sazumi_bundle->>'kyber_signature',
    now()
  )
  on conflict (user_id) do update set
    registration_id = excluded.registration_id,
    identity_key = excluded.identity_key,
    signed_id = excluded.signed_id,
    signed_key = excluded.signed_key,
    signed_signature = excluded.signed_signature,
    kyber_id = excluded.kyber_id,
    kyber_key = excluded.kyber_key,
    kyber_signature = excluded.kyber_signature,
    updated_at = now();
  insert into public.sazumi_one_time_keys (user_id, key_id, public_key)
  select auth.uid(), (k->>'id')::int, k->>'key'
  from jsonb_array_elements(coalesce(sazumi_bundle->'one_time_keys', '[]'::jsonb)) k
  limit 200
  on conflict do nothing;
end;
$$;

create function public.sazumi_bundle(sazumi_target uuid) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
  sazumi_result jsonb;
  sazumi_once jsonb;
begin
  if auth.uid() is null or not public.sazumi_allowed(sazumi_target) then
    return null;
  end if;
  select to_jsonb(k) into sazumi_result from public.sazumi_keys k where k.user_id = sazumi_target;
  if sazumi_result is null then
    return null;
  end if;
  delete from public.sazumi_one_time_keys
  where (user_id, key_id) in (
    select user_id, key_id from public.sazumi_one_time_keys
    where user_id = sazumi_target
    order by key_id limit 1 for update skip locked
  )
  returning jsonb_build_object('id', key_id, 'key', public_key) into sazumi_once;
  return sazumi_result || jsonb_build_object('one_time_key', sazumi_once);
end;
$$;

create function public.sazumi_leave() returns void
language sql security definer set search_path = '' as $$
  delete from auth.users where id = auth.uid();
$$;

create function public.sazumi_old_files() returns setof text
language sql stable security definer set search_path = '' as $$
  select name from storage.objects
  where bucket_id = 'sealed'
    and (
      created_at < now() - interval '30 days'
      or ((storage.foldername(name))[2] = 'story' and created_at < now() - interval '24 hours')
    )
  limit 1000;
$$;

revoke execute on all functions in schema public from public, anon;
grant execute on function
  public.sazumi_allowed(uuid), public.sazumi_find(text), public.sazumi_people(uuid[]),
  public.sazumi_publish(jsonb), public.sazumi_bundle(uuid), public.sazumi_leave()
to authenticated;
revoke execute on function public.sazumi_old_files() from authenticated;
grant execute on function public.sazumi_old_files() to service_role;

alter table public.sazumi_profiles enable row level security;
alter table public.sazumi_keys enable row level security;
alter table public.sazumi_one_time_keys enable row level security;
alter table public.sazumi_pushes enable row level security;
alter table public.sazumi_blocks enable row level security;
alter table public.sazumi_envelopes enable row level security;

revoke all on public.sazumi_profiles, public.sazumi_keys, public.sazumi_one_time_keys,
  public.sazumi_pushes, public.sazumi_blocks, public.sazumi_envelopes from anon, authenticated;
grant select, insert, update on public.sazumi_profiles to authenticated;
grant select on public.sazumi_keys, public.sazumi_one_time_keys to authenticated;
grant select, insert, update, delete on public.sazumi_pushes to authenticated;
grant select, insert, delete on public.sazumi_blocks to authenticated;
grant select, delete on public.sazumi_envelopes to authenticated;
grant insert (id, recipient, kind, body, quiet) on public.sazumi_envelopes to authenticated;
grant all on public.sazumi_profiles, public.sazumi_keys, public.sazumi_one_time_keys,
  public.sazumi_pushes, public.sazumi_blocks, public.sazumi_envelopes to service_role;

create policy sazumi_own on public.sazumi_profiles for all to authenticated
  using (id = (select auth.uid())) with check (id = (select auth.uid()));
create policy sazumi_own on public.sazumi_keys for select to authenticated
  using (user_id = (select auth.uid()));
create policy sazumi_own on public.sazumi_one_time_keys for select to authenticated
  using (user_id = (select auth.uid()));
create policy sazumi_own on public.sazumi_pushes for all to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));
create policy sazumi_own on public.sazumi_blocks for all to authenticated
  using (owner = (select auth.uid())) with check (owner = (select auth.uid()));
create policy sazumi_read on public.sazumi_envelopes for select to authenticated
  using (recipient = (select auth.uid()));
create policy sazumi_done on public.sazumi_envelopes for delete to authenticated
  using (recipient = (select auth.uid()));
create policy sazumi_send on public.sazumi_envelopes for insert to authenticated
  with check (sender = (select auth.uid()) and public.sazumi_allowed(recipient));

alter publication supabase_realtime add table public.sazumi_envelopes;

create policy sazumi_live_read on realtime.messages for select to authenticated
  using (
    (extension = 'broadcast' and realtime.topic() = 'inbox:' || (select auth.uid())::text)
    or (extension = 'presence' and realtime.topic() like 'online:%')
  );
create policy sazumi_live_write on realtime.messages for insert to authenticated
  with check (
    (extension = 'broadcast' and realtime.topic() like 'inbox:%')
    or (extension = 'presence' and realtime.topic() = 'online:' || (select auth.uid())::text)
  );

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types) values
  ('sealed', 'sealed', true, 20971520, array['application/octet-stream']),
  ('faces', 'faces', true, 1048576, array['image/jpeg']);

create policy sazumi_file_read on storage.objects for select to authenticated
  using (bucket_id in ('sealed', 'faces') and (storage.foldername(name))[1] = (select auth.uid())::text);
create policy sazumi_file_add on storage.objects for insert to authenticated
  with check (bucket_id in ('sealed', 'faces') and (storage.foldername(name))[1] = (select auth.uid())::text);
create policy sazumi_file_remove on storage.objects for delete to authenticated
  using (bucket_id in ('sealed', 'faces') and (storage.foldername(name))[1] = (select auth.uid())::text);

select cron.schedule('sazumi_clean', '17 * * * *',
  $$delete from public.sazumi_envelopes where created_at < now() - interval '30 days'$$);

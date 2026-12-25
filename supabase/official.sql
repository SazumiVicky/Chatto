alter table public.sazumi_profiles add column if not exists official boolean not null default false;

create or replace function public.sazumi_guard_official() returns trigger
language plpgsql security definer set search_path = '' as $$
declare
  sazumi_official boolean;
  sazumi_username text;
begin
  if auth.uid() is null then
    return new;
  end if;
  select p.official, p.username into sazumi_official, sazumi_username
  from public.sazumi_profiles p where p.id = new.id;
  new.official := coalesce(sazumi_official, false);
  if new.official then
    new.username := sazumi_username;
  elsif new.username = 'chatto' then
    raise exception 'reserved username' using errcode = '23505';
  end if;
  return new;
end;
$$;

revoke execute on function public.sazumi_guard_official() from public, anon, authenticated;

drop trigger if exists sazumi_guard_official on public.sazumi_profiles;
create trigger sazumi_guard_official before insert or update on public.sazumi_profiles
  for each row execute function public.sazumi_guard_official();

drop function if exists public.sazumi_find(text);
create function public.sazumi_find(sazumi_username text)
returns table (id uuid, username text, name text, about text, photo text, official boolean)
language sql stable security definer set search_path = '' as $$
  select p.id, p.username, p.name, p.about, p.photo, p.official
  from public.sazumi_profiles p
  where p.username = lower(sazumi_username);
$$;

drop function if exists public.sazumi_people(uuid[]);
create function public.sazumi_people(sazumi_ids uuid[])
returns table (id uuid, username text, name text, about text, photo text, identity_key text, official boolean)
language sql stable security definer set search_path = '' as $$
  select p.id, p.username, p.name, p.about, p.photo, k.identity_key, p.official
  from public.sazumi_profiles p
  left join public.sazumi_keys k on k.user_id = p.id
  where p.id = any (sazumi_ids[1:200]);
$$;

revoke execute on function public.sazumi_find(text), public.sazumi_people(uuid[]) from public, anon;
grant execute on function public.sazumi_find(text), public.sazumi_people(uuid[]) to authenticated;

notify pgrst, 'reload schema';

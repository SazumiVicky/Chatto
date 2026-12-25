create table if not exists public.sazumi_friends (
  owner uuid not null references public.sazumi_profiles on delete cascade,
  friend uuid not null references public.sazumi_profiles on delete cascade,
  close boolean not null default false,
  primary key (owner, friend)
);

alter table public.sazumi_friends enable row level security;
revoke all on public.sazumi_friends from anon, authenticated;
grant select on public.sazumi_friends to authenticated;
grant all on public.sazumi_friends to service_role;

drop policy if exists sazumi_own on public.sazumi_friends;
create policy sazumi_own on public.sazumi_friends for select to authenticated
  using (owner = (select auth.uid()));

create or replace function public.sazumi_save_friends(sazumi_list jsonb) returns void
language sql security definer set search_path = '' as $$
  insert into public.sazumi_friends (owner, friend, close)
  select auth.uid(), p.id, (f->>'close')::boolean
  from jsonb_array_elements(sazumi_list) f
  join public.sazumi_profiles p on p.id = (f->>'friend')::uuid
  where auth.uid() is not null and p.id <> auth.uid()
  limit 1000
  on conflict (owner, friend) do update set close = excluded.close;
$$;

revoke execute on function public.sazumi_save_friends(jsonb) from public, anon;
grant execute on function public.sazumi_save_friends(jsonb) to authenticated;

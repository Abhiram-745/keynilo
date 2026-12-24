-- Alerts at once, through Google's push service.
--
-- What Google carries is a bell without a note: "look now". The phone then fetches the alert from here by itself. So Google
-- never learns a name, a kind of risk or a time from an alert.

-- The number by which Google finds a guardian's phone. It says nothing about the person. Nobody can read it back.
create table public.push_tokens (
  member_id uuid primary key references public.members on delete cascade,
  token text not null unique check (token ~ '^[A-Za-z0-9_:.-]+$' and char_length(token) between 20 and 1000),
  updated_at timestamptz not null default now()
);
alter table public.push_tokens enable row level security;   -- without a policy, so closed
revoke all on public.push_tokens from public, anon, authenticated;
grant all on public.push_tokens to service_role;

create function public.set_push_token(token text) returns void language plpgsql security definer set search_path = '' as $$
#variable_conflict use_column
begin
  if set_push_token.token is null then
    delete from public.push_tokens where member_id = private.my_id();
  else
    perform private.guarded_family();
    delete from public.push_tokens t where t.token = set_push_token.token and t.member_id <> private.my_id();   -- somebody else used this phone before
    insert into public.push_tokens (member_id, token) values (private.my_id(), set_push_token.token)
      on conflict (member_id) do update set token = excluded.token, updated_at = now();
  end if;
end $$;
revoke all on function public.set_push_token(text) from public, anon, authenticated;
grant execute on function public.set_push_token(text) to authenticated;

create or replace function public.alert_to_send(alert uuid) returns jsonb language sql stable set search_path = '' as $$
  select jsonb_build_object('kind', a.kind, 'name', m.name, 'topic', f.topic,
    'addresses', coalesce((
      select jsonb_agg(p.url) from public.push_addresses p join public.members g on g.id = p.member_id
      where g.family_id = a.family_id and g.role = 'guardian'), '[]'::jsonb),
    'tokens', coalesce((
      select jsonb_agg(p.token) from public.push_tokens p join public.members g on g.id = p.member_id
      where g.family_id = a.family_id and g.role = 'guardian'), '[]'::jsonb))
  from public.alerts a join public.members m on m.id = a.member_id join public.families f on f.id = a.family_id
  where a.id = alert
$$;

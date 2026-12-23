-- Families and guardian alerts.
--
-- What is kept here: the names that people chose themselves, who is in which family, and for every alert the kind of risk
-- and the time. There is no column for a message, for who sent it or for the app it came in. So nothing of that can be
-- stored here, not even by mistake.
--
-- People sign in with Clerk. Their ID is the "sub" of its token. It is not a UUID, so auth.uid() does not work here.
-- The app reads through the policies below. It changes things only through the functions, which look at who is asking.

create extension if not exists pgcrypto with schema extensions;
create schema if not exists private;   -- the API cannot reach this one

-- ── Tables ────────────────────────────────────────────────────────────────────────────────────────

-- 43 characters from 32 random bytes. Whoever knows a topic can read the alerts on it, so nobody may be able to guess it.
create function private.new_topic() returns text language sql volatile set search_path = '' as $$
  select translate(encode(extensions.gen_random_bytes(32), 'base64'), '+/=', '-_')
$$;

create table public.families (
  id uuid primary key default gen_random_uuid(),
  name text not null check (name = btrim(name) and char_length(name) between 1 and 40 and name !~ '[[:cntrl:]]'),
  topic text not null unique default private.new_topic() check (topic ~ '^[A-Za-z0-9_-]{32,64}$'),
  created_at timestamptz not null default now()
);

create table public.members (
  id uuid primary key default gen_random_uuid(),
  family_id uuid not null references public.families on delete cascade,
  user_id text not null unique,   -- one family at a time
  name text not null check (name = btrim(name) and char_length(name) between 1 and 30 and name !~ '[[:cntrl:]]'),
  role text not null check (role in ('guardian', 'member')),
  shares_alerts boolean not null default false check (role = 'member' or not shares_alerts),   -- off until they say yes
  joined_at timestamptz not null default now()
);
create index on public.members (family_id);

create table public.invites (
  code text primary key check (code ~ '^[2-9A-HJ-NP-Z]{8}$'),
  family_id uuid not null references public.families on delete cascade,
  role text not null check (role in ('guardian', 'member')),
  expires_at timestamptz not null default now() + interval '7 days'
);
create index on public.invites (family_id);

create table public.alerts (
  id uuid primary key default gen_random_uuid(),
  family_id uuid not null references public.families on delete cascade,
  member_id uuid not null references public.members on delete cascade,
  kind text not null check (kind in ('scam', 'secrecy', 'threat', 'distress')),
  at timestamptz not null,   -- when the message came
  sent_at timestamptz not null default now()
);
create index on public.alerts (family_id, at desc);
create index on public.alerts (member_id, kind, sent_at desc);

-- Where the ntfy app on a guardian's phone listens for this app (UnifiedPush). Nobody else gets to see it.
create table public.push_addresses (
  member_id uuid primary key references public.members on delete cascade,
  url text not null check (url ~ '^https://\S+$' and char_length(url) <= 500),
  updated_at timestamptz not null default now()
);

-- ── Who is asking ─────────────────────────────────────────────────────────────────────────────────

create function private.user_id() returns text language sql stable set search_path = '' as $$
  select nullif(auth.jwt() ->> 'sub', '')
$$;

-- These three run with the rights of the owner. Through the policies, a look at "members" would ask itself for permission.
create function private.my_id() returns uuid language sql stable security definer set search_path = '' as $$
  select id from public.members where user_id = private.user_id()
$$;

create function private.my_family() returns uuid language sql stable security definer set search_path = '' as $$
  select family_id from public.members where user_id = private.user_id()
$$;

create function private.i_am_guardian() returns boolean language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.members where user_id = private.user_id() and role = 'guardian')
$$;

-- ── Who may read what. Nobody may write to a table directly ───────────────────────────────────────

alter table public.families enable row level security;
alter table public.members enable row level security;
alter table public.invites enable row level security;
alter table public.alerts enable row level security;
alter table public.push_addresses enable row level security;

create policy "Your own family, with its topic" on public.families for select to authenticated
  using (id = (select private.my_family()));
create policy "The people in your family" on public.members for select to authenticated
  using (family_id = (select private.my_family()));
create policy "Guardians see the open invites" on public.invites for select to authenticated
  using (family_id = (select private.my_family()) and (select private.i_am_guardian()));
create policy "Guardians see the alerts, and members see their own" on public.alerts for select to authenticated
  using (family_id = (select private.my_family()) and ((select private.i_am_guardian()) or member_id = (select private.my_id())));
create policy "Only your own address" on public.push_addresses for select to authenticated
  using (member_id = (select private.my_id()));

revoke all on public.families, public.members, public.invites, public.alerts, public.push_addresses from public, anon, authenticated;
grant select on public.families, public.invites, public.alerts, public.push_addresses to authenticated;
grant select (id, family_id, name, role, shares_alerts, joined_at) on public.members to authenticated;   -- not the Clerk ID
grant all on public.families, public.members, public.invites, public.alerts, public.push_addresses to service_role;

-- ── Families ──────────────────────────────────────────────────────────────────────────────────────

create function private.newcomer() returns text language plpgsql stable set search_path = '' as $$
declare me text := private.user_id();
begin
  if me is null then raise exception 'not_signed_in' using errcode = '42501'; end if;
  if private.my_id() is not null then raise exception 'already_in_a_family'; end if;
  return me;
end $$;

create function private.guarded_family() returns uuid language plpgsql stable set search_path = '' as $$
begin
  if not private.i_am_guardian() then raise exception 'only_for_guardians' using errcode = '42501'; end if;
  return private.my_family();
end $$;

-- Everything the app shows about a family. Null for somebody who is in none.
create function public.my_family() returns jsonb language sql stable set search_path = '' as $$
  select jsonb_build_object(
    'name', f.name, 'topic', f.topic, 'me', private.my_id(),
    'members', (
      select jsonb_agg(jsonb_build_object('id', m.id, 'name', m.name, 'role', m.role, 'shares_alerts', m.shares_alerts) order by m.joined_at, m.id)
      from public.members m where m.family_id = f.id
    )
  )
  from public.families f where f.id = private.my_family()
$$;

create function public.create_family(family_name text, my_name text) returns void language plpgsql security definer set search_path = '' as $$
declare me text := private.newcomer();
declare family uuid;
begin
  insert into public.families (name) values (btrim(family_name)) returning id into family;
  insert into public.members (family_id, user_id, name, role) values (family, me, btrim(my_name), 'guardian');
end $$;

-- Eight characters without 0, 1, I and O, so that it can be read out over the phone. It works once, for a week.
create function public.create_invite(invited_as text) returns jsonb language plpgsql security definer set search_path = '' as $$
declare
  mine uuid := private.guarded_family();
  letters constant text := '23456789ABCDEFGHJKLMNPQRSTUVWXYZ';
  random bytea := extensions.gen_random_bytes(8);
  made public.invites;
begin
  delete from public.invites where expires_at < now();
  if (select count(*) from public.invites where family_id = mine) >= 10 then raise exception 'too_many_invites'; end if;
  insert into public.invites (code, family_id, role)
    select string_agg(substr(letters, get_byte(random, i) % 32 + 1, 1), '' order by i), mine, invited_as from generate_series(0, 7) i
    returning * into made;
  return jsonb_build_object('code', made.code, 'role', made.role, 'expires_at', made.expires_at);
end $$;

-- People type it in small letters, with a dash or with spaces.
create function private.tidy_code(typed text) returns text language sql immutable set search_path = '' as $$
  select regexp_replace(upper(typed), '[^2-9A-Z]', '', 'g')
$$;

-- Whose family this is, before somebody says yes to it.
create function public.look_at_invite(invite_code text) returns jsonb language plpgsql stable security definer set search_path = '' as $$
declare found_one jsonb;
begin
  perform private.newcomer();
  select jsonb_build_object('family', f.name, 'role', i.role, 'guardians', (
      select jsonb_agg(m.name order by m.joined_at, m.id) from public.members m where m.family_id = f.id and m.role = 'guardian'))
    into found_one
    from public.invites i join public.families f on f.id = i.family_id
    where i.code = private.tidy_code(invite_code) and i.expires_at > now();
  if found_one is null then raise exception 'code_unknown'; end if;
  return found_one;
end $$;

create function public.join_family(invite_code text, my_name text) returns void language plpgsql security definer set search_path = '' as $$
declare
  me text := private.newcomer();
  invite public.invites;
begin
  delete from public.invites where code = private.tidy_code(invite_code) and expires_at > now() returning * into invite;
  if invite.code is null then raise exception 'code_unknown'; end if;
  if (select count(*) from public.members where family_id = invite.family_id) >= 20 then raise exception 'family_full'; end if;
  insert into public.members (family_id, user_id, name, role) values (invite.family_id, me, btrim(my_name), invite.role);
end $$;

create function public.leave_family() returns void language sql security definer set search_path = '' as $$
  delete from public.members where user_id = private.user_id()
$$;

create function public.remove_member(member uuid) returns void language plpgsql security definer set search_path = '' as $$
begin
  delete from public.members where id = member and family_id = private.guarded_family() and id <> private.my_id();
end $$;

-- Whoever has gone knew the topic, so the family gets a new one. Without a guardian there is nobody to tell, and the family ends.
create function private.somebody_left() returns trigger language plpgsql security definer set search_path = '' as $$
begin
  perform 1 from public.families where id = old.family_id for update;   -- two guardians may leave at the same moment
  if exists (select 1 from public.members where family_id = old.family_id and role = 'guardian') then
    update public.families set topic = private.new_topic() where id = old.family_id;
  else
    delete from public.families where id = old.family_id;
  end if;
  return null;
end $$;
create trigger somebody_left after delete on public.members for each row execute function private.somebody_left();

-- ── Alerts ────────────────────────────────────────────────────────────────────────────────────────

-- Only the member decides about this, for themselves.
create function public.share_alerts(turned_on boolean) returns void language sql security definer set search_path = '' as $$
  update public.members set shares_alerts = turned_on where user_id = private.user_id() and role = 'member'
$$;

create function public.set_push_address(address text) returns void language plpgsql security definer set search_path = '' as $$
begin
  if address is null then
    delete from public.push_addresses where member_id = private.my_id();
  else
    perform private.guarded_family();
    insert into public.push_addresses (member_id, url) values (private.my_id(), address)
      on conflict (member_id) do update set url = excluded.url, updated_at = now();
  end if;
end $$;

-- The Edge Function calls this with the token of the member. Null means that there is nothing to send: they have not said
-- yes, it was too long ago, or there was one of the same kind in the last ten minutes.
create function public.raise_alert(risk text, happened timestamptz) returns uuid language plpgsql security definer set search_path = '' as $$
declare
  who public.members;
  made uuid;
begin
  select * into who from public.members where user_id = private.user_id();
  if who.id is null or not who.shares_alerts then return null; end if;
  if happened > now() + interval '10 minutes' or happened < now() - interval '12 hours' then return null; end if;
  perform pg_advisory_xact_lock(hashtextextended(who.id::text || risk, 0));   -- two at the same moment count as two
  if exists (select 1 from public.alerts where member_id = who.id and kind = risk and sent_at > now() - interval '10 minutes') then return null; end if;
  insert into public.alerts (family_id, member_id, kind, at) values (who.family_id, who.id, risk, happened) returning id into made;
  return made;
end $$;

-- What the Edge Function needs to tell the guardians. Only the server may ask.
create function public.alert_to_send(alert uuid) returns jsonb language sql stable set search_path = '' as $$
  select jsonb_build_object('kind', a.kind, 'name', m.name, 'topic', f.topic, 'addresses', coalesce((
      select jsonb_agg(p.url) from public.push_addresses p join public.members g on g.id = p.member_id
      where g.family_id = a.family_id and g.role = 'guardian'), '[]'::jsonb))
  from public.alerts a join public.members m on m.id = a.member_id join public.families f on f.id = a.family_id
  where a.id = alert
$$;

-- ── Forgetting ────────────────────────────────────────────────────────────────────────────────────

-- The privacy policy promises 30 days. So this runs every night, and does not wait for somebody to use the app.
create function private.forget() returns void language sql security definer set search_path = '' as $$
  delete from public.alerts where at < now() - interval '30 days';
  delete from public.invites where expires_at < now();
$$;

do $$
begin
  -- Supabase has pg_cron. The plain Postgres that tools/test_backend.sh uses does not.
  if exists (select 1 from pg_available_extensions where name = 'pg_cron') then
    create extension if not exists pg_cron with schema pg_catalog;
    perform cron.schedule('forget-old-family-alerts', '20 3 * * *', 'select private.forget()');
  end if;
end $$;

-- ── Who may call what. Functions are open to everybody until somebody closes them ─────────────────

revoke all on all functions in schema private from public, anon, authenticated;
revoke all on function
  public.my_family(), public.create_family(text, text), public.create_invite(text), public.look_at_invite(text), public.join_family(text, text),
  public.leave_family(), public.remove_member(uuid), public.share_alerts(boolean), public.set_push_address(text),
  public.raise_alert(text, timestamptz), public.alert_to_send(uuid)
  from public, anon, authenticated;

grant usage on schema private to authenticated;   -- for the policies above
grant execute on function private.user_id(), private.my_id(), private.my_family(), private.i_am_guardian() to authenticated;
grant execute on function
  public.my_family(), public.create_family(text, text), public.create_invite(text), public.look_at_invite(text), public.join_family(text, text),
  public.leave_family(), public.remove_member(uuid), public.share_alerts(boolean), public.set_push_address(text),
  public.raise_alert(text, timestamptz)
  to authenticated;
grant execute on function public.alert_to_send(uuid) to service_role;

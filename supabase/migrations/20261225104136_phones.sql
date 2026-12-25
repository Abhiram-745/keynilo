-- Phones that keep working by themselves.
--
-- Being signed in ends after a while, whatever people do. Then a member's phone could raise no alert and a guardian's phone
-- could find none, and nobody would notice. So every phone gets a key of its own from here on. It can do little: look at the
-- family and its alerts, raise one, stop sharing, and say how to ring at this phone. Everything else still needs a person who
-- is signed in: inviting, joining, removing, leaving, and saying yes to alerts.
--
-- The key is 32 random bytes that the phone makes up. Only its hash is kept here, so nobody can take a key out of this database.

create table public.phones (
  id uuid primary key default gen_random_uuid(),
  member_id uuid not null references public.members on delete cascade,   -- whoever is removed takes the keys of their phones along
  key_hash bytea not null unique,
  -- The number by which Google finds this phone, and where its ntfy app listens. Both only for guardians.
  token text unique check (token ~ '^[A-Za-z0-9_:.-]+$' and char_length(token) between 20 and 1000),
  address text check (address ~ '^https://\S+$' and char_length(address) <= 500),
  seen_at timestamptz not null default now()
);
create index on public.phones (member_id, seen_at);
alter table public.phones enable row level security;   -- without a policy, so closed
revoke all on public.phones from public, anon, authenticated;
grant all on public.phones to service_role;

create function private.hash(phone text) returns bytea language sql immutable set search_path = '' as $$
  select extensions.digest(phone, 'sha256')
$$;

-- Who is asking: the person who is signed in, or else the one this phone belongs to. A key that nobody knows is told so,
-- because the phone has to learn that it was removed.
create function private.asker(phone text) returns uuid language plpgsql stable security definer set search_path = '' as $$
declare who uuid;
begin
  if private.user_id() is not null then return private.my_id(); end if;
  select member_id into who from public.phones where key_hash = private.hash(phone);
  if who is null then raise exception 'phone_unknown' using errcode = '42501'; end if;
  return who;
end $$;

-- ── The phone says who it is, and how to ring at it ──

create function public.set_phone(phone text, token text default null, address text default null) returns void language plpgsql security definer set search_path = '' as $$
#variable_conflict use_column
declare
  who uuid := private.asker(set_phone.phone);
  guards boolean;
begin
  if set_phone.phone !~ '^[A-Za-z0-9_-]{43}$' then raise exception 'phone_unknown' using errcode = '42501'; end if;
  select role = 'guardian' into guards from public.members where id = who;
  if guards is null then raise exception 'not_in_a_family'; end if;
  if not guards and (set_phone.token is not null or set_phone.address is not null) then raise exception 'only_for_guardians' using errcode = '42501'; end if;
  -- The same phone under another key, or from before there were keys.
  update public.phones p set token = null where p.token = set_phone.token and p.key_hash <> private.hash(set_phone.phone);
  delete from public.push_tokens t where t.token = set_phone.token;
  delete from public.push_addresses a where a.url = set_phone.address;
  insert into public.phones (member_id, key_hash, token, address) values (who, private.hash(set_phone.phone), set_phone.token, set_phone.address)
    on conflict (key_hash) do update set member_id = excluded.member_id, token = excluded.token, address = excluded.address, seen_at = now();
  delete from public.phones where id in (select id from public.phones where member_id = who order by seen_at desc, id offset 5);
end $$;

-- Signing out. Nobody rings here any more, and the key is worth nothing.
create function public.forget_phone(phone text) returns void language sql security definer set search_path = '' as $$
  delete from public.phones where key_hash = private.hash(phone)
$$;

-- Google says that this phone is gone.
create function public.forget_token(gone text) returns void language sql set search_path = '' as $$
  update public.phones set token = null where token = gone;
  delete from public.push_tokens where token = gone;
$$;

-- ── One question instead of three, which matters on a slow connection ──

create function private.family_of(who uuid) returns jsonb language sql stable security definer set search_path = '' as $$
  select jsonb_build_object(
    'name', f.name, 'topic', case when me.role = 'guardian' then f.topic else '' end, 'me', me.id,
    'members', (
      select jsonb_agg(jsonb_build_object('id', m.id, 'name', m.name, 'role', m.role, 'shares_alerts', m.shares_alerts) order by m.joined_at, m.id)
      from public.members m where m.family_id = f.id
    )
  )
  from public.members me join public.families f on f.id = me.family_id where me.id = who
$$;

create or replace function public.my_family() returns jsonb language sql stable security definer set search_path = '' as $$
  select private.family_of(private.my_id())
$$;

-- "invites" is null for a phone that asks with its key: a code lets somebody in, and that takes a person.
create function public.look(phone text default null) returns jsonb language plpgsql volatile security definer set search_path = '' as $$
declare me public.members;
begin
  select * into me from public.members where id = private.asker(phone);
  if private.user_id() is null then update public.phones set seen_at = now() where key_hash = private.hash(phone) and seen_at < now() - interval '1 day'; end if;
  return jsonb_build_object(
    'family', private.family_of(me.id),
    'alerts', case when me.role = 'guardian' then coalesce((
      select jsonb_agg(jsonb_build_object('kind', a.kind, 'at', a.at, 'sent_at', a.sent_at, 'clock', a.clock, 'name', a.name) order by a.at desc) from (
        select x.*, m.name from public.alerts x join public.members m on m.id = x.member_id where x.family_id = me.family_id order by x.at desc limit 30) a), '[]') else '[]' end,
    'invites', case when private.user_id() is null then null when me.role = 'guardian' then coalesce((
      select jsonb_agg(jsonb_build_object('code', i.code, 'role', i.role, 'expires_at', i.expires_at) order by i.expires_at desc)
      from public.invites i where i.family_id = me.family_id and i.expires_at > now()), '[]') else '[]' end
  );
end $$;

-- ── Joining and the answer about alerts in one go. A connection that broke in between left out the yes ──

drop function public.join_family(text, text);
create function public.join_family(invite_code text, my_name text, share boolean default false) returns void language plpgsql security definer set search_path = '' as $$
declare
  me text := private.newcomer();
  invite public.invites;
begin
  delete from public.invites where code = private.tidy_code(invite_code) and expires_at > now() returning * into invite;
  if invite.code is null then raise exception 'code_unknown'; end if;
  perform 1 from public.families where id = invite.family_id for update;   -- two may join at the same moment
  if (select count(*) from public.members where family_id = invite.family_id) >= 20 then raise exception 'family_full'; end if;
  insert into public.members (family_id, user_id, name, role, shares_alerts)
    values (invite.family_id, me, btrim(my_name), invite.role, invite.role = 'member' and coalesce(share, false));
end $$;

-- A no has to count at once, also from a phone that was signed out in the meantime. A yes takes the person.
drop function public.share_alerts(boolean);
create function public.share_alerts(turned_on boolean, phone text default null) returns void language plpgsql security definer set search_path = '' as $$
begin
  if turned_on and private.user_id() is null then raise exception 'not_signed_in' using errcode = '42501'; end if;
  update public.members set shares_alerts = turned_on where id = private.asker(phone) and role = 'member';
end $$;

-- ── Alerts ──

-- A phone tries again when it got no answer, so the same alert may come twice. And a phone whose clock is fast is not a reason
-- to lose one: then the time is now.
drop function public.raise_alert(text, timestamptz, text);
create function public.raise_alert(risk text, happened timestamptz, shown text default null, phone text default null) returns uuid language plpgsql security definer set search_path = '' as $$
declare
  who public.members;
  made uuid;
  pause interval := case when risk = 'test' then interval '1 minute' else interval '10 minutes' end;
begin
  select * into who from public.members where id = private.asker(phone);
  if who.id is null or not who.shares_alerts then return null; end if;
  if happened < now() - interval '12 hours' then return null; end if;
  perform pg_advisory_xact_lock(hashtextextended(who.id::text || risk, 0));   -- two at the same moment count as two
  if exists (select 1 from public.alerts where member_id = who.id and kind = risk and (sent_at > now() - pause or at = happened)) then return null; end if;
  insert into public.alerts (family_id, member_id, kind, at, clock) values (who.family_id, who.id, risk, least(happened, now()), shown) returning id into made;
  return made;
end $$;

create or replace function public.alert_to_send(alert uuid) returns jsonb language sql stable set search_path = '' as $$
  select jsonb_build_object('kind', a.kind, 'name', m.name, 'topic', f.topic,
    'addresses', coalesce((
      select jsonb_agg(w.url) from (
        select p.url, p.member_id from public.push_addresses p union select p.address, p.member_id from public.phones p where p.address is not null) w
      join public.members g on g.id = w.member_id where g.family_id = a.family_id and g.role = 'guardian'), '[]'::jsonb),
    'tokens', coalesce((
      select jsonb_agg(w.token) from (
        select p.token, p.member_id from public.push_tokens p union select p.token, p.member_id from public.phones p where p.token is not null) w
      join public.members g on g.id = w.member_id where g.family_id = a.family_id and g.role = 'guardian'), '[]'::jsonb))
  from public.alerts a join public.members m on m.id = a.member_id join public.families f on f.id = a.family_id
  where a.id = alert
$$;

-- ── Who may call what. "anon" is a phone with its key: each of these looks at it first ──

revoke all on function
  private.hash(text), private.asker(text), private.family_of(uuid),
  public.set_phone(text, text, text), public.forget_phone(text), public.forget_token(text), public.look(text),
  public.join_family(text, text, boolean), public.share_alerts(boolean, text), public.raise_alert(text, timestamptz, text, text)
  from public, anon, authenticated;
grant execute on function public.join_family(text, text, boolean) to authenticated;
grant execute on function public.set_phone(text, text, text), public.forget_phone(text), public.look(text), public.share_alerts(boolean, text), public.raise_alert(text, timestamptz, text, text)
  to anon, authenticated;
grant execute on function public.forget_token(text) to service_role;

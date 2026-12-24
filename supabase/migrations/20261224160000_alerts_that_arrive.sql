-- Alerts that arrive, also when ntfy does not carry them.
--
-- Until now an alert that ntfy refused was deleted again, and ntfy refuses a lot: it counts by sending address, and the
-- Edge Function shares its address with other projects. From here on the alert stays, for the same 30 days as every other,
-- and a guardian's phone finds it in this database. ntfy is only the fast way.

-- The time as it was on the member's phone, "14:32". A guardian's phone knows by it that ntfy has brought this one already.
-- Empty for alerts from before.
alter table public.alerts add column clock text check (clock ~ '^\d{2}:\d{2}$');

-- "test" is a member trying out whether alerts arrive. No message is behind it.
alter table public.alerts drop constraint alerts_kind_check;
alter table public.alerts add constraint alerts_kind_check check (kind in ('scam', 'secrecy', 'threat', 'distress', 'test'));

-- One function, not two that differ in how much they take: the API could not tell which one is meant.
drop function public.raise_alert(text, timestamptz);
create function public.raise_alert(risk text, happened timestamptz, shown text default null) returns uuid language plpgsql security definer set search_path = '' as $$
declare
  who public.members;
  made uuid;
  pause interval := case when risk = 'test' then interval '1 minute' else interval '10 minutes' end;
begin
  select * into who from public.members where user_id = private.user_id();
  if who.id is null or not who.shares_alerts then return null; end if;
  if happened > now() + interval '10 minutes' or happened < now() - interval '12 hours' then return null; end if;
  perform pg_advisory_xact_lock(hashtextextended(who.id::text || risk, 0));   -- two at the same moment count as two
  if exists (select 1 from public.alerts where member_id = who.id and kind = risk and sent_at > now() - pause) then return null; end if;
  insert into public.alerts (family_id, member_id, kind, at, clock) values (who.family_id, who.id, risk, happened, shown) returning id into made;
  return made;
end $$;

-- Whoever knows the topic can read every alert on it and write there. A member may only see their own alerts, so the topic is
-- for guardians. The app gets an empty one for a member.
create function private.my_topic() returns text language sql stable security definer set search_path = '' as $$
  select f.topic from public.families f join public.members m on m.family_id = f.id where m.user_id = private.user_id() and m.role = 'guardian'
$$;

create or replace function public.my_family() returns jsonb language sql stable set search_path = '' as $$
  select jsonb_build_object(
    'name', f.name, 'topic', coalesce(private.my_topic(), ''), 'me', private.my_id(),
    'members', (
      select jsonb_agg(jsonb_build_object('id', m.id, 'name', m.name, 'role', m.role, 'shares_alerts', m.shares_alerts) order by m.joined_at, m.id)
      from public.members m where m.family_id = f.id
    )
  )
  from public.families f where f.id = private.my_family()
$$;

revoke select on public.families from authenticated;
grant select (id, name, created_at) on public.families to authenticated;   -- not the topic
update public.families set topic = private.new_topic();   -- members know the old ones

-- A code that went to the wrong person can be taken back, and ten open ones no longer mean a week of waiting.
create function public.cancel_invite(invite_code text) returns void language plpgsql security definer set search_path = '' as $$
begin
  delete from public.invites where code = private.tidy_code(invite_code) and family_id = private.guarded_family();
end $$;

-- Functions are open to everybody until somebody closes them.
revoke all on function private.my_topic(), public.raise_alert(text, timestamptz, text), public.cancel_invite(text) from public, anon, authenticated;
grant execute on function private.my_topic(), public.raise_alert(text, timestamptz, text), public.cancel_invite(text) to authenticated;

-- A guardian can change a few settings on a member's phone, if that member said yes to it.
--
-- What is kept is small on purpose: larger text, the simple home, how careful the checks are, and two topics to look at more
-- closely. A guardian cannot switch a check off, choose apps, see how old somebody is or learn anything about messages. There
-- is no place for any of that here.
--
-- "settings" is null for whoever has not said yes, and saying no empties it. The phone does the changing: it looks here now and
-- then, and tells its owner who changed what. "settings_rev" goes up by one each time, so that a phone knows what it has seen.

create function private.settings_fine(s jsonb) returns boolean language sql immutable set search_path = '' as $$
  select jsonb_typeof(s) = 'object'
    and s ?& array['larger_text', 'simple_home', 'money', 'strangers', 'careful']
    and s - array['larger_text', 'simple_home', 'money', 'strangers', 'careful'] = '{}'::jsonb
    and jsonb_typeof(s -> 'larger_text') = 'boolean' and jsonb_typeof(s -> 'simple_home') = 'boolean'
    and jsonb_typeof(s -> 'money') = 'boolean' and jsonb_typeof(s -> 'strangers') = 'boolean'
    and s -> 'careful' in ('"relaxed"', '"balanced"', '"careful"')
$$;

alter table public.members
  add column settings jsonb check (settings is null or role = 'member' and coalesce(private.settings_fine(settings), false)),
  add column settings_rev integer not null default 0,
  add column settings_by text check (char_length(settings_by) <= 30);   -- the guardian who changed them last, or null for the member

-- Guardians see everybody's, and members only their own.
create or replace function private.family_of(who uuid) returns jsonb language sql stable security definer set search_path = '' as $$
  select jsonb_build_object(
    'name', f.name, 'topic', case when me.role = 'guardian' then f.topic else '' end, 'me', me.id,
    'members', (
      select jsonb_agg(jsonb_build_object('id', m.id, 'name', m.name, 'role', m.role, 'shares_alerts', m.shares_alerts)
        || case when m.settings is not null and (me.role = 'guardian' or m.id = me.id)
          then jsonb_build_object('settings', m.settings, 'settings_rev', m.settings_rev, 'settings_by', m.settings_by) else '{}' end
        order by m.joined_at, m.id)
      from public.members m where m.family_id = f.id
    )
  )
  from public.members me join public.families f on f.id = me.family_id where me.id = who
$$;

-- The member's yes, with how their settings are now, or with null their no. A yes takes the person. A no counts from a phone too.
create function public.open_settings(mine jsonb, phone text default null) returns void language plpgsql security definer set search_path = '' as $$
begin
  if mine is not null and private.user_id() is null then raise exception 'not_signed_in' using errcode = '42501'; end if;
  update public.members set settings = mine, settings_rev = settings_rev + 1, settings_by = null where id = private.asker(phone) and role = 'member';
end $$;

-- The member changed something themselves. Null if a guardian was faster: then the phone looks again first.
create function public.report_settings(mine jsonb, seen integer, phone text default null) returns integer language plpgsql security definer set search_path = '' as $$
declare now_at integer;
begin
  update public.members set settings = mine, settings_rev = settings_rev + 1, settings_by = null
    where id = private.asker(phone) and settings is not null and mine is not null and settings_rev = seen returning settings_rev into now_at;
  return now_at;
end $$;

-- Only a guardian of the same family, and only for a member who said yes.
create function public.set_settings(member uuid, wanted jsonb) returns void language plpgsql security definer set search_path = '' as $$
begin
  update public.members set settings = wanted, settings_rev = settings_rev + 1, settings_by = (select g.name from public.members g where g.id = private.my_id())
    where id = member and family_id = private.guarded_family() and settings is not null and wanted is not null;
  if not found then raise exception 'not_allowed' using errcode = '42501'; end if;
end $$;

revoke all on function private.settings_fine(jsonb), public.open_settings(jsonb, text), public.report_settings(jsonb, integer, text), public.set_settings(uuid, jsonb)
  from public, anon, authenticated;
grant execute on function public.open_settings(jsonb, text), public.report_settings(jsonb, integer, text) to anon, authenticated;
grant execute on function public.set_settings(uuid, jsonb) to authenticated;

-- Guardians look back on the whole 30 days, so that numbers about them are right. The member's ID keeps two people with the same name apart.
create or replace function public.look(phone text default null) returns jsonb language plpgsql volatile security definer set search_path = '' as $$
declare me public.members;
begin
  select * into me from public.members where id = private.asker(phone);
  if private.user_id() is null then update public.phones set seen_at = now() where key_hash = private.hash(phone) and seen_at < now() - interval '1 day'; end if;
  return jsonb_build_object(
    'family', private.family_of(me.id),
    'alerts', case when me.role = 'guardian' then coalesce((
      select jsonb_agg(jsonb_build_object('kind', a.kind, 'at', a.at, 'sent_at', a.sent_at, 'clock', a.clock, 'name', a.name, 'member', a.member_id) order by a.at desc) from (
        select x.*, m.name from public.alerts x join public.members m on m.id = x.member_id
        where x.family_id = me.family_id and x.at > now() - interval '30 days' order by x.at desc limit 1000) a), '[]') else '[]' end,
    'invites', case when private.user_id() is null then null when me.role = 'guardian' then coalesce((
      select jsonb_agg(jsonb_build_object('code', i.code, 'role', i.role, 'expires_at', i.expires_at) order by i.expires_at desc)
      from public.invites i where i.family_id = me.family_id and i.expires_at > now()), '[]') else '[]' end
  );
end $$;

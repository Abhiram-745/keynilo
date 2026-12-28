-- The promises of the family database, tried out one by one. tools/test_backend.sh runs this on an empty Postgres.
\set ON_ERROR_STOP on
\set QUIET on
create schema test;
grant usage on schema test to anon, authenticated, service_role;

-- From here on, whatever runs is asked by this person. Empty for nobody.
create function test.as_person(id text) returns void language plpgsql as $$
begin
  perform set_config('request.jwt.claims', case when id = '' then '' else json_build_object('sub', id, 'role', 'authenticated')::text end, false);
  execute 'set role ' || case when id = '' then 'anon' else 'authenticated' end;
end $$;

create function test.is(what text, got anyelement, wanted anyelement) returns void language plpgsql as $$
begin
  if got is distinct from wanted then raise exception 'FAILED: % (got %, wanted %)', what, got, wanted; end if;
  raise notice 'ok  %', what;
end $$;

-- Runs a command that must be refused, with these words or this code.
create function test.refused(what text, command text, why text) returns void language plpgsql as $$
begin
  begin
    execute command;
  exception when others then
    if sqlerrm like '%' || why || '%' or sqlstate = why then raise notice 'ok  %', what; return; end if;
    raise exception 'FAILED: % (refused with % %)', what, sqlstate, sqlerrm;
  end;
  raise exception 'FAILED: % (it was allowed)', what;
end $$;
grant execute on all functions in schema test to anon, authenticated, service_role;
create table test.notes (key text primary key, value text);
grant all on test.notes to anon, authenticated, service_role;
create function test.note(k text, v text) returns void language sql as $$ insert into test.notes values (k, v) on conflict (key) do update set value = excluded.value $$;
create function test.noted(k text) returns text language sql stable as $$ select value from test.notes where key = k $$;
grant execute on all functions in schema test to anon, authenticated, service_role;

-- ── Somebody who is not signed in gets nothing ──
select test.as_person('');
select test.refused('no table without signing in: ' || t, 'select * from public.' || t, '42501') from unnest(array['families', 'members', 'invites', 'alerts', 'push_addresses', 'push_tokens', 'phones']) t;
select test.refused('no function without signing in', $$select public.create_family('A', 'B')$$, '42501');
select test.refused('not even a look', 'select public.my_family()', '42501');

-- ── A family begins with one guardian ──
select test.as_person('user_priya');
select test.is('nobody starts in a family', public.my_family(), null::jsonb);
select public.create_family('  The Shahs ', 'Priya');
select test.is('the name is tidied', public.my_family() ->> 'name', 'The Shahs');
select test.is('who makes a family is its guardian', public.my_family() #>> '{members,0,role}', 'guardian');
select test.is('a topic is long and random', (public.my_family() ->> 'topic') ~ '^[A-Za-z0-9_-]{43}$', true);
select test.note('topic', public.my_family() ->> 'topic');
select test.refused('one family at a time', $$select public.create_family('B', 'Priya')$$, 'already_in_a_family');
select test.refused('a guardian has no alerts to share', $$update public.members set shares_alerts = true$$, '42501');

-- ── Codes ──
select test.note('code', public.create_invite('member') ->> 'code');
select test.is('a code can be read out', test.noted('code') ~ '^[2-9A-HJ-NP-Z]{8}$', true);
select test.refused('no other role', $$select public.create_invite('owner')$$, '23514');

select test.as_person('user_sam');
select test.refused('a wrong code', $$select public.look_at_invite('AAAA-AAAA')$$, 'code_unknown');
select test.is('whose family it is, before joining', public.look_at_invite(lower(substr(test.noted('code'), 1, 4)) || ' - ' || substr(test.noted('code'), 5)),
  '{"family": "The Shahs", "role": "member", "guardians": ["Priya"]}'::jsonb);
select test.is('looking is not joining', public.my_family(), null::jsonb);
select test.refused('a name is needed', format('select public.join_family(%L, %L)', test.noted('code'), '  '), '23514');
select test.refused('a name has one line', format('select public.join_family(%L, %L)', test.noted('code'), E'Sam\nhttps://bad.example'), '23514');
select public.join_family(lower(test.noted('code')), 'Sam');
select test.is('they are in', public.my_family() #>> '{members,1,name}', 'Sam');
select test.note('sam', public.my_family() ->> 'me');
select test.is('and nothing is shared yet', (public.my_family() #>> '{members,1,shares_alerts}')::boolean, false);
select test.is('a member does not get the topic', public.my_family() ->> 'topic', '');
select test.refused('and cannot look it up', 'select topic from public.families', '42501');
select test.is('but sees whose family it is', (select name from public.families), 'The Shahs');

select test.as_person('user_mallory');
select test.refused('a code works once', format('select public.join_family(%L, %L)', test.noted('code'), 'M'), 'code_unknown');

-- ── Strangers, and what each of them can see ──
select public.create_family('Others', 'Mallory');
select test.is('another family sees only itself', (select count(*) from public.families), 1::bigint);
select test.is('and only its own people', (select count(*) from public.members), 1::bigint);
select test.is('and its own topic', public.my_family() ->> 'topic' = test.noted('topic'), false);
select test.refused('nobody reads a Clerk ID', 'select user_id from public.members', '42501');
select test.refused('no direct changes', $$update public.families set name = 'x'$$, '42501');
select test.refused('no direct members', $$insert into public.members (family_id, user_id, name, role) select id, 'x', 'x', 'guardian' from public.families$$, '42501');
select test.refused('no direct alerts', $$delete from public.alerts$$, '42501');
select test.refused('the server''s own function is closed', $$select public.alert_to_send(gen_random_uuid())$$, '42501');

select test.as_person('user_sam');
select test.refused('members do not invite', $$select public.create_invite('guardian')$$, 'only_for_guardians');
select test.refused('members do not remove', format('select public.remove_member(%L)', public.my_family() #>> '{members,0,id}'), 'only_for_guardians');
select test.refused('members get no alerts pushed', $$select public.set_push_address('https://ntfy.sh/upAAAAAAAAAAAA')$$, 'only_for_guardians');
select test.is('members see no codes', (select count(*) from public.invites), 0::bigint);

-- ── Alerts: only after a yes, one of a kind in ten minutes, and nothing but the kind and the time ──
select test.is('nothing goes out before they agree', public.raise_alert('scam', now()), null::uuid);
select public.share_alerts(true);
select test.is('they agreed', (public.my_family() #>> '{members,1,shares_alerts}')::boolean, true);
select test.note('alert', public.raise_alert('scam', now())::text);
select test.is('an alert goes out', test.noted('alert') is not null, true);
select test.is('with the time on the phone', public.raise_alert('test', now(), '14:32') is not null, true);
select test.is('that is what guardians will read', (select clock from public.alerts where kind = 'test'), '14:32');
select test.refused('and only a time', $$select public.raise_alert('secrecy', now(), 'hello')$$, '23514');
select test.is('a second test waits a minute', public.raise_alert('test', now(), '14:32'), null::uuid);
select test.is('the same kind waits for ten minutes', public.raise_alert('scam', now()), null::uuid);
select test.is('another kind does not', public.raise_alert('threat', now()) is not null, true);
select test.refused('words do not fit in an alert', $$select public.raise_alert('Hi mum, send me the code', now())$$, '23514');
select test.is('nothing from yesterday', public.raise_alert('secrecy', now() - interval '1 day'), null::uuid);
select test.is('members see their own', (select count(*) from public.alerts), 3::bigint);
reset role;
select test.is('there is no place for a message', (select string_agg(column_name, ' ' order by ordinal_position) from information_schema.columns where table_schema = 'public' and table_name = 'alerts'),
  'id family_id member_id kind at sent_at clock');

select test.as_person('user_priya');
select test.is('guardians see them', (select count(*) from public.alerts), 3::bigint);
select test.is('with the name', (select string_agg(distinct m.name, ',') from public.alerts a join public.members m on m.id = a.member_id), 'Sam');
select public.set_push_address('https://ntfy.sh/upAAAAAAAAAAAA?up=1');
select test.refused('only a web address', $$select public.set_push_address('file:///etc/passwd')$$, '23514');

select public.set_push_token('phone-of-priya:AAAAAAAAAAAAAAAA');
select test.refused('nobody reads the numbers of phones, not even their own', 'select * from public.push_tokens', '42501');
select test.refused('only something like a number', $$select public.set_push_token('https://bad.example/?x=1 2')$$, '23514');
select test.as_person('user_sam');
select test.refused('members get no ringing', $$select public.set_push_token('phone-of-sam:AAAAAAAAAAAAAAAAAA')$$, 'only_for_guardians');

select test.as_person('user_mallory');
select test.is('strangers do not see them', (select count(*) from public.alerts), 0::bigint);
select test.is('nor where to push', (select count(*) from public.push_addresses), 0::bigint);
select public.remove_member(test.noted('sam')::uuid);
select test.as_person('user_sam');
select test.is('nor can they remove anybody', public.my_family() ->> 'name', 'The Shahs');

reset role;
set role service_role;
select test.is('what the server sends', public.alert_to_send(test.noted('alert')::uuid),
  jsonb_build_object('kind', 'scam', 'name', 'Sam', 'topic', test.noted('topic'), 'addresses', jsonb_build_array('https://ntfy.sh/upAAAAAAAAAAAA?up=1'),
    'tokens', jsonb_build_array('phone-of-priya:AAAAAAAAAAAAAAAA')));
reset role;
update public.alerts set sent_at = now() - interval '11 minutes' where kind = 'scam';
select test.as_person('user_sam');
select test.is('after ten minutes there is another', public.raise_alert('scam', now()) is not null, true);
select public.share_alerts(false);
select test.is('a no counts at once', public.raise_alert('distress', now()), null::uuid);

-- ── A phone that somebody else signs in on ──
select test.as_person('user_mallory');
select public.set_push_token('phone-of-priya:AAAAAAAAAAAAAAAA');
reset role;
select test.is('a phone rings for one person', (select string_agg(m.name, ',') from public.push_tokens t join public.members m on m.id = t.member_id), 'Mallory');
select test.as_person('user_mallory');
select public.set_push_token('phone-of-priya:BBBBBBBBBBBBBBBB');
select public.set_push_token(null);
reset role;
select test.is('and can be forgotten', (select count(*) from public.push_tokens), 0::bigint);

-- ── Leaving ──
select test.as_person('user_priya');
select test.note('second', public.create_invite('guardian') ->> 'code');
select test.as_person('user_dev');
select public.join_family(test.noted('second'), 'Dev');
select test.as_person('user_sam');
select public.leave_family();
select test.is('gone at once', public.my_family(), null::jsonb);
select test.as_person('user_priya');
select test.is('the family stays', jsonb_array_length(public.my_family() -> 'members'), 2);
select test.is('with a new topic', public.my_family() ->> 'topic' = test.noted('topic'), false);
select test.is('and without their alerts', (select count(*) from public.alerts), 0::bigint);
select public.remove_member((public.my_family() ->> 'me')::uuid);
select test.is('nobody removes themselves by accident', jsonb_array_length(public.my_family() -> 'members'), 2);
select public.remove_member((public.my_family() #>> '{members,1,id}')::uuid);
select test.is('a guardian can remove somebody', jsonb_array_length(public.my_family() -> 'members'), 1);
select test.note('last', public.create_invite('member') ->> 'code');
select test.as_person('user_sam');
select public.join_family(test.noted('last'), 'Sam');
select test.as_person('user_priya');
select public.leave_family();
reset role;
select test.is('without a guardian the family ends', (select count(*) from public.families where name = 'The Shahs'), 0::bigint);
select test.is('for everybody in it', (select count(*) from public.members where user_id = 'user_sam'), 0::bigint);

-- ── Codes run out ──
select test.as_person('user_mallory');
select test.note('old', public.create_invite('member') ->> 'code');
reset role;
update public.invites set expires_at = now() - interval '1 second' where code = test.noted('old');
select test.as_person('user_sam');
select test.refused('after a week a code is worth nothing', format('select public.join_family(%L, %L)', test.noted('old'), 'Sam'), 'code_unknown');
select test.as_person('user_mallory');
select test.note('codes', count(public.create_invite('member'))::text) from generate_series(1, 10);
select test.refused('ten open codes are enough', $$select public.create_invite('member')$$, 'too_many_invites');
reset role;

select test.as_person('user_sam');
select public.create_family('Third', 'Sam');
select test.note('open', (select max(code) from public.invites));
select test.as_person('user_mallory');
select test.note('open', (select max(code) from public.invites));
select test.as_person('user_sam');
select public.cancel_invite(test.noted('open'));
select test.as_person('user_mallory');
select test.is('nobody cancels the code of another family', (select count(*) from public.invites), 10::bigint);
select public.cancel_invite(lower(test.noted('open')));
select test.is('a guardian can cancel their own', (select count(*) from public.invites), 9::bigint);
select test.is('and make another one', public.create_invite('member') is not null, true);
reset role;

-- ── A phone that keeps working after its person was signed out ──
select test.as_person('user_ann');
select public.create_family('Phones', 'Ann');
select test.note('for_ben', public.create_invite('member') ->> 'code');
select test.refused('no key for something that is no key', $$select public.set_phone('hello')$$, 'phone_unknown');
select public.set_phone(repeat('a', 43), 'first-phone-of-ann:AAAA', 'https://ntfy.sh/upAnn');
select public.set_phone(repeat('b', 43), 'second-phone-of-ann:AAAA');
select public.set_phone(repeat('b', 43), 'second-phone-of-ann:AAAA');
select test.refused('nobody reads the keys', 'select * from public.phones', '42501');
select test.as_person('user_ben');
select test.refused('a key needs a family', $$select public.set_phone(repeat('c', 43))$$, 'not_in_a_family');
select public.join_family(test.noted('for_ben'), 'Ben', true);
select test.is('joining takes the yes along', (public.my_family() #>> '{members,1,shares_alerts}')::boolean, true);
select public.set_phone(repeat('c', 43));
select test.refused('members get no ringing by key', $$select public.set_phone(repeat('c', 43), 'phone-of-ben:AAAAAAAAAA')$$, 'only_for_guardians');
select test.is('looking says it all at once', public.look() -> 'family' = public.my_family(), true);

select test.as_person('');
select test.refused('a key that nobody knows opens nothing', $$select public.look(repeat('z', 43))$$, 'phone_unknown');
select test.refused('nor does none', 'select public.look()', 'phone_unknown');
select test.refused('nor for raising', $$select public.raise_alert('scam', now(), null, repeat('z', 43))$$, 'phone_unknown');
select test.refused('a stranger cannot bring a key', $$select public.set_phone(repeat('z', 43))$$, 'phone_unknown');
select test.is('a phone can raise an alert', public.raise_alert('scam', '2020-01-01'::timestamptz + (now() - '2020-01-01'::timestamptz), '14:32', repeat('c', 43)) is not null, true);
select test.is('a clock that is fast does not lose one', public.raise_alert('secrecy', now() + interval '1 hour', '15:32', repeat('c', 43)) is not null, true);
select test.is('a guardian''s phone finds them', jsonb_array_length(public.look(repeat('a', 43)) -> 'alerts'), 2);
select test.is('with a name', public.look(repeat('a', 43)) #>> '{alerts,0,name}', 'Ben');
select test.is('and whose it was', public.look(repeat('a', 43)) #>> '{alerts,0,member}', public.look(repeat('c', 43)) #>> '{family,me}');
select test.is('and none in the future', (public.look(repeat('a', 43)) #>> '{alerts,0,at}')::timestamptz <= now(), true);
select test.is('codes take a person', public.look(repeat('a', 43)) -> 'invites', 'null'::jsonb);
select test.is('a member''s phone gets no alerts', public.look(repeat('c', 43)) -> 'alerts', '[]'::jsonb);
select test.is('and no topic', public.look(repeat('c', 43)) #>> '{family,topic}', '');
select test.refused('a key does not invite', $$select public.create_invite('member')$$, '42501');
select test.refused('or remove', 'select public.remove_member(gen_random_uuid())', '42501');
select test.refused('or say yes to alerts', $$select public.share_alerts(true, repeat('c', 43))$$, 'not_signed_in');
select public.share_alerts(false, repeat('c', 43));
select test.is('but it can say no', (public.look(repeat('c', 43)) #>> '{family,members,1,shares_alerts}')::boolean, false);
select test.is('and that counts', public.raise_alert('threat', now(), null, repeat('c', 43)), null::uuid);
-- ── A guardian changes settings, if the member said yes ──
select test.note('s', '{"larger_text": false, "simple_home": true, "money": false, "strangers": false, "careful": "balanced"}');
select test.note('large', '{"larger_text": true, "simple_home": true, "money": true, "strangers": false, "careful": "careful"}');
select test.refused('a key does not say yes to settings', $$select public.open_settings(test.noted('s')::jsonb, repeat('c', 43))$$, 'not_signed_in');
select test.as_person('user_ann');
select test.note('ben', public.my_family() #>> '{members,1,id}');
select test.is('without a yes there is nothing to see', public.my_family() #> '{members,1,settings}', null::jsonb);
select test.refused('or to change', $$select public.set_settings(test.noted('ben')::uuid, test.noted('large')::jsonb)$$, 'not_allowed');
select test.as_person('user_ben');
select public.open_settings(test.noted('s')::jsonb);
select test.as_person('user_ann');
select test.is('a guardian sees them after a yes', public.my_family() #> '{members,1,settings}', test.noted('s')::jsonb);
select test.refused('only these settings fit', $$select public.set_settings(test.noted('ben')::uuid, test.noted('large')::jsonb || '{"check_incoming": false}')$$, '23514');
select test.refused('and only with these values', $$select public.set_settings(test.noted('ben')::uuid, test.noted('large')::jsonb || '{"careful": "off"}')$$, '23514');
select test.refused('and all of them', $$select public.set_settings(test.noted('ben')::uuid, '{"larger_text": true}')$$, '23514');
select public.set_settings(test.noted('ben')::uuid, test.noted('large')::jsonb);
select test.as_person('user_mallory');
select test.refused('no other family can', $$select public.set_settings(test.noted('ben')::uuid, test.noted('s')::jsonb)$$, '42501');
select test.as_person('user_ben');
select test.refused('and no member', $$select public.set_settings(test.noted('ben')::uuid, test.noted('s')::jsonb)$$, 'only_for_guardians');
select test.as_person('');
select test.is('the phone finds the change', public.look(repeat('c', 43)) #> '{family,members,1,settings}', test.noted('large')::jsonb);
select test.is('and who made it', public.look(repeat('c', 43)) #>> '{family,members,1,settings_by}', 'Ann');
select test.is('a phone that missed a change does not undo it', public.report_settings(test.noted('s')::jsonb, 1, repeat('c', 43)), null::integer);
select test.is('one that saw it can say what the member changed', public.report_settings(test.noted('s')::jsonb, 2, repeat('c', 43)), 3);
select test.refused('a guardian does not say yes for anybody', $$select public.open_settings(test.noted('s')::jsonb, repeat('a', 43))$$, 'not_signed_in');
select public.open_settings(null, repeat('c', 43));
select test.is('a no counts at once, from a phone too', public.look(repeat('c', 43)) #> '{family,members,1,settings}', null::jsonb);
select test.is('and then nothing is reported', public.report_settings(test.noted('s')::jsonb, 4, repeat('c', 43)), null::integer);
select test.refused('only the server forgets a number', $$select public.forget_token('second-phone-of-ann:AAAA')$$, '42501');
reset role;
select test.is('the key itself is not kept', (select count(*) from public.phones p where p::text like '%' || repeat('a', 43) || '%'), 0::bigint);
update public.alerts set sent_at = now() - interval '1 hour' where kind = 'scam';
insert into public.push_tokens (member_id, token) select id, 'phone-from-before:AAAA' from public.members where user_id = 'user_ann';
set role service_role;
select test.is('every phone of a guardian rings', (select string_agg(t, ' ' order by t) from public.alerts a, jsonb_array_elements_text(public.alert_to_send(a.id) -> 'tokens') t where a.kind = 'scam' and a.at > now() - interval '1 minute'),
  'first-phone-of-ann:AAAA phone-from-before:AAAA second-phone-of-ann:AAAA');
select public.forget_token('second-phone-of-ann:AAAA');
select public.forget_token('phone-from-before:AAAA');
reset role;
select test.is('until Google says it is gone', (select count(token) from public.phones) + (select count(*) from public.push_tokens), 1::bigint);
select test.as_person('user_ben');
select public.share_alerts(true);
select test.is('the same alert twice is one', public.raise_alert('scam', (select at from public.alerts where kind = 'scam')), null::uuid);
select test.as_person('');
select public.forget_phone(repeat('b', 43));
select test.refused('a phone that signed out is forgotten', $$select public.look(repeat('b', 43))$$, 'phone_unknown');
select test.as_person('user_ann');
select public.set_phone(repeat(n::text, 43)) from generate_series(1, 6) n;
reset role;
select test.is('five phones are enough', (select count(*) from public.phones p join public.members m on m.id = p.member_id where m.name = 'Ann'), 5::bigint);
select test.as_person('user_ann');
select public.remove_member((public.my_family() #>> '{members,1,id}')::uuid);
select test.as_person('');
select test.refused('whoever is removed takes their phones along', $$select public.look(repeat('c', 43))$$, 'phone_unknown');
select test.as_person('user_ann');
select public.leave_family();
reset role;

-- ── What is old is forgotten, every night ──
insert into public.alerts (family_id, member_id, kind, at)
  select family_id, id, 'scam', now() - age from public.members, unnest(array[interval '29 days', interval '31 days']) age where user_id = 'user_mallory';
insert into public.invites (code, family_id, role, expires_at) select 'AAAA2222', family_id, 'member', now() - interval '1 day' from public.members where user_id = 'user_mallory';
select private.forget();
select test.is('alerts go after 30 days', (select count(*) from public.alerts), 1::bigint);
select test.is('and codes when they have run out', (select count(*) from public.invites where expires_at < now()), 0::bigint);
select test.as_person('user_mallory');
select test.refused('the app cannot start that', 'select private.forget()', '42501');
reset role;
\echo All of it holds.

create function public.send_moderated_message(p_user uuid, p_match_id uuid, p_body text)
returns table(id uuid, created_at timestamptz)
language plpgsql security definer set search_path = '' as $$
declare v_body text; v_new_id uuid; v_created timestamptz;
begin
  if p_user is null then raise exception 'Unauthorized'; end if;
  if p_match_id is null or p_body is null then raise exception 'Invalid message'; end if;
  if not private.active_social_user(p_user) then raise exception 'Account unavailable'; end if;
  perform 1 from public.matches m
    where m.id = p_match_id and p_user in (m.user_a, m.user_b) for update;
  if not found then raise exception 'Match not found'; end if;
  v_body := btrim(p_body);
  if not private.message_allowed(v_body) then raise exception 'Mensaje bloqueado por moderacion'; end if;
  insert into public.messages(match_id, sender_id, body)
  values(p_match_id, p_user, v_body) returning messages.id, messages.created_at into v_new_id, v_created;
  return query select v_new_id, v_created;
end $$;
revoke all on function public.send_moderated_message(uuid, uuid, text) from public, anon, authenticated;
grant execute on function public.send_moderated_message(uuid, uuid, text) to service_role;

drop function public.send_message(uuid, text);

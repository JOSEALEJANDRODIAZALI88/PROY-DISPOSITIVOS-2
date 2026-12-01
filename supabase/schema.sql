-- PaceIA · esquema de Supabase (solo perfil social mínimo y geometrías publicadas).
-- Ejecutar en el SQL Editor del proyecto. NO hay tablas de salud: pulso, GPS, actividades e informes son locales.

create table if not exists public.profiles (
  id           uuid primary key references auth.users(id) on delete cascade,
  display_name text not null check (char_length(display_name) between 2 and 40),
  avatar_url   text check (avatar_url is null or avatar_url like 'https://%'),
  created_at   timestamptz not null default now(),
  updated_at   timestamptz not null default now()
);

alter table public.profiles enable row level security;

-- Perfil público mínimo: visible para usuarios autenticados.
create policy "profiles_select_authenticated" on public.profiles
  for select to authenticated using (true);
-- Cada usuario solo crea, modifica y borra SU perfil.
create policy "profiles_insert_own" on public.profiles
  for insert to authenticated with check (auth.uid() = id);
create policy "profiles_update_own" on public.profiles
  for update to authenticated using (auth.uid() = id) with check (auth.uid() = id);
create policy "profiles_delete_own" on public.profiles
  for delete to authenticated using (auth.uid() = id);

-- Crea el perfil automáticamente al registrarse (funciona también con confirmación de correo).
create or replace function public.handle_new_user()
returns trigger language plpgsql security definer set search_path = '' as $$
begin
  insert into public.profiles (id, display_name)
  values (new.id, coalesce(nullif(trim(new.raw_user_meta_data->>'display_name'), ''), 'Usuario'))
  on conflict (id) do nothing;
  return new;
end $$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created after insert on auth.users
  for each row execute function public.handle_new_user();

-- Recorridos publicados voluntariamente: SOLO forma normalizada (0..1). Sin GPS ni salud.
create table if not exists public.shared_routes (
  id         uuid primary key default gen_random_uuid(),
  owner_id   uuid not null references auth.users(id) on delete cascade,
  name       text not null check (char_length(name) between 1 and 80),
  closed     boolean not null default false,
  points     jsonb not null check (jsonb_typeof(points) = 'array'
                                   and jsonb_array_length(points) between 40 and 120),
  created_at timestamptz not null default now()
);

alter table public.shared_routes enable row level security;
create policy "shared_routes_select_authenticated" on public.shared_routes
  for select to authenticated using (true);
create policy "shared_routes_insert_own" on public.shared_routes
  for insert to authenticated with check (auth.uid() = owner_id);
create policy "shared_routes_delete_own" on public.shared_routes
  for delete to authenticated using (auth.uid() = owner_id);

-- Fotos de perfil: bucket público de solo lectura, escritura solo en la carpeta propia.
insert into storage.buckets (id, name, public) values ('avatars', 'avatars', true)
  on conflict (id) do nothing;

create policy "avatars_insert_own" on storage.objects for insert to authenticated
  with check (bucket_id = 'avatars' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "avatars_update_own" on storage.objects for update to authenticated
  using (bucket_id = 'avatars' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "avatars_delete_own" on storage.objects for delete to authenticated
  using (bucket_id = 'avatars' and (storage.foldername(name))[1] = auth.uid()::text);

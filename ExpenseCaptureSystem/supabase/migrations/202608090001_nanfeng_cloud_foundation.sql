-- 南枫云共享账号与加密结构化同步底座。
-- 客户端只提交端到端加密密文；service_role 永远不得进入客户端。

create table if not exists public.nanfeng_account_keys (
    user_id uuid primary key references auth.users(id) on delete cascade,
    key_version integer not null default 1 check (key_version > 0),
    password_wrapped_key text,
    password_salt text,
    password_nonce text,
    recovery_wrapped_key text not null,
    recovery_salt text not null,
    recovery_nonce text not null,
    kdf_iterations integer check (kdf_iterations between 100000 and 2000000),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    constraint nanfeng_account_keys_password_wrapper_complete check (
        (password_wrapped_key is null and password_salt is null and password_nonce is null and kdf_iterations is null)
        or
        (password_wrapped_key is not null and password_salt is not null and password_nonce is not null and kdf_iterations is not null)
    )
);

create table if not exists public.nanfeng_sync_documents (
    user_id uuid not null references auth.users(id) on delete cascade,
    app_id text not null check (app_id ~ '^[a-z0-9][a-z0-9._-]{1,63}$'),
    document_id text not null check (document_id ~ '^[a-z0-9][a-z0-9._-]{1,63}$'),
    revision bigint not null check (revision > 0),
    schema_version integer not null check (schema_version > 0),
    ciphertext text not null,
    nonce text not null,
    ciphertext_sha256 text not null check (ciphertext_sha256 ~ '^[0-9a-f]{64}$'),
    byte_size integer not null check (byte_size between 1 and 16777216),
    device_id uuid not null,
    updated_at timestamptz not null default now(),
    primary key (user_id, app_id, document_id)
);

create index if not exists nanfeng_sync_documents_owner_updated_idx
    on public.nanfeng_sync_documents (user_id, updated_at desc);

alter table public.nanfeng_account_keys enable row level security;
alter table public.nanfeng_sync_documents enable row level security;

revoke all on public.nanfeng_account_keys from anon;
revoke all on public.nanfeng_sync_documents from anon;
grant select, insert, update on public.nanfeng_account_keys to authenticated;
grant select on public.nanfeng_sync_documents to authenticated;

drop policy if exists nanfeng_account_keys_select_own on public.nanfeng_account_keys;
create policy nanfeng_account_keys_select_own
    on public.nanfeng_account_keys for select to authenticated
    using ((select auth.uid()) = user_id);

drop policy if exists nanfeng_account_keys_insert_own on public.nanfeng_account_keys;
create policy nanfeng_account_keys_insert_own
    on public.nanfeng_account_keys for insert to authenticated
    with check ((select auth.uid()) = user_id);

drop policy if exists nanfeng_account_keys_update_own on public.nanfeng_account_keys;
create policy nanfeng_account_keys_update_own
    on public.nanfeng_account_keys for update to authenticated
    using ((select auth.uid()) = user_id)
    with check ((select auth.uid()) = user_id);

drop policy if exists nanfeng_sync_documents_select_own on public.nanfeng_sync_documents;
create policy nanfeng_sync_documents_select_own
    on public.nanfeng_sync_documents for select to authenticated
    using ((select auth.uid()) = user_id);

create or replace function public.nanfeng_commit_sync_document(
    p_app_id text,
    p_document_id text,
    p_expected_revision bigint,
    p_schema_version integer,
    p_ciphertext text,
    p_nonce text,
    p_ciphertext_sha256 text,
    p_byte_size integer,
    p_device_id uuid
)
returns table(outcome text, committed_revision bigint, remote_revision bigint)
language plpgsql
security definer
set search_path = public
as $$
declare
    v_user_id uuid := auth.uid();
    v_current_revision bigint;
begin
    if v_user_id is null then
        raise exception 'authentication required' using errcode = '28000';
    end if;
    if p_app_id !~ '^[a-z0-9][a-z0-9._-]{1,63}$'
       or p_document_id !~ '^[a-z0-9][a-z0-9._-]{1,63}$'
       or p_expected_revision < 0
       or p_schema_version <= 0
       or p_byte_size <= 0
       or p_byte_size > 16777216
       or p_ciphertext_sha256 !~ '^[0-9a-f]{64}$' then
        raise exception 'invalid sync document' using errcode = '22023';
    end if;

    -- 同一账号、应用、文档的首次创建也必须串行化，避免两个新设备同时首传时
    -- 由主键冲突泄漏成不可解释的服务端错误。
    perform pg_advisory_xact_lock(
        hashtextextended(v_user_id::text || ':' || p_app_id || ':' || p_document_id, 0)
    );

    select revision into v_current_revision
    from public.nanfeng_sync_documents
    where user_id = v_user_id and app_id = p_app_id and document_id = p_document_id
    for update;

    if not found then
        if p_expected_revision <> 0 then
            return query select 'conflict'::text, null::bigint, 0::bigint;
            return;
        end if;
        insert into public.nanfeng_sync_documents (
            user_id, app_id, document_id, revision, schema_version, ciphertext, nonce,
            ciphertext_sha256, byte_size, device_id
        ) values (
            v_user_id, p_app_id, p_document_id, 1, p_schema_version, p_ciphertext, p_nonce,
            p_ciphertext_sha256, p_byte_size, p_device_id
        );
        return query select 'committed'::text, 1::bigint, 1::bigint;
        return;
    end if;

    if v_current_revision <> p_expected_revision then
        return query select 'conflict'::text, null::bigint, v_current_revision;
        return;
    end if;

    update public.nanfeng_sync_documents
    set revision = revision + 1,
        schema_version = p_schema_version,
        ciphertext = p_ciphertext,
        nonce = p_nonce,
        ciphertext_sha256 = p_ciphertext_sha256,
        byte_size = p_byte_size,
        device_id = p_device_id,
        updated_at = now()
    where user_id = v_user_id and app_id = p_app_id and document_id = p_document_id
    returning revision into v_current_revision;

    return query select 'committed'::text, v_current_revision, v_current_revision;
end;
$$;

revoke all on function public.nanfeng_commit_sync_document(
    text, text, bigint, integer, text, text, text, integer, uuid
) from public, anon;
grant execute on function public.nanfeng_commit_sync_document(
    text, text, bigint, integer, text, text, text, integer, uuid
) to authenticated;

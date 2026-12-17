-- Shared helpers and conventions used by every table that follows.
--
-- Conventions (see CLAUDE.md "Database"):
--   * Primary keys are UUIDv7: time-ordered, so B-tree inserts stay append-only like bigint,
--     but not guessable/enumerable across tenants the way sequential ids are.
--   * Strings are TEXT with CHECK length limits; enumerations are TEXT with CHECK (...IN...)
--     so adding a value is a one-line migration (no ALTER TYPE).
--   * Times are TIMESTAMPTZ. Every table has created_at/updated_at; updated_at is maintained
--     by the set_updated_at() trigger so it is correct no matter who writes the row.
--   * Every tenant-owned table has salon_id NOT NULL and UNIQUE (salon_id, id), and child
--     tables reference parents with composite FKs (salon_id, parent_id). The database itself
--     then rejects any row that points at another salon's data.

-- UUIDv7 generator. PostgreSQL 18 ships uuidv7(); until we run 18 this builds one from
-- gen_random_uuid() by overwriting the first 48 bits with the Unix time in milliseconds
-- and setting the version nibble to 7.
CREATE FUNCTION uuid_v7() RETURNS uuid
    LANGUAGE sql VOLATILE PARALLEL SAFE
AS $$
    SELECT encode(
        set_bit(set_bit(
            overlay(uuid_send(gen_random_uuid())
                    PLACING substring(int8send(floor(extract(epoch FROM clock_timestamp()) * 1000)::bigint) FROM 3)
                    FROM 1 FOR 6),
            52, 1), 53, 1),
        'hex')::uuid
$$;

CREATE FUNCTION set_updated_at() RETURNS trigger
    LANGUAGE plpgsql
AS $$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END
$$;

-- Bring the V1 salon table in line with the conventions.
ALTER TABLE salon
    ALTER COLUMN id   SET DEFAULT uuid_v7(),
    ALTER COLUMN name TYPE text,
    ALTER COLUMN plan TYPE text,
    ADD CONSTRAINT salon_name_length CHECK (char_length(name) BETWEEN 1 AND 200),
    ADD CONSTRAINT salon_plan_valid  CHECK (plan IN ('TRIAL', 'STARTER', 'PRO', 'CANCELLED'));

CREATE TRIGGER salon_set_updated_at
    BEFORE UPDATE ON salon
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

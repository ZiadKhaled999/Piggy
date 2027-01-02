-- Piggy Ledger — Referral Attribution Schema, RLS & Atomic Claim RPC for NeonDB
-- Matches `/neon_schema.sql` (Clerk user IDs are TEXT across all synced tables; there is no `public.users` table).
-- Safe & idempotent: can be re-run in the Neon SQL Editor without errors.

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. Crockford/Base32 code generator (excludes confusing 0, O, 1, I)
CREATE OR REPLACE FUNCTION public.generate_referral_code(p_length INTEGER DEFAULT 6)
RETURNS TEXT
LANGUAGE plpgsql
VOLATILE
AS $$
DECLARE
    alphabet CONSTANT TEXT := '23456789ABCDEFGHJKLMNPQRSTUVWXYZ';
    alpha_len CONSTANT INTEGER := 32;
    result TEXT := '';
    idx INTEGER;
    raw_bytes BYTEA;
BEGIN
    IF p_length < 4 OR p_length > 16 THEN
        RAISE EXCEPTION 'referral code length must be between 4 and 16';
    END IF;

    raw_bytes := gen_random_bytes(p_length);
    FOR idx IN 0..(p_length - 1) LOOP
        result := result || substr(alphabet, (get_byte(raw_bytes, idx) % alpha_len) + 1, 1);
    END LOOP;
    RETURN result;
END;
$$;

-- 2. Store each Clerk user's unique shareable referral code, cached profile (for Invited Friends), & invite count
CREATE TABLE IF NOT EXISTS public.referral_profiles (
    user_id TEXT PRIMARY KEY,
    referral_code TEXT UNIQUE NOT NULL DEFAULT public.generate_referral_code(6),
    display_name TEXT,
    avatar_url TEXT,
    referral_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT valid_profile_referral_code CHECK (referral_code ~ '^[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{4,16}$')
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_referral_profiles_code ON public.referral_profiles (referral_code);

-- Backfill existing users from user_preferences if that table exists
DO $$
BEGIN
    IF to_regclass('public.user_preferences') IS NOT NULL THEN
        INSERT INTO public.referral_profiles (user_id)
        SELECT DISTINCT "userId"
        FROM public.user_preferences
        WHERE COALESCE("userId", '') <> ''
        ON CONFLICT (user_id) DO NOTHING;
    END IF;
END;
$$;

-- 3. Track every invite relationship (one inviter per invited user)
CREATE TABLE IF NOT EXISTS public.referrals (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    invited_user_id TEXT NOT NULL UNIQUE REFERENCES public.referral_profiles(user_id) ON DELETE CASCADE,
    inviter_user_id TEXT NOT NULL REFERENCES public.referral_profiles(user_id) ON DELETE CASCADE,
    referral_code_used TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'qualified', 'rewarded')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    qualified_at TIMESTAMPTZ,
    rewarded_at TIMESTAMPTZ,
    CONSTRAINT no_self_invite CHECK (invited_user_id <> inviter_user_id),
    CONSTRAINT valid_referral_code_format CHECK (referral_code_used ~ '^[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{4,16}$')
);

CREATE INDEX IF NOT EXISTS idx_referrals_inviter ON public.referrals (inviter_user_id);

-- 4. Lock down Row Level Security (clients can only read their own rows; mutations go via claim_referral)
ALTER TABLE public.referral_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.referrals ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS referral_profiles_select_own ON public.referral_profiles;
CREATE POLICY referral_profiles_select_own
    ON public.referral_profiles
    FOR SELECT
    USING (
        user_id = NULLIF(current_setting('request.jwt.claim.sub', true), '')
    );

DROP POLICY IF EXISTS referrals_select_own ON public.referrals;
CREATE POLICY referrals_select_own
    ON public.referrals
    FOR SELECT
    USING (
        invited_user_id = NULLIF(current_setting('request.jwt.claim.sub', true), '')
        OR inviter_user_id = NULLIF(current_setting('request.jwt.claim.sub', true), '')
    );

DROP POLICY IF EXISTS referrals_deny_insert ON public.referrals;
CREATE POLICY referrals_deny_insert ON public.referrals FOR INSERT WITH CHECK (false);

DROP POLICY IF EXISTS referrals_deny_update ON public.referrals;
CREATE POLICY referrals_deny_update ON public.referrals FOR UPDATE USING (false);

DROP POLICY IF EXISTS referrals_deny_delete ON public.referrals;
CREATE POLICY referrals_deny_delete ON public.referrals FOR DELETE USING (false);

-- 5. Atomic server-side claim function
-- Called by your Clerk-verified Neon API route (`POST /api/referrals/claim`).
DROP FUNCTION IF EXISTS public.claim_referral(TEXT);
CREATE OR REPLACE FUNCTION public.claim_referral(
    p_referral_code TEXT,
    p_invited_user_id TEXT DEFAULT NULL,
    p_invited_name TEXT DEFAULT NULL,
    p_invited_avatar_url TEXT DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_invited_user_id TEXT;
    v_inviter_user_id TEXT;
    v_code TEXT;
    v_referral_id UUID;
BEGIN
    v_invited_user_id := COALESCE(
        NULLIF(btrim(p_invited_user_id), ''),
        NULLIF(current_setting('request.jwt.claim.sub', true), '')
    );
    IF v_invited_user_id IS NULL THEN
        RAISE EXCEPTION 'authentication_required' USING ERRCODE = '28000';
    END IF;

    v_code := upper(btrim(COALESCE(p_referral_code, '')));
    IF v_code !~ '^[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{4,16}$' THEN
        RAISE EXCEPTION 'invalid_referral_code' USING ERRCODE = '22023';
    END IF;

    -- Reject if this user already claimed an inviter (prevents reinstall replay)
    IF EXISTS (SELECT 1 FROM public.referrals WHERE invited_user_id = v_invited_user_id) THEN
        RAISE EXCEPTION 'referral_already_claimed' USING ERRCODE = '23505';
    END IF;

    SELECT user_id INTO v_inviter_user_id
    FROM public.referral_profiles
    WHERE referral_code = v_code;

    IF v_inviter_user_id IS NULL THEN
        RAISE EXCEPTION 'referral_code_not_found' USING ERRCODE = 'P0002';
    END IF;

    IF v_inviter_user_id = v_invited_user_id THEN
        RAISE EXCEPTION 'self_invite_not_allowed' USING ERRCODE = '23514';
    END IF;

    -- Ensure the invited user has a referral_profiles row (storing name/avatar for GET /api/referrals/invited)
    INSERT INTO public.referral_profiles (user_id, display_name, avatar_url)
    VALUES (
        v_invited_user_id,
        NULLIF(btrim(p_invited_name), ''),
        NULLIF(btrim(p_invited_avatar_url), '')
    )
    ON CONFLICT (user_id) DO UPDATE
    SET
        display_name = COALESCE(EXCLUDED.display_name, public.referral_profiles.display_name),
        avatar_url = COALESCE(EXCLUDED.avatar_url, public.referral_profiles.avatar_url),
        updated_at = now();

    INSERT INTO public.referrals (
        invited_user_id,
        inviter_user_id,
        referral_code_used,
        status
    )
    VALUES (
        v_invited_user_id,
        v_inviter_user_id,
        v_code,
        'pending'
    )
    RETURNING id INTO v_referral_id;

    UPDATE public.referral_profiles
    SET
        referral_count = referral_count + 1,
        updated_at = now()
    WHERE user_id = v_inviter_user_id;

    RETURN jsonb_build_object(
        'status', 'pending',
        'referral_id', v_referral_id,
        'inviter_rewarded', false
    );
END;
$$;

REVOKE ALL ON FUNCTION public.claim_referral(TEXT, TEXT, TEXT, TEXT) FROM PUBLIC;

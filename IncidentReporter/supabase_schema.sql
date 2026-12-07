-- ==============================================================================
-- HAVN / INCIDENTREPORTER — SUPABASE INITIAL DATABASE SCHEMA
-- ==============================================================================
-- Run this entire script in your Supabase Dashboard: SQL Editor -> New Query -> Run
-- ==============================================================================

-- 1. Enable PostGIS for high-performance spatial geo-queries
CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- 2. Incidents Table (Crowdsourced + Polisen reports)
CREATE TABLE IF NOT EXISTS public.incidents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    external_id TEXT,
    is_police_report BOOLEAN DEFAULT false,
    title TEXT NOT NULL,
    details TEXT DEFAULT '',
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    geom GEOMETRY(Point, 4326) GENERATED ALWAYS AS (ST_SetSRID(ST_MakePoint(longitude, latitude), 4326)) STORED,
    category TEXT NOT NULL,
    severity TEXT NOT NULL,
    reported_by TEXT DEFAULT 'Anonymous',
    audio_file_url TEXT,
    audio_duration_seconds DOUBLE PRECISION,
    still_there_count INT DEFAULT 0,
    safe_now_count INT DEFAULT 0,
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW()
);

-- Spatial and Time Indexing
CREATE INDEX IF NOT EXISTS idx_incidents_geom ON public.incidents USING GIST (geom);
CREATE INDEX IF NOT EXISTS idx_incidents_created_at ON public.incidents (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_incidents_external_id ON public.incidents (external_id);

-- 3. Incident Verifications Table ("Still There?" / "Safe Now")
CREATE TABLE IF NOT EXISTS public.incident_verifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    incident_id UUID NOT NULL REFERENCES public.incidents(id) ON DELETE CASCADE,
    device_id TEXT NOT NULL,
    vote_type TEXT NOT NULL CHECK (vote_type IN ('still_there', 'safe_now')),
    created_at TIMESTAMPTZ DEFAULT NOW(),
    UNIQUE(incident_id, device_id)
);

CREATE INDEX IF NOT EXISTS idx_verifications_incident ON public.incident_verifications (incident_id);

-- Trigger to recalculate verification counts on vote
CREATE OR REPLACE FUNCTION public.recompute_incident_votes()
RETURNS TRIGGER AS $$
BEGIN
    UPDATE public.incidents
    SET 
        still_there_count = (SELECT COUNT(*) FROM public.incident_verifications WHERE incident_id = NEW.incident_id AND vote_type = 'still_there'),
        safe_now_count = (SELECT COUNT(*) FROM public.incident_verifications WHERE incident_id = NEW.incident_id AND vote_type = 'safe_now'),
        updated_at = NOW()
    WHERE id = NEW.incident_id;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_recompute_votes ON public.incident_verifications;
CREATE TRIGGER trg_recompute_votes
AFTER INSERT OR UPDATE ON public.incident_verifications
FOR EACH ROW EXECUTE FUNCTION public.recompute_incident_votes();

-- 4. Active Walks Table ("Walk With Me" Live Tracking)
CREATE TABLE IF NOT EXISTS public.active_walks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    share_code TEXT UNIQUE NOT NULL,
    user_display_name TEXT DEFAULT 'Walker',
    destination_note TEXT,
    target_end_time TIMESTAMPTZ,
    current_latitude DOUBLE PRECISION,
    current_longitude DOUBLE PRECISION,
    status TEXT DEFAULT 'active' CHECK (status IN ('active', 'completed', 'alarm_escalated')),
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_active_walks_share_code ON public.active_walks (share_code);
CREATE INDEX IF NOT EXISTS idx_active_walks_status ON public.active_walks (status);

-- 5. PostGIS Function: Fast Radius Spatial Filter
CREATE OR REPLACE FUNCTION public.get_nearby_incidents(
    user_lat DOUBLE PRECISION,
    user_lng DOUBLE PRECISION,
    radius_meters DOUBLE PRECISION DEFAULT 5000,
    hours_ago INT DEFAULT 24
)
RETURNS SETOF public.incidents
LANGUAGE sql
STABLE
AS $$
    SELECT *
    FROM public.incidents
    WHERE created_at >= (NOW() - (hours_ago || ' hours')::INTERVAL)
      AND ST_DWithin(
          geom::geography,
          ST_SetSRID(ST_MakePoint(user_lng, user_lat), 4326)::geography,
          radius_meters
      )
    ORDER BY created_at DESC;
$$;

-- 6. Grant Permissions & Row Level Security (RLS) Setup
GRANT USAGE ON SCHEMA public TO anon, authenticated;
GRANT ALL ON TABLE public.incidents TO anon, authenticated;
GRANT ALL ON TABLE public.incident_verifications TO anon, authenticated;
GRANT ALL ON TABLE public.active_walks TO anon, authenticated;
GRANT ALL ON ALL SEQUENCES IN SCHEMA public TO anon, authenticated;
GRANT ALL ON ALL ROUTINES IN SCHEMA public TO anon, authenticated;

ALTER TABLE public.incidents ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.incident_verifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.active_walks ENABLE ROW LEVEL SECURITY;

-- Allow anonymous and authenticated users to view active incidents
CREATE POLICY "Allow public read access to incidents"
ON public.incidents FOR SELECT
TO anon, authenticated
USING (true);

-- Allow users to report new incidents
CREATE POLICY "Allow public insert to incidents"
ON public.incidents FOR INSERT
TO anon, authenticated
WITH CHECK (true);

-- Allow public verification votes
CREATE POLICY "Allow public read to verifications"
ON public.incident_verifications FOR SELECT
TO anon, authenticated
USING (true);

CREATE POLICY "Allow public insert/update to verifications"
ON public.incident_verifications FOR ALL
TO anon, authenticated
USING (true)
WITH CHECK (true);

-- Allow active walk tracking read and updates
CREATE POLICY "Allow public read active walks"
ON public.active_walks FOR SELECT
TO anon, authenticated
USING (true);

CREATE POLICY "Allow public manage active walks"
ON public.active_walks FOR ALL
TO anon, authenticated
USING (true)
WITH CHECK (true);

-- 7. Supabase Storage for Voice Memos
INSERT INTO storage.buckets (id, name, public) 
VALUES ('voice-memos', 'voice-memos', true)
ON CONFLICT (id) DO NOTHING;

CREATE POLICY "Allow public memo uploads"
ON storage.objects FOR INSERT
TO anon, authenticated
WITH CHECK (bucket_id = 'voice-memos');

CREATE POLICY "Allow public memo playback"
ON storage.objects FOR SELECT
TO anon, authenticated
USING (bucket_id = 'voice-memos');

-- ==============================================================================
-- 8. AUTHENTICATION, SUBSCRIPTIONS & B2B ORGANIZATIONS (Trygghet Plus / Duty of Care)
-- ==============================================================================

-- 8a. B2B Organizations Table (Universities, Student Unions, Employers, Municipalities)
CREATE TABLE IF NOT EXISTS public.organizations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name TEXT NOT NULL,
    organization_type TEXT NOT NULL DEFAULT 'employer'
        CHECK (organization_type IN ('university', 'employer', 'municipality', 'nonprofit')),
    allowed_domains TEXT[] DEFAULT '{}',
    access_code TEXT UNIQUE,
    max_seats INT DEFAULT 500,
    is_active BOOLEAN DEFAULT true,
    created_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_organizations_access_code ON public.organizations (access_code);

-- 8b. User Profiles Table (linked to Supabase auth.users)
CREATE TABLE IF NOT EXISTS public.user_profiles (
    id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    email TEXT,
    display_name TEXT DEFAULT '',
    subscription_tier TEXT NOT NULL DEFAULT 'free'
        CHECK (subscription_tier IN ('free', 'pro', 'b2b_org')),
    subscription_expires_at TIMESTAMPTZ,
    organization_id UUID REFERENCES public.organizations(id) ON DELETE SET NULL,
    organization_name TEXT,
    is_verified_reporter BOOLEAN DEFAULT false,
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_user_profiles_org ON public.user_profiles (organization_id);

-- Automatically provision a user_profile row whenever a new Supabase Auth user is created
CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    matched_org RECORD;
    user_domain TEXT;
    is_anon BOOLEAN;
BEGIN
    is_anon := COALESCE((NEW.is_anonymous)::BOOLEAN, NEW.email IS NULL);

    -- Check if the user's verified email domain belongs to an active B2B organization
    IF NEW.email IS NOT NULL AND position('@' IN NEW.email) > 0 THEN
        user_domain := lower(split_part(NEW.email, '@', 2));
        SELECT id, name INTO matched_org
        FROM public.organizations
        WHERE is_active = true
          AND user_domain = ANY(allowed_domains)
        LIMIT 1;
    END IF;

    INSERT INTO public.user_profiles (
        id,
        email,
        display_name,
        subscription_tier,
        organization_id,
        organization_name,
        is_verified_reporter
    )
    VALUES (
        NEW.id,
        NEW.email,
        COALESCE(NEW.raw_user_meta_data->>'full_name', NEW.raw_user_meta_data->>'display_name', ''),
        CASE WHEN matched_org.id IS NOT NULL THEN 'b2b_org' ELSE 'free' END,
        matched_org.id,
        matched_org.name,
        NOT is_anon
    )
    ON CONFLICT (id) DO NOTHING;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
AFTER INSERT ON auth.users
FOR EACH ROW EXECUTE FUNCTION public.handle_new_user();

-- 8c. Ownership & Verification Columns on Existing Tables (non-breaking migration)
ALTER TABLE public.incidents
    ADD COLUMN IF NOT EXISTS owner_id UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS is_verified_report BOOLEAN DEFAULT false;

ALTER TABLE public.active_walks
    ADD COLUMN IF NOT EXISTS owner_id UUID REFERENCES auth.users(id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_incidents_owner ON public.incidents (owner_id);
CREATE INDEX IF NOT EXISTS idx_active_walks_owner ON public.active_walks (owner_id);

-- 8d. RPC: Redeem a B2B Organization Access Code (Campus / Workplace Duty of Care)
CREATE OR REPLACE FUNCTION public.redeem_organization_code(code_input TEXT)
RETURNS TABLE (
    organization_id UUID,
    organization_name TEXT,
    organization_type TEXT
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    caller_id UUID := auth.uid();
    cleaned_code TEXT := upper(trim(code_input));
    matched_org RECORD;
BEGIN
    IF caller_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required to redeem an organization code.';
    END IF;

    SELECT o.id, o.name, o.organization_type
    INTO matched_org
    FROM public.organizations o
    WHERE upper(o.access_code) = cleaned_code
      AND o.is_active = true
    LIMIT 1;

    IF matched_org.id IS NULL THEN
        RAISE EXCEPTION 'Invalid or expired organization access code.';
    END IF;

    INSERT INTO public.user_profiles (id, subscription_tier, organization_id, organization_name, updated_at)
    VALUES (caller_id, 'b2b_org', matched_org.id, matched_org.name, NOW())
    ON CONFLICT (id) DO UPDATE
    SET
        subscription_tier = 'b2b_org',
        organization_id = matched_org.id,
        organization_name = matched_org.name,
        updated_at = NOW();

    RETURN QUERY SELECT matched_org.id, matched_org.name, matched_org.organization_type;
END;
$$;

-- 8e. RPC: Auto-claim B2B Organization Membership by Verified Email Domain
CREATE OR REPLACE FUNCTION public.claim_domain_membership()
RETURNS TABLE (
    organization_id UUID,
    organization_name TEXT,
    organization_type TEXT
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    caller_id UUID := auth.uid();
    caller_email TEXT;
    user_domain TEXT;
    matched_org RECORD;
BEGIN
    IF caller_id IS NULL THEN
        RETURN;
    END IF;

    SELECT email INTO caller_email FROM auth.users WHERE id = caller_id;
    IF caller_email IS NULL OR position('@' IN caller_email) = 0 THEN
        RETURN;
    END IF;

    user_domain := lower(split_part(caller_email, '@', 2));

    SELECT o.id, o.name, o.organization_type
    INTO matched_org
    FROM public.organizations o
    WHERE o.is_active = true
      AND user_domain = ANY(o.allowed_domains)
    LIMIT 1;

    IF matched_org.id IS NULL THEN
        RETURN;
    END IF;

    UPDATE public.user_profiles
    SET
        subscription_tier = 'b2b_org',
        organization_id = matched_org.id,
        organization_name = matched_org.name,
        is_verified_reporter = true,
        updated_at = NOW()
    WHERE id = caller_id;

    RETURN QUERY SELECT matched_org.id, matched_org.name, matched_org.organization_type;
END;
$$;

-- 8f. RLS Policies for User Profiles & Organizations
GRANT SELECT, INSERT, UPDATE ON TABLE public.user_profiles TO authenticated;
GRANT SELECT ON TABLE public.organizations TO authenticated;
GRANT EXECUTE ON FUNCTION public.redeem_organization_code(TEXT) TO authenticated;
GRANT EXECUTE ON FUNCTION public.claim_domain_membership() TO authenticated;

ALTER TABLE public.user_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.organizations ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users can view their own profile" ON public.user_profiles;
CREATE POLICY "Users can view their own profile"
ON public.user_profiles FOR SELECT
TO authenticated
USING (auth.uid() = id);

DROP POLICY IF EXISTS "Users can insert their own profile" ON public.user_profiles;
CREATE POLICY "Users can insert their own profile"
ON public.user_profiles FOR INSERT
TO authenticated
WITH CHECK (auth.uid() = id);

DROP POLICY IF EXISTS "Users can update their own profile" ON public.user_profiles;
CREATE POLICY "Users can update their own profile"
ON public.user_profiles FOR UPDATE
TO authenticated
USING (auth.uid() = id)
WITH CHECK (auth.uid() = id);

DROP POLICY IF EXISTS "Authenticated users can read active orgs they belong to" ON public.organizations;
CREATE POLICY "Authenticated users can read active orgs they belong to"
ON public.organizations FOR SELECT
TO authenticated
USING (
    is_active = true AND id IN (
        SELECT organization_id FROM public.user_profiles WHERE id = auth.uid()
    )
);

-- Allow authenticated owners to delete their own crowdsourced incidents
DROP POLICY IF EXISTS "Users can delete their own incidents" ON public.incidents;
CREATE POLICY "Users can delete their own incidents"
ON public.incidents FOR DELETE
TO authenticated
USING (auth.uid() = owner_id);

-- 8g. Seed Sample B2B Partner Organizations (for testing Campus & Corporate Duty of Care)
INSERT INTO public.organizations (name, organization_type, allowed_domains, access_code, max_seats)
VALUES
    ('Uppsala Studentkår', 'university', ARRAY['uu.se', 'student.uu.se'], 'UPPSALA2026', 2500),
    ('Region Stockholm Night Staff', 'employer', ARRAY['regionstockholm.se', 'sll.se', 'ki.se'], 'KAROLINSKA2026', 1500)
ON CONFLICT (access_code) DO NOTHING;


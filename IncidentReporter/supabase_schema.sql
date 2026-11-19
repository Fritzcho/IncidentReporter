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

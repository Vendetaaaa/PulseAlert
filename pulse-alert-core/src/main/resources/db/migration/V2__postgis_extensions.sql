CREATE EXTENSION IF NOT EXISTS postgis;

ALTER TABLE hospitals ADD COLUMN location geometry(Point,4326) NOT NULL;
ALTER TABLE ambulances ADD COLUMN current_location geometry(Point,4326);
ALTER TABLE patients ADD COLUMN current_location geometry(Point,4326);

CREATE INDEX idx_hospitals_location ON hospitals USING GIST (location);
CREATE INDEX idx_ambulances_current_location ON ambulances USING GIST (current_location);
CREATE INDEX idx_patients_current_location ON patients USING GIST (current_location);

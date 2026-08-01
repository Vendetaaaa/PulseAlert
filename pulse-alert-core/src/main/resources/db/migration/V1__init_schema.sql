CREATE TABLE hospitals (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(64) NOT NULL,
    name VARCHAR(255) NOT NULL,
    address VARCHAR(500) NOT NULL,
    total_beds INTEGER NOT NULL,
    available_beds INTEGER NOT NULL,
    er_wait_minutes INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE hospital_specialists (
    hospital_id UUID NOT NULL REFERENCES hospitals(id) ON DELETE CASCADE,
    specialist VARCHAR(120) NOT NULL
);

CREATE TABLE ambulances (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(64) NOT NULL,
    call_sign VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'AVAILABLE',
    assigned_patient_id UUID,
    assigned_hospital_id UUID REFERENCES hospitals(id),
    last_telemetry_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE patients (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id VARCHAR(64) NOT NULL,
    external_reference_id VARCHAR(128),
    ambulance_id UUID REFERENCES ambulances(id),
    severity VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    assigned_hospital_id UUID REFERENCES hospitals(id),
    heart_rate_bpm INTEGER,
    systolic_bp INTEGER,
    diastolic_bp INTEGER,
    oxygen_saturation_pct INTEGER,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_hospitals_tenant_id ON hospitals (tenant_id);
CREATE INDEX idx_hospital_specialists_hospital_id ON hospital_specialists (hospital_id);
CREATE INDEX idx_ambulances_tenant_id ON ambulances (tenant_id);
CREATE INDEX idx_ambulances_assigned_hospital_id ON ambulances (assigned_hospital_id);
CREATE INDEX idx_patients_tenant_id ON patients (tenant_id);
CREATE UNIQUE INDEX idx_patients_tenant_external_ref ON patients (tenant_id, external_reference_id)
    WHERE external_reference_id IS NOT NULL;
CREATE INDEX idx_patients_ambulance_id ON patients (ambulance_id);
CREATE INDEX idx_patients_assigned_hospital_id ON patients (assigned_hospital_id);

# Add these pieces to your existing FastAPI backend.
#
# This is intentionally a patch rather than a replacement for your
# existing backend.py, so your current HR/RR/HRV endpoints remain unchanged.

from pydantic import BaseModel, Field

class GlucoseResearchMeasurement(BaseModel):
    device_id: str = "unknown"
    session_id: str | None = None
    captured_at: str | None = None

    sample_count: int
    duration_ms: int

    red_dc: float | None = None
    green_dc: float | None = None
    blue_dc: float | None = None

    red_ac_rms: float | None = None
    green_ac_rms: float | None = None
    blue_ac_rms: float | None = None

    red_ac_dc: float | None = None
    green_ac_dc: float | None = None
    blue_ac_dc: float | None = None

    red_green_ratio: float | None = None
    red_blue_ratio: float | None = None
    green_blue_ratio: float | None = None

    red_ppg_amplitude: float | None = None
    green_ppg_amplitude: float | None = None
    blue_ppg_amplitude: float | None = None

    red_signal_quality: float | None = None
    green_signal_quality: float | None = None
    blue_signal_quality: float | None = None

    rg_ac_correlation: float | None = None
    rb_ac_correlation: float | None = None
    gb_ac_correlation: float | None = None

    sampling_rate_hz: float | None = None

    # Only populate from a paired reference measurement.
    reference_glucose_mg_dl: float | None = None


# Add this CREATE TABLE block inside init_db(), before connection.commit():

connection.execute(
    """
    CREATE TABLE IF NOT EXISTS glucose_research (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        device_id TEXT,
        session_id TEXT,
        created_at TEXT NOT NULL,
        captured_at TEXT,

        sample_count INTEGER,
        duration_ms INTEGER,

        red_dc REAL,
        green_dc REAL,
        blue_dc REAL,

        red_ac_rms REAL,
        green_ac_rms REAL,
        blue_ac_rms REAL,

        red_ac_dc REAL,
        green_ac_dc REAL,
        blue_ac_dc REAL,

        red_green_ratio REAL,
        red_blue_ratio REAL,
        green_blue_ratio REAL,

        red_ppg_amplitude REAL,
        green_ppg_amplitude REAL,
        blue_ppg_amplitude REAL,

        red_signal_quality REAL,
        green_signal_quality REAL,
        blue_signal_quality REAL,

        rg_ac_correlation REAL,
        rb_ac_correlation REAL,
        gb_ac_correlation REAL,

        sampling_rate_hz REAL,

        reference_glucose_mg_dl REAL,

        raw_json TEXT
    )
    """
)


# Add these endpoints to the existing FastAPI app:

@app.post("/api/glucose-research")
def save_glucose_research(
    measurement: GlucoseResearchMeasurement
):
    created_at = (
        datetime
        .now(timezone.utc)
        .isoformat()
    )

    session_id = (
        measurement.session_id
        or str(uuid.uuid4())
    )

    payload = measurement.model_dump()
    payload["session_id"] = session_id

    connection = get_db()

    cursor = connection.execute(
        """
        INSERT INTO glucose_research (
            device_id,
            session_id,
            created_at,
            captured_at,
            sample_count,
            duration_ms,
            red_dc,
            green_dc,
            blue_dc,
            red_ac_rms,
            green_ac_rms,
            blue_ac_rms,
            red_ac_dc,
            green_ac_dc,
            blue_ac_dc,
            red_green_ratio,
            red_blue_ratio,
            green_blue_ratio,
            red_ppg_amplitude,
            green_ppg_amplitude,
            blue_ppg_amplitude,
            red_signal_quality,
            green_signal_quality,
            blue_signal_quality,
            rg_ac_correlation,
            rb_ac_correlation,
            gb_ac_correlation,
            sampling_rate_hz,
            reference_glucose_mg_dl,
            raw_json
        )
        VALUES (
            ?, ?, ?, ?,
            ?, ?,
            ?, ?, ?,
            ?, ?, ?,
            ?, ?, ?,
            ?, ?, ?,
            ?, ?, ?,
            ?, ?, ?,
            ?, ?, ?,
            ?, ?, ?,
            ?,
            ?,
            ?
        )
        """,
        (
            measurement.device_id,
            session_id,
            created_at,
            measurement.captured_at,

            measurement.sample_count,
            measurement.duration_ms,

            measurement.red_dc,
            measurement.green_dc,
            measurement.blue_dc,

            measurement.red_ac_rms,
            measurement.green_ac_rms,
            measurement.blue_ac_rms,

            measurement.red_ac_dc,
            measurement.green_ac_dc,
            measurement.blue_ac_dc,

            measurement.red_green_ratio,
            measurement.red_blue_ratio,
            measurement.green_blue_ratio,

            measurement.red_ppg_amplitude,
            measurement.green_ppg_amplitude,
            measurement.blue_ppg_amplitude,

            measurement.red_signal_quality,
            measurement.green_signal_quality,
            measurement.blue_signal_quality,

            measurement.rg_ac_correlation,
            measurement.rb_ac_correlation,
            measurement.gb_ac_correlation,

            measurement.sampling_rate_hz,

            measurement.reference_glucose_mg_dl,

            json.dumps(payload)
        )
    )

    connection.commit()
    record_id = cursor.lastrowid
    connection.close()

    return {
        "id": record_id,
        "device_id": measurement.device_id,
        "session_id": session_id,
        "created_at": created_at
    }


@app.get("/api/glucose-research")
def list_glucose_research(
    limit: int = 100
):
    limit = max(1, min(limit, 1000))

    connection = get_db()

    rows = connection.execute(
        """
        SELECT *
        FROM glucose_research
        ORDER BY id DESC
        LIMIT ?
        """,
        (limit,)
    ).fetchall()

    connection.close()

    return [
        dict(row)
        for row in rows
    ]

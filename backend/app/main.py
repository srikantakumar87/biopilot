from pathlib import Path
from datetime import datetime, timezone
import json
import sqlite3
import uuid

from fastapi import FastAPI, File, UploadFile, HTTPException
from fastapi.responses import FileResponse
from pydantic import BaseModel, Field
from app.services.food_analyzer import FoodAnalyzer


BASE_DIR = Path(__file__).resolve().parent.parent

DATA_DIR = BASE_DIR / "data"
LOG_DIR = DATA_DIR / "logs"
SCREENSHOT_DIR = DATA_DIR / "screenshots"
DB_PATH = DATA_DIR / "biopilot.db"
FOOD_IMAGE_DIR = DATA_DIR / "food_images"


for directory in (
    DATA_DIR,
    LOG_DIR,
    SCREENSHOT_DIR,
    FOOD_IMAGE_DIR,
):
    directory.mkdir(
        parents=True,
        exist_ok=True
    )


app = FastAPI(
    title="BioPilot Debug Backend",
    version="0.1.0"
)
food_analyzer = FoodAnalyzer()


def get_db():

    connection = sqlite3.connect(
        DB_PATH
    )

    connection.row_factory = sqlite3.Row

    return connection


def init_db():

    connection = get_db()

    connection.execute(
        """
        CREATE TABLE IF NOT EXISTS measurements (

            id INTEGER PRIMARY KEY AUTOINCREMENT,

            device_id TEXT,

            session_id TEXT,

            created_at TEXT NOT NULL,

            bpm REAL,

            mean_rr REAL,

            mean_hr REAL,

            rmssd REAL,

            sdnn REAL,

            pnn50 REAL,

            respiratory_rate REAL,

            respiratory_confidence REAL,

            peak_count INTEGER,

            rr_count INTEGER,

            signal_quality TEXT,

            raw_json TEXT
        )
        """
    )

    # -----------------------------------------
    # RR diagnostics + quality migration
    # -----------------------------------------

    existing_columns = {
        row["name"]
        for row in connection.execute(
            "PRAGMA table_info(measurements)"
        ).fetchall()
    }

    new_columns = {
        "rr_quality": "TEXT",
        "rr_valid_count": "INTEGER",
        "rr_rejected_count": "INTEGER",
        "rr_corrected_count": "INTEGER",
        "rr_inferred_count": "INTEGER",
        "rr_acceptance_rate": "REAL",
        "rr_correction_rate": "REAL",
        "rr_median": "INTEGER",
        "rr_min": "INTEGER",
        "rr_max": "INTEGER",
        "raw_rr_intervals_json": "TEXT",
        "corrected_rr_intervals_json": "TEXT",
        "rejected_rr_intervals_json": "TEXT",
        "corrected_rr_mappings_json": "TEXT",
        "rr_reference_history_json": "TEXT",
    }

    for column_name, column_type in new_columns.items():

        if column_name not in existing_columns:

            connection.execute(
                f"""
                ALTER TABLE measurements
                ADD COLUMN {column_name} {column_type}
                """
            )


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

                heart_rate_bpm REAL,
                mean_rr REAL,
                mean_hr REAL,
                rmssd REAL,
                sdnn REAL,
                pnn50 REAL,

                respiratory_rate REAL,
                respiratory_confidence REAL,

                signal_quality TEXT,

                raw_json TEXT
            )
            """
        )
    
        # -----------------------------------------
        # Food analysis
        # -----------------------------------------

    connection.execute(
        """
        CREATE TABLE IF NOT EXISTS food_analyses (

            id INTEGER PRIMARY KEY AUTOINCREMENT,

            device_id TEXT,

            session_id TEXT,

            created_at TEXT NOT NULL,

            food_name TEXT,

            calories REAL,

            protein REAL,

            carbohydrates REAL,

            fat REAL,

            fiber REAL,

            confidence REAL,

            image_filename TEXT,

            raw_json TEXT
        )
        """
    )

    
    connection.commit()


    # -----------------------------------------
    # Glucose research physiology migration
    # -----------------------------------------

    existing_glucose_columns = {
        row["name"]
        for row in connection.execute(
            "PRAGMA table_info(glucose_research)"
        ).fetchall()
    }

    glucose_new_columns = {
        "heart_rate_bpm": "REAL",
        "mean_rr": "REAL",
        "mean_hr": "REAL",
        "rmssd": "REAL",
        "sdnn": "REAL",
        "pnn50": "REAL",
        "respiratory_rate": "REAL",
        "respiratory_confidence": "REAL",
        "signal_quality": "TEXT",
    }

    for column_name, column_type in glucose_new_columns.items():

        if column_name not in existing_glucose_columns:

            connection.execute(
                f"""
                ALTER TABLE glucose_research
                ADD COLUMN {column_name} {column_type}
                """
            )

    connection.commit()
    connection.close()


init_db()


class CorrectedRRMapping(BaseModel):

    original: int
    corrected: int


class Measurement(BaseModel):

    device_id: str = "unknown"

    session_id: str | None = None

    bpm: float | None = None

    mean_rr: float | None = None

    mean_hr: float | None = None

    rmssd: float | None = None

    sdnn: float | None = None

    pnn50: float | None = None

    respiratory_rate: float | None = None

    respiratory_confidence: float | None = None

    peak_count: int | None = None

    rr_count: int | None = None

    signal_quality: str | None = None

    # -----------------------------------------
    # RR quality metrics
    # -----------------------------------------

    rr_quality: str | None = None

    rr_valid_count: int | None = None

    rr_rejected_count: int | None = None

    rr_corrected_count: int | None = None

    rr_inferred_count: int | None = None

    rr_acceptance_rate: float | None = None

    rr_correction_rate: float | None = None

    rr_median: int | None = None

    rr_min: int | None = None

    rr_max: int | None = None

    # -----------------------------------------
    # RR diagnostics
    # -----------------------------------------

    raw_rr_intervals: list[int] = Field(
        default_factory=list
    )

    # Complete inferred RR sequence used by HRV
    corrected_rr_intervals: list[int] = Field(
        default_factory=list
    )

    rejected_rr_intervals: list[int] = Field(
        default_factory=list
    )

    corrected_rr_mappings: list[
        CorrectedRRMapping
    ] = Field(
        default_factory=list
    )

    rr_reference_history: list[int] = Field(
        default_factory=list
    )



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

    reference_glucose_mg_dl: float | None = None

    # -----------------------------------------
    # Heart / HRV
    # -----------------------------------------

    heart_rate_bpm: float | None = None
    mean_rr: float | None = None
    mean_hr: float | None = None
    rmssd: float | None = None
    sdnn: float | None = None
    pnn50: float | None = None

    # -----------------------------------------
    # Respiratory
    # -----------------------------------------

    respiratory_rate: float | None = None
    respiratory_confidence: float | None = None

    # -----------------------------------------
    # Overall signal quality
    # -----------------------------------------

    signal_quality: str | None = None


class FoodCandidateResponse(BaseModel):

    food_name: str

    confidence: float

class FoodAnalysisResponse(BaseModel):

    id: int | None = None

    device_id: str

    session_id: str

    food_name: str

    calories: float

    protein: float

    carbohydrates: float

    fat: float

    fiber: float | None = None

    confidence: float

    estimated_weight_g: float | None = None

    image_filename: str | None = None

    candidates: list[FoodCandidateResponse] = Field(
        default_factory=list
    )

    needs_confirmation: bool = True

    nutrition_available: bool = True


@app.get("/")
def root():

    return {
        "service": "BioPilot Debug Backend",
        "status": "ok",
        "version": app.version
    }


@app.get("/api/health")
def health():

    return {
        "status": "ok"
    }



@app.post(
    "/api/food/analyze"
)
async def analyze_food(

    device_id: str = "unknown",

    file: UploadFile = File(...)

):

    session_id = str(
        uuid.uuid4()
    )

    created_at = (
        datetime
        .now(timezone.utc)
        .isoformat()
    )

    filename = Path(
        file.filename or "food.jpg"
    ).name

    timestamp = (
        datetime
        .now(timezone.utc)
        .strftime(
            "%Y%m%d_%H%M%S"
        )
    )

    safe_device_id = "".join(

        character

        for character in device_id

        if character.isalnum()
        or character in (
            "-",
            "_"
        )
    )

    if not safe_device_id:

        safe_device_id = "unknown"

    image_filename = (
        f"{timestamp}_"
        f"{safe_device_id}_"
        f"{filename}"
    )

    image_path = (
        FOOD_IMAGE_DIR /
        image_filename
    )

    image_bytes = await file.read()

    if not image_bytes:

        raise HTTPException(

            status_code=400,

            detail="Empty food image"
        )

    image_path.write_bytes(
        image_bytes
    )

    try:

        # -----------------------------------------
        # AI FOOD ANALYSIS
        # -----------------------------------------

        analysis = (
            food_analyzer
            .analyze(
                str(image_path)
            )
        )

        print()
        print(
            "========== FOOD API ANALYSIS =========="
        )

        print(
            "Food:",
            analysis.food_name
        )

        print(
            "Confidence:",
            analysis.confidence
        )

        print(
            "Weight:",
            analysis.estimated_weight_g
        )

        print(
            "Calories:",
            analysis.calories
        )

        print(
            "Protein:",
            analysis.protein
        )

        print(
            "Carbohydrates:",
            analysis.carbohydrates
        )

        print(
            "Fat:",
            analysis.fat
        )

        print(
            "Fiber:",
            analysis.fiber
        )

        print(
            "Candidates:"
        )

        for candidate in analysis.candidates:

            print(
                f"  {candidate.food_name}: "
                f"{candidate.confidence:.4f}"
            )

        print(
            "========================================"
        )

    except Exception as exception:

        import traceback

        traceback.print_exc()

        if image_path.exists():

            image_path.unlink()

        raise HTTPException(

            status_code=500,

            detail=(
                "Food analysis failed: "
                f"{str(exception)}"
            )
        )

    # -----------------------------------------
    # API RESULT
    # -----------------------------------------

    result = {

        "food_name":
            analysis.food_name,

        "calories":
            analysis.calories,

        "protein":
            analysis.protein,

        "carbohydrates":
            analysis.carbohydrates,

        "fat":
            analysis.fat,

        "fiber":
            analysis.fiber,

        "confidence":
            analysis.confidence,

        "estimated_weight_g":
            analysis.estimated_weight_g,

        "candidates": [

            {

                "food_name":
                    candidate.food_name,

                "confidence":
                    candidate.confidence

            }

            for candidate
            in analysis.candidates

        ]

    }

    payload = {

        "device_id":
            device_id,

        "session_id":
            session_id,

        "created_at":
            created_at,

        "image_filename":
            image_filename,

        **result

    }

    # -----------------------------------------
    # DATABASE
    # -----------------------------------------

    connection = None

    try:

        connection = get_db()

        cursor = connection.execute(

            """
            INSERT INTO food_analyses (

                device_id,

                session_id,

                created_at,

                food_name,

                calories,

                protein,

                carbohydrates,

                fat,

                fiber,

                confidence,

                image_filename,

                raw_json

            )

            VALUES (

                ?, ?, ?, ?, ?,
                ?, ?, ?, ?, ?,
                ?, ?

            )
            """,

            (

                device_id,

                session_id,

                created_at,

                result["food_name"],

                result["calories"],

                result["protein"],

                result["carbohydrates"],

                result["fat"],

                result["fiber"],

                result["confidence"],

                image_filename,

                json.dumps(
                    payload
                )

            )

        )

        connection.commit()

        record_id = (
            cursor.lastrowid
        )

    except Exception as exception:

        import traceback

        print()
        print(
            "========== FOOD DATABASE ERROR =========="
        )

        traceback.print_exc()

        print(
            "========================================="
        )

        if connection is not None:

            connection.rollback()

        raise HTTPException(

            status_code=500,

            detail=(
                "Food database error: "
                f"{str(exception)}"
            )
        )

    finally:

        if connection is not None:

            connection.close()

    # -----------------------------------------
    # FINAL RESPONSE
    # -----------------------------------------

    return {

        "id":
            record_id,

        "device_id":
            device_id,

        "session_id":
            session_id,

        "created_at":
            created_at,

        "image_filename":
            image_filename,

        "estimated_weight_g":
            analysis.estimated_weight_g,

        **result

    }


@app.get("/api/glucose-research")
def list_glucose_research(
    limit: int = 50
):
    limit = max(
        1,
        min(limit, 500)
    )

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

@app.get(
    "/api/food"
)
def list_food_analyses(

    limit: int = 50

):

    limit = max(
        1,
        min(
            limit,
            500
        )
    )

    connection = get_db()

    rows = connection.execute(
        """
        SELECT *
        FROM food_analyses
        ORDER BY id DESC
        LIMIT ?
        """,
        (
            limit,
        )
    ).fetchall()

    connection.close()

    return [

        dict(row)

        for row in rows
    ]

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

            heart_rate_bpm,
            mean_rr,
            mean_hr,
            rmssd,
            sdnn,
            pnn50,

            respiratory_rate,
            respiratory_confidence,

            signal_quality,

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
            ?,
            ?,
            ?, ?, ?, ?, ?, ?,
            ?, ?,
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

            measurement.heart_rate_bpm,
            measurement.mean_rr,
            measurement.mean_hr,
            measurement.rmssd,
            measurement.sdnn,
            measurement.pnn50,

            measurement.respiratory_rate,
            measurement.respiratory_confidence,

            measurement.signal_quality,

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
@app.get("/api/measurements")
def list_measurements(
    limit: int = 50
):

    limit = max(
        1,
        min(limit, 500)
    )

    connection = get_db()

    rows = connection.execute(
        """
        SELECT *
        FROM measurements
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


@app.post("/api/logs")
async def upload_log(
    device_id: str = "unknown",
    file: UploadFile = File(...)
):

    filename = Path(
        file.filename or "app.log"
    ).name

    timestamp = (
        datetime
        .now(timezone.utc)
        .strftime(
            "%Y%m%d_%H%M%S"
        )
    )

    path = (
        LOG_DIR /
        f"{timestamp}_{device_id}_{filename}"
    )

    path.write_bytes(
        await file.read()
    )

    return {
        "status": "saved",
        "path": str(
            path.relative_to(
                BASE_DIR
            )
        )
    }


@app.post("/api/screenshots")
async def upload_screenshot(
    device_id: str = "unknown",
    file: UploadFile = File(...)
):

    filename = Path(
        file.filename or "screenshot.png"
    ).name

    timestamp = (
        datetime
        .now(timezone.utc)
        .strftime(
            "%Y%m%d_%H%M%S"
        )
    )

    path = (
        SCREENSHOT_DIR /
        f"{timestamp}_{device_id}_{filename}"
    )

    path.write_bytes(
        await file.read()
    )

    return {
        "status": "saved",
        "path": str(
            path.relative_to(
                BASE_DIR
            )
        )
    }


@app.get("/api/logs")
def list_logs():

    return [
        {
            "name": path.name,
            "size": path.stat().st_size
        }

        for path in sorted(
            LOG_DIR.iterdir(),
            key=lambda item:
                item.stat().st_mtime,
            reverse=True
        )

        if path.is_file()
    ]


@app.get("/api/screenshots")
def list_screenshots():

    return [
        {
            "name": path.name,
            "size": path.stat().st_size
        }

        for path in sorted(
            SCREENSHOT_DIR.iterdir(),
            key=lambda item:
                item.stat().st_mtime,
            reverse=True
        )

        if path.is_file()
    ]


@app.get(
    "/api/screenshots/{filename}"
)
def get_screenshot(
    filename: str
):

    path = (
        SCREENSHOT_DIR /
        Path(filename).name
    )

    if not path.exists():

        raise HTTPException(
            status_code=404,
            detail="Screenshot not found"
        )

    return FileResponse(path)


@app.get(
    "/api/logs/{filename}"
)
def get_log(
    filename: str
):

    path = (
        LOG_DIR /
        Path(filename).name
    )

    if not path.exists():

        raise HTTPException(
            status_code=404,
            detail="Log not found"
        )

    return FileResponse(
        path,
        media_type="text/plain"
    )

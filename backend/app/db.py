import sqlite3
from pathlib import Path
from app.schemas import DocumentUploadResponse, ExtractedDocumentMetadata

BASE_DIR = Path(__file__).resolve().parent.parent
DB_PATH = BASE_DIR / "data" / "doc_lens.db"


def get_connection() -> sqlite3.Connection:
    DB_PATH.parent.mkdir(parents=True, exist_ok=True)
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    return conn


def init_db() -> None:
    with get_connection() as conn:
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS documents (
                document_id TEXT PRIMARY KEY,
                filename TEXT NOT NULL,
                mime_type TEXT NOT NULL,
                title TEXT NOT NULL,
                merchant TEXT,
                purchase_date TEXT,
                warranty_months INTEGER,
                warranty_end_date TEXT,
                total_amount REAL,
                currency TEXT NOT NULL DEFAULT 'EUR',
                category TEXT NOT NULL,
                raw_text TEXT NOT NULL,
                created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
            )
            """
        )
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS document_chunks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                document_id TEXT NOT NULL,
                chunk_index INTEGER NOT NULL,
                category TEXT NOT NULL,
                purchase_date TEXT,
                content TEXT NOT NULL,
                embedding_json TEXT NOT NULL,
                FOREIGN KEY (document_id) REFERENCES documents(document_id) ON DELETE CASCADE
            )
            """
        )
        conn.commit()


def save_document(record: DocumentUploadResponse) -> None:
    m = record.metadata
    with get_connection() as conn:
        conn.execute(
            """
            INSERT INTO documents (
                document_id, filename, mime_type, title, merchant,
                purchase_date, warranty_months, warranty_end_date,
                total_amount, currency, category, raw_text
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (
                record.document_id,
                record.filename,
                record.mime_type,
                m.title,
                m.merchant,
                m.purchase_date.isoformat() if m.purchase_date else None,
                m.warranty_months,
                m.warranty_end_date.isoformat() if m.warranty_end_date else None,
                m.total_amount,
                m.currency,
                m.category,
                m.raw_text,
            ),
        )
        conn.commit()


def list_documents(
    category: str | None = None,
    expiring_before: str | None = None,
) -> list[DocumentUploadResponse]:
    query = "SELECT * FROM documents WHERE 1=1"
    params: list[object] = []

    if category:
        query += " AND category = ?"
        params.append(category)

    if expiring_before:
        query += " AND warranty_end_date IS NOT NULL AND warranty_end_date <= ?"
        params.append(expiring_before)

    query += " ORDER BY purchase_date DESC, created_at DESC"

    with get_connection() as conn:
        rows = conn.execute(query, params).fetchall()

    results: list[DocumentUploadResponse] = []
    for row in rows:
        metadata = ExtractedDocumentMetadata(
            title=row["title"],
            merchant=row["merchant"],
            purchase_date=row["purchase_date"],
            warranty_months=row["warranty_months"],
            warranty_end_date=row["warranty_end_date"],
            total_amount=row["total_amount"],
            currency=row["currency"],
            category=row["category"],
            raw_text=row["raw_text"],
        )
        results.append(
            DocumentUploadResponse(
                document_id=row["document_id"],
                filename=row["filename"],
                mime_type=row["mime_type"],
                metadata=metadata,
            )
        )

    return results
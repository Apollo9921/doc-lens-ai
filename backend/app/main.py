from contextlib import asynccontextmanager
from uuid import uuid4
from fastapi import BackgroundTasks, FastAPI, File, HTTPException, Query, UploadFile
from fastapi.concurrency import run_in_threadpool
from app.config import settings
from app.db import init_db, list_documents, save_document
from app.schemas import DocumentUploadResponse
from app.services.extractor import extract_document_metadata
from fastapi.responses import StreamingResponse
from app.schemas import ChatRequest
from app.services.rag import index_document_chunks, stream_chat_sse

ALLOWED_MIME_TYPES = {
    "application/pdf",
    "image/jpeg",
    "image/png",
    "image/webp",
}


@asynccontextmanager
async def lifespan(_: FastAPI):
    init_db()
    yield


app = FastAPI(title=settings.app_name, lifespan=lifespan)


def is_capacity_error(exc: Exception) -> bool:
    msg = str(exc).lower()
    return any(token in msg for token in ("high demand", "503", "unavailable"))

@app.post("/api/v1/documents", response_model=DocumentUploadResponse, status_code=201)
async def upload_document(
    background_tasks: BackgroundTasks,
    file: UploadFile = File(...),
) -> DocumentUploadResponse:
    if file.content_type not in ALLOWED_MIME_TYPES:
        raise HTTPException(
            status_code=415,
            detail=f"Tipo de ficheiro não suportado: {file.content_type}. Usa PDF, JPEG, PNG ou WEBP.",
        )

    file_bytes = await file.read()
    if not file_bytes:
        raise HTTPException(status_code=400, detail="O ficheiro enviado está vazio.")

    if not settings.gemini_api_key:
        raise HTTPException(status_code=500, detail="GEMINI_API_KEY não configurada no .env.")

    try:
        metadata = await run_in_threadpool(
            extract_document_metadata,
            file_bytes=file_bytes,
            mime_type=file.content_type,
        )
    except Exception as exc:
        if is_capacity_error(exc):
            raise HTTPException(
                status_code=503,
                detail="Modelo temporariamente sobrecarregado. Tenta novamente dentro de segundos.",
                headers={"Retry-After": "10"},
            ) from exc
        raise HTTPException(status_code=502, detail=f"Falha na extração com IA: {exc}") from exc

    record = DocumentUploadResponse(
        document_id=str(uuid4()),
        filename=file.filename or "documento",
        mime_type=file.content_type,
        metadata=metadata,
    )
    await run_in_threadpool(save_document, record)

    background_tasks.add_task(
        index_document_chunks,
        document_id=record.document_id,
        category=record.metadata.category,
        purchase_date=record.metadata.purchase_date.isoformat() if record.metadata.purchase_date else None,
        raw_text=record.metadata.raw_text,
    )
    return record


@app.get("/api/v1/documents", response_model=list[DocumentUploadResponse])
def get_documents(
    category: str | None = Query(default=None),
    expiring_before: str | None = Query(default=None),
) -> list[DocumentUploadResponse]:
    return list_documents(category=category, expiring_before=expiring_before)

@app.post("/api/v1/chat")
def chat_stream(payload: ChatRequest) -> StreamingResponse:
    if not settings.gemini_api_key:
        raise HTTPException(status_code=500, detail="GEMINI_API_KEY não configurada no .env.")

    return StreamingResponse(
        stream_chat_sse(payload),
        media_type="text/event-stream",
        headers={
            "Cache-Control": "no-cache",
            "Connection": "keep-alive",
        },
    )
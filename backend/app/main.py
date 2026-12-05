from uuid import uuid4
from fastapi import FastAPI, File, HTTPException, UploadFile
from app.config import settings
from app.schemas import DocumentUploadResponse
from app.services.extractor import extract_document_metadata

ALLOWED_MIME_TYPES = {
    "application/pdf",
    "image/jpeg",
    "image/png",
    "image/webp",
}

app = FastAPI(title=settings.app_name)


@app.get("/health")
def health_check() -> dict[str, str]:
    return {
        "status": "ok",
        "environment": settings.app_env,
    }


@app.post("/api/v1/documents", response_model=DocumentUploadResponse, status_code=201)
async def upload_document(file: UploadFile = File(...)) -> DocumentUploadResponse:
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
        metadata = extract_document_metadata(
            file_bytes=file_bytes,
            mime_type=file.content_type,
        )
    except Exception as exc:
        raise HTTPException(status_code=502, detail=f"Falha na extração com IA: {exc}") from exc

    return DocumentUploadResponse(
        document_id=str(uuid4()),
        filename=file.filename or "documento",
        mime_type=file.content_type,
        metadata=metadata,
    )
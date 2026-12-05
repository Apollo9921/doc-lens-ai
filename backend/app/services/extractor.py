from google import genai
from google.genai import types
from app.config import settings
from app.schemas import ExtractedDocumentMetadata


def extract_document_metadata(file_bytes: bytes, mime_type: str) -> ExtractedDocumentMetadata:
    client = genai.Client(api_key=settings.gemini_api_key)

    prompt = (
        "Analisa este documento (fatura, recibo, garantia ou contrato) e extrai os campos pedidos. "
        "Se um campo não existir de forma fiável no documento, devolve null em vez de inventar. "
        "Em raw_text, transcreve o texto principal de forma limpa para futura pesquisa."
    )

    response = client.models.generate_content(
        model="gemini-3.5-flash-lite",
        contents=[
            types.Part.from_bytes(data=file_bytes, mime_type=mime_type),
            prompt,
        ],
        config=types.GenerateContentConfig(
            response_mime_type="application/json",
            response_schema=ExtractedDocumentMetadata,
            temperature=0.1,
        ),
    )

    if response.parsed is None:
        raise ValueError("O modelo não devolveu dados estruturados válidos.")

    return response.parsed
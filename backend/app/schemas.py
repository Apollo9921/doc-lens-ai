from datetime import date
from typing import Literal
from pydantic import BaseModel, Field

DocumentCategory = Literal[
    "Eletrónica",
    "Casa e Eletrodomésticos",
    "Saúde e Bem-estar",
    "Transportes e Mobilidade",
    "Serviços e Contratos",
    "Alimentação e Lazer",
    "Outro",
]


class ExtractedDocumentMetadata(BaseModel):
    title: str = Field(description="Título curto e claro do documento ou produto principal")
    merchant: str | None = Field(default=None, description="Nome da loja, empresa ou entidade emissora")
    purchase_date: date | None = Field(default=None, description="Data de compra ou emissão no formato YYYY-MM-DD")
    warranty_months: int | None = Field(default=None, ge=0, description="Meses de garantia indicados explicitamente no documento")
    warranty_end_date: date | None = Field(default=None, description="Data de fim de garantia no formato YYYY-MM-DD, se explícita")
    total_amount: float | None = Field(default=None, ge=0, description="Valor total pago")
    currency: str = Field(default="EUR", description="Código da moeda em 3 letras, ex.: EUR, USD")
    category: DocumentCategory = Field(default="Outro", description="Categoria mais adequada do documento")
    raw_text: str = Field(description="Texto integral relevante extraído da fatura, recibo ou contrato")


class DocumentUploadResponse(BaseModel):
    document_id: str
    filename: str
    mime_type: str
    metadata: ExtractedDocumentMetadata


class ChatRequest(BaseModel):
    question: str = Field(min_length=1)
    document_id: str | None = None
    category: DocumentCategory | None = None


class SourceCitation(BaseModel):
    document_id: str
    title: str
    merchant: str | None = None
    purchase_date: str | None = None
    chunk_index: int
    score: float
import json
import math
import re
from collections.abc import Iterator
from google import genai
from app.config import settings
from app.db import get_connection
from app.schemas import ChatRequest, SourceCitation


def _get_client() -> genai.Client:
    return genai.Client(api_key=settings.gemini_api_key)


def chunk_text(text: str, chunk_size: int = 500, overlap: int = 80) -> list[str]:
    cleaned = re.sub(r"\s+", " ", text).strip()
    if not cleaned:
        return []
    if len(cleaned) <= chunk_size:
        return [cleaned]

    chunks: list[str] = []
    step = max(1, chunk_size - overlap)
    start = 0
    while start < len(cleaned):
        end = start + chunk_size
        piece = cleaned[start:end].strip()
        if piece:
            chunks.append(piece)
        if end >= len(cleaned):
            break
        start += step
    return chunks


def embed_texts(texts: list[str], task_type: str = "RETRIEVAL_DOCUMENT") -> list[list[float]]:
    if not texts:
        return []
    client = _get_client()
    result = client.models.embed_content(
        model=settings.embedding_model,
        contents=texts,
        config={"task_type": task_type},
    )
    vectors: list[list[float]] = []
    for emb in result.embeddings:
        vectors.append(list(emb.values))
    return vectors


def cosine_similarity(a: list[float], b: list[float]) -> float:
    if len(a) != len(b) or not a:
        return 0.0
    dot = sum(x * y for x, y in zip(a, b))
    norm_a = math.sqrt(sum(x * x for x in a))
    norm_b = math.sqrt(sum(y * y for y in b))
    if norm_a == 0.0 or norm_b == 0.0:
        return 0.0
    return dot / (norm_a * norm_b)


def index_document_chunks(
    document_id: str,
    category: str,
    purchase_date: str | None,
    raw_text: str,
) -> int:
    chunks = chunk_text(raw_text)
    if not chunks:
        return 0

    vectors = embed_texts(chunks, task_type="RETRIEVAL_DOCUMENT")
    with get_connection() as conn:
        conn.execute("DELETE FROM document_chunks WHERE document_id = ?", (document_id,))
        for idx, (chunk, vec) in enumerate(zip(chunks, vectors)):
            conn.execute(
                """
                INSERT INTO document_chunks (
                    document_id, chunk_index, category, purchase_date, content, embedding_json
                )
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                (
                    document_id,
                    idx,
                    category,
                    purchase_date,
                    chunk,
                    json.dumps(vec),
                ),
            )
        conn.commit()
    return len(chunks)


def _detect_category_from_question(question: str) -> str | None:
    q = question.lower()
    mapping = {
        "eletrónica": "Eletrónica",
        "eletronica": "Eletrónica",
        "eletrodomésticos": "Casa e Eletrodomésticos",
        "eletrodomesticos": "Casa e Eletrodomésticos",
        "saúde": "Saúde e Bem-estar",
        "saude": "Saúde e Bem-estar",
        "veterinár": "Saúde e Bem-estar",
        "veterinar": "Saúde e Bem-estar",
        "transporte": "Transportes e Mobilidade",
        "contrato": "Serviços e Contratos",
        "serviço": "Serviços e Contratos",
        "servico": "Serviços e Contratos",
        "alimentação": "Alimentação e Lazer",
        "alimentacao": "Alimentação e Lazer",
    }
    for token, cat in mapping.items():
        if token in q:
            return cat
    return None


def _detect_year_from_question(question: str) -> str | None:
    match = re.search(r"\b(20\d{2})\b", question)
    return match.group(1) if match else None


def _sql_spending_summary(category: str | None, year: str | None) -> str | None:
    clauses = ["total_amount IS NOT NULL"]
    params: list[object] = []

    if category:
        clauses.append("category = ?")
        params.append(category)
    if year:
        clauses.append("purchase_date LIKE ?")
        params.append(f"{year}-%")

    where_sql = " AND ".join(clauses)
    with get_connection() as conn:
        row = conn.execute(
            f"""
            SELECT COUNT(*) AS doc_count, COALESCE(SUM(total_amount), 0) AS total_sum, currency
            FROM documents
            WHERE {where_sql}
            GROUP BY currency
            """,
            params,
        ).fetchone()

    if not row:
        return None

    return (
        f"Resumo SQL (exato): {row['doc_count']} documento(s) encontrado(s), "
        f"total acumulado = {row['total_sum']:.2f} {row['currency']}"
        f"{f' na categoria {category}' if category else ''}"
        f"{f' no ano {year}' if year else ''}."
    )


def hybrid_search(request: ChatRequest, top_k: int = 4) -> tuple[list[dict], str | None]:
    inferred_category = request.category or _detect_category_from_question(request.question)
    inferred_year = _detect_year_from_question(request.question)

    sql_summary = None
    if any(word in request.question.lower() for word in ("quanto", "gastei", "total", "soma", "média", "media")):
        sql_summary = _sql_spending_summary(inferred_category, inferred_year)

    where_parts = ["1=1"]
    params: list[object] = []

    if request.document_id:
        where_parts.append("c.document_id = ?")
        params.append(request.document_id)
    if inferred_category:
        where_parts.append("c.category = ?")
        params.append(inferred_category)
    if inferred_year:
        where_parts.append("c.purchase_date LIKE ?")
        params.append(f"{inferred_year}-%")

    query = f"""
        SELECT
            c.document_id,
            c.chunk_index,
            c.content,
            c.embedding_json,
            d.title,
            d.merchant,
            d.purchase_date,
            d.total_amount,
            d.currency,
            d.category
        FROM document_chunks c
        JOIN documents d ON d.document_id = c.document_id
        WHERE {" AND ".join(where_parts)}
    """

    with get_connection() as conn:
        rows = conn.execute(query, params).fetchall()

    # Fallback sem filtro de categoria/ano se não houver chunks filtrados
    if not rows and not request.document_id:
        with get_connection() as conn:
            rows = conn.execute(
                """
                SELECT
                    c.document_id, c.chunk_index, c.content, c.embedding_json,
                    d.title, d.merchant, d.purchase_date, d.total_amount, d.currency, d.category
                FROM document_chunks c
                JOIN documents d ON d.document_id = c.document_id
                """
            ).fetchall()

    if not rows:
        return [], sql_summary

    query_vec = embed_texts([request.question], task_type="RETRIEVAL_QUERY")[0]
    scored: list[dict] = []
    for row in rows:
        vec = json.loads(row["embedding_json"])
        score = cosine_similarity(query_vec, vec)
        scored.append(
            {
                "document_id": row["document_id"],
                "chunk_index": row["chunk_index"],
                "content": row["content"],
                "title": row["title"],
                "merchant": row["merchant"],
                "purchase_date": row["purchase_date"],
                "total_amount": row["total_amount"],
                "currency": row["currency"],
                "category": row["category"],
                "score": round(score, 4),
            }
        )

    scored.sort(key=lambda item: item["score"], reverse=True)
    return scored[:top_k], sql_summary


def _format_sse_event(event: str, payload: dict) -> str:
    return f"event: {event}\ndata: {json.dumps(payload, ensure_ascii=False)}\n\n"


def stream_chat_sse(request: ChatRequest) -> Iterator[str]:
    matches, sql_summary = hybrid_search(request)

    context_blocks: list[str] = []
    citations: list[SourceCitation] = []

    if sql_summary:
        context_blocks.append(sql_summary)

    for item in matches:
        context_blocks.append(
            f"[Doc: {item['title']} | Loja: {item['merchant']} | Data: {item['purchase_date']} | "
            f"Valor: {item['total_amount']} {item['currency']} | Chunk #{item['chunk_index']}]\n{item['content']}"
        )
        citations.append(
            SourceCitation(
                document_id=item["document_id"],
                title=item["title"],
                merchant=item["merchant"],
                purchase_date=item["purchase_date"],
                chunk_index=item["chunk_index"],
                score=item["score"],
            )
        )

    context_text = "\n\n---\n\n".join(context_blocks) if context_blocks else "Sem documentos relevantes encontrados."

    system_instruction = (
        "Responde em português de Portugal de forma clara, objetiva e factual, com base APENAS no contexto fornecido. "
        "Se houver um resumo SQL exato para totais/contagens, usa esses valores exatos. "
        "Se a informação não constar no contexto, diz explicitamente que não tens dados suficientes."
    )

    prompt = f"Contexto dos documentos:\n{context_text}\n\nPergunta do utilizador:\n{request.question}"

    client = _get_client()
    for chunk in client.models.generate_content_stream(
        model=settings.gemini_model,
        contents=prompt,
        config={"system_instruction": system_instruction, "temperature": 0.2},
    ):
        if chunk.text:
            yield _format_sse_event("token", {"text": chunk.text})

    yield _format_sse_event(
        "sources",
        {"sources": [c.model_dump() for c in citations]},
    )
    yield _format_sse_event("done", {"status": "completed"})
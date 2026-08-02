"""FastAPI entrypoint wiring parser -> extractor -> validator into the
/api/analyze/* endpoints (section 12, 기술 구조).

Run with: uvicorn api.main:app --reload --port 8000  (from the backend/ dir)
"""
from __future__ import annotations

from fastapi import FastAPI, File, HTTPException, UploadFile
from fastapi.middleware.cors import CORSMiddleware

from extractor import disaster_glossary, rule_extractor
from parser.document import Document, parse_pdf, parse_text
from schemas.models import (
    AnalyzeResult,
    AnalyzeTextRequest,
    ExtractedField,
    SourceRef,
)
from simplifier.groq_client import simplify_with_groq
from validator.fact_validator import check_field, validate_fields

app = FastAPI(title="모두알림 API", version="0.1.0")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.get("/api/health")
def health() -> dict[str, str]:
    return {"status": "ok"}


def _to_field(pair: tuple[str, object] | None) -> ExtractedField | None:
    if pair is None:
        return None
    text, para = pair
    source = SourceRef(page=para.page, text=para.text) if para is not None else None
    return ExtractedField(text=text, source=source)


def analyze_document(document: Document) -> AnalyzeResult:
    if not document.paragraphs:
        raise HTTPException(status_code=422, detail="분석할 텍스트가 없습니다.")

    document_type = rule_extractor.extract_document_type(document)

    target = rule_extractor.extract_target(document)
    deadline = rule_extractor.extract_deadline(document)
    location = rule_extractor.extract_location(document)
    money = rule_extractor.extract_money(document)
    contact = rule_extractor.extract_contact(document)
    documents = rule_extractor.extract_required_documents(document)

    full_text = document.full_text
    has_residency = any(k in full_text for k in rule_extractor.RESIDENCY_KEYWORDS)
    has_employment = any(k in full_text for k in rule_extractor.EMPLOYMENT_KEYWORDS)

    disaster_matches = (
        disaster_glossary.match_disaster_terms(full_text)
        if document_type == "재난 안내문"
        else []
    )

    actions = rule_extractor.generate_actions(
        has_target=target is not None,
        has_residency=has_residency,
        has_employment=has_employment,
        documents=documents,
        deadline=deadline[0] if deadline else None,
        location=location[0] if location else None,
        disaster_actions=[m.action for m in disaster_matches] or None,
    )

    summary = rule_extractor.build_summary(
        document_type,
        target[0] if target else None,
        disaster_descriptions=[m.description for m in disaster_matches] or None,
    )

    # AI step (section 8.4): ask an open-weight model (Llama 3.3 via Groq) to
    # translate the raw text directly, so wording the glossary never anticipated
    # still gets a real explanation instead of the generic rule-based fallback.
    # Only replaces summary/actions -- target/deadline/location/money/contact
    # stay rule-based since those need a source paragraph pointer for "원문 근거".
    ai_result = simplify_with_groq(full_text)
    ai_fact_warning = None
    if ai_result is not None:
        summary = ai_result["summary"]
        actions = ai_result["actions"]
        ai_fact_warning = check_field("summary", summary + " " + " ".join(actions), full_text)

    validation_input: dict[str, tuple[str, str] | None] = {}
    for name, pair in (
        ("target", target),
        ("deadline", deadline),
        ("location", location),
        ("money", money),
    ):
        if pair is not None and pair[1] is not None:
            validation_input[name] = (pair[0], pair[1].text)
        else:
            validation_input[name] = None
    validation = validate_fields(validation_input)
    if ai_fact_warning is not None:
        validation.warnings.append(ai_fact_warning)
        validation.status = "warning"

    return AnalyzeResult(
        document_type=document_type,
        summary=summary,
        target=_to_field(target),
        deadline=_to_field(deadline),
        location=_to_field(location),
        money=_to_field(money),
        required_documents=documents,
        contact=_to_field(contact),
        actions=actions,
        validation=validation,
    )


@app.post("/api/analyze/text", response_model=AnalyzeResult)
def analyze_text(payload: AnalyzeTextRequest) -> AnalyzeResult:
    document = parse_text(payload.text)
    return analyze_document(document)


@app.post("/api/analyze/pdf", response_model=AnalyzeResult)
async def analyze_pdf(file: UploadFile = File(...)) -> AnalyzeResult:
    if file.content_type not in ("application/pdf", "application/octet-stream"):
        raise HTTPException(status_code=415, detail="PDF 파일만 업로드할 수 있습니다.")
    pdf_bytes = await file.read()
    try:
        document = parse_pdf(pdf_bytes)
    except ValueError as exc:
        raise HTTPException(status_code=422, detail=str(exc)) from exc
    return analyze_document(document)

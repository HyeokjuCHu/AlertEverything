"""Rule-based extraction of the core fields listed in section 8.3 of the plan:
대상(target), 신청기간/마감일(deadline), 장소(location), 금액(money),
준비물/제출서류(required_documents), 연락처(contact).

This is a v1 baseline meant to be swappable/augmentable with an LLM-based
extractor later (see backend/simplifier) without changing the output schema.
Every match keeps a reference back to the paragraph it came from so the
frontend can show "원문 근거" (section 8.6).
"""
from __future__ import annotations

import re
from dataclasses import dataclass

from parser.document import Document, Paragraph

AGE_RANGE_RE = re.compile(r"만\s*(\d{1,2})\s*세\s*이상\s*(\d{1,2})\s*세\s*이하")
AGE_MIN_RE = re.compile(r"만\s*(\d{1,2})\s*세\s*이상")
DATE_RANGE_RE = re.compile(
    r"(\d{1,2})\s*월\s*(\d{1,2})\s*일\s*(?:부터|~|-)\s*(\d{1,2})\s*월\s*(\d{1,2})\s*일\s*까지"
)
DATE_DEADLINE_RE = re.compile(r"(\d{1,2})\s*월\s*(\d{1,2})\s*일\s*까지")
FULL_DATE_RE = re.compile(r"(\d{4})\s*년\s*(\d{1,2})\s*월\s*(\d{1,2})\s*일")
MONEY_RE = re.compile(r"([\d][\d,]*)\s*(?:만\s*)?원")
PHONE_RE = re.compile(r"0\d{1,2}-\d{3,4}-\d{4}")
LOCATION_RE = re.compile(
    r"[가-힣0-9]{2,12}(?:주민센터|보건소|행정복지센터|시청|구청|병원|학교|센터)"
)
DOCUMENT_KEYWORDS = ("구비서류", "제출서류", "준비물", "필요서류", "지참")
DOCUMENT_ITEM_RE = re.compile(r"[가-힣]{2,10}(?:증|본|서|서류|확인서)")
EMPLOYMENT_KEYWORDS = ("미취업", "구직", "실업")
RESIDENCY_KEYWORDS = ("주민등록", "거주")

DISASTER_KEYWORDS = (
    "재난", "재난문자", "행동요령", "대피", "호우", "폭염", "산불", "지진",
    "열대야", "태풍", "강풍", "한파", "화재위험", "건조주의보", "건조경보",
    "미세먼지", "실종경보", "안전안내",
)
WELFARE_KEYWORDS = ("지원", "공고", "신청", "대상자", "선정")


@dataclass
class Match:
    text: str
    page: int
    source_text: str


def _find(pattern: re.Pattern, document: Document) -> tuple[re.Match, Paragraph] | None:
    for para in document.paragraphs:
        m = pattern.search(para.text)
        if m:
            return m, para
    return None


def _find_all_in_paragraph(pattern: re.Pattern, document: Document) -> list[Match]:
    matches: list[Match] = []
    for para in document.paragraphs:
        for m in pattern.finditer(para.text):
            matches.append(Match(text=m.group(0), page=para.page, source_text=para.text))
    return matches


def extract_document_type(document: Document) -> str:
    text = document.full_text
    if any(k in text for k in DISASTER_KEYWORDS):
        return "재난 안내문"
    if any(k in text for k in WELFARE_KEYWORDS):
        return "복지 공고"
    return "공공 안내문"


def extract_target(document: Document) -> tuple[str, Paragraph] | None:
    result = _find(AGE_RANGE_RE, document)
    descriptors: list[str] = []
    page = None
    source_para = None

    if result:
        m, para = result
        descriptors.append(f"만 {m.group(1)}세 이상 {m.group(2)}세 이하")
        page, source_para = para.page, para
    else:
        result_min = _find(AGE_MIN_RE, document)
        if result_min:
            m, para = result_min
            descriptors.append(f"만 {m.group(1)}세 이상")
            page, source_para = para.page, para

    text = document.full_text
    if any(k in text for k in EMPLOYMENT_KEYWORDS):
        descriptors.append("미취업 상태인 사람")
    if any(k in text for k in RESIDENCY_KEYWORDS):
        descriptors.append("해당 지역에 주민등록이 되어 있는 사람")

    if not descriptors:
        return None

    if source_para is None:
        # No age match but keyword-only match -- point to the first paragraph
        # containing a residency/employment keyword.
        for para in document.paragraphs:
            if any(k in para.text for k in (*EMPLOYMENT_KEYWORDS, *RESIDENCY_KEYWORDS)):
                source_para = para
                page = para.page
                break

    return ", ".join(descriptors), source_para


def extract_deadline(document: Document) -> tuple[str, Paragraph] | None:
    result = _find(DATE_RANGE_RE, document)
    if result:
        m, para = result
        text = f"{int(m.group(1))}월 {int(m.group(2))}일부터 {int(m.group(3))}월 {int(m.group(4))}일까지"
        return text, para

    result = _find(DATE_DEADLINE_RE, document)
    if result:
        m, para = result
        return f"{int(m.group(1))}월 {int(m.group(2))}일까지", para

    result = _find(FULL_DATE_RE, document)
    if result:
        m, para = result
        return f"{m.group(1)}년 {int(m.group(2))}월 {int(m.group(3))}일", para

    return None


def extract_location(document: Document) -> tuple[str, Paragraph] | None:
    result = _find(LOCATION_RE, document)
    if result:
        m, para = result
        return m.group(0), para
    return None


def extract_money(document: Document) -> tuple[str, Paragraph] | None:
    result = _find(MONEY_RE, document)
    if result:
        m, para = result
        return f"{m.group(1)}원", para
    return None


def extract_contact(document: Document) -> tuple[str, Paragraph] | None:
    result = _find(PHONE_RE, document)
    if result:
        m, para = result
        return m.group(0), para
    return None


def extract_required_documents(document: Document) -> list[str]:
    docs: set[str] = set()
    for para in document.paragraphs:
        if any(k in para.text for k in DOCUMENT_KEYWORDS):
            docs.update(DOCUMENT_ITEM_RE.findall(para.text))
    return sorted(docs)


def generate_actions(
    has_target: bool,
    has_residency: bool,
    has_employment: bool,
    documents: list[str],
    deadline: str | None,
    location: str | None,
    disaster_actions: list[str] | None = None,
) -> list[str]:
    actions: list[str] = []
    if disaster_actions:
        actions.extend(disaster_actions)
    if has_target:
        actions.append("자신의 나이가 지원 대상에 포함되는지 확인하세요.")
    if has_residency:
        actions.append("주민등록 주소를 확인하세요.")
    if has_employment:
        actions.append("현재 취업 상태를 확인하세요.")

    # Skip the generic welfare-style prep action for a pure disaster alert
    # (no target/residency/employment/documents) -- "준비물을 확인하세요" makes
    # no sense for a heatwave warning. Keep it whenever there's welfare context,
    # or when there are no disaster actions at all (fully generic fallback).
    is_welfare_context = has_target or has_residency or has_employment or bool(documents)
    if is_welfare_context or not disaster_actions:
        actions.append("필요한 서류를 준비하세요." if documents else "안내문에 필요한 준비물이 있는지 확인하세요.")

    if location:
        actions.append(f"{location}에서 신청하세요." if not deadline else f"{deadline} {location}에서 신청하세요.")
    elif deadline:
        actions.append(f"{deadline} 신청하세요.")
    return actions


def build_summary(
    document_type: str,
    target_text: str | None,
    disaster_descriptions: list[str] | None = None,
) -> str:
    if disaster_descriptions:
        return " ".join(disaster_descriptions[:2])
    if target_text:
        return f"{target_text}에게 안내하는 {document_type}입니다."
    return f"{document_type} 내용을 분석했습니다."

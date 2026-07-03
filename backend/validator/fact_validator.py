"""Fact verification (section 8.7): checks that generated/extracted text
doesn't drop or alter the numeric facts (dates, ages, money, phone numbers)
that appear in the source paragraph it was derived from.

This matters most once an LLM is in the loop (backend/simplifier's
simplify_with_llm) -- a model can silently rewrite "7월 15일" as "7월 5일".
Rule-based extraction is checked too as a safety net against regex bugs.
"""
from __future__ import annotations

import re

from schemas.models import ValidationResult, ValidationWarning

_NUMBER_RE = re.compile(r"\d+")


def _numeric_tokens(text: str) -> set[str]:
    return set(_NUMBER_RE.findall(text))


def check_field(field_name: str, generated_text: str, source_text: str) -> ValidationWarning | None:
    """Flag a field if it contains a number that doesn't trace back to its
    source paragraph (hallucination/drift). A source paragraph is allowed to
    carry more facts than a single narrow field repeats -- e.g. a sentence
    that states both an age range and a deadline -- so this only checks the
    "did we invent something" direction, not "did we repeat everything"."""
    generated_numbers = _numeric_tokens(generated_text)
    source_numbers = _numeric_tokens(source_text)

    unexplained = generated_numbers - source_numbers
    if unexplained:
        return ValidationWarning(
            field=field_name,
            message=f"결과에 원문과 다른 숫자({', '.join(sorted(unexplained))})가 포함되어 있습니다.",
        )
    return None


def check_completeness(generated_text: str, source_text: str) -> ValidationWarning | None:
    """Flag whole-document generated text (e.g. an LLM-simplified summary)
    that drops numeric facts present in the source. Not meant for narrow
    per-field checks -- see `check_field`."""
    generated_numbers = _numeric_tokens(generated_text)
    source_numbers = _numeric_tokens(source_text)

    missing = source_numbers - generated_numbers
    if missing:
        return ValidationWarning(
            field="summary",
            message=f"원문의 숫자 정보({', '.join(sorted(missing))})가 결과에 반영되지 않았습니다.",
        )
    return None


def validate_fields(fields: dict[str, tuple[str, str] | None]) -> ValidationResult:
    """fields: field_name -> (generated_text, source_text) or None if absent."""
    warnings: list[ValidationWarning] = []
    for field_name, pair in fields.items():
        if pair is None:
            continue
        generated_text, source_text = pair
        warning = check_field(field_name, generated_text, source_text)
        if warning:
            warnings.append(warning)

    status = "warning" if warnings else "passed"
    return ValidationResult(status=status, warnings=warnings)

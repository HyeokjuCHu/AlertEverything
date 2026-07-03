"""Pydantic schemas for the /api/analyze response.

Mirrors the draft JSON contract in section 16 of the project plan so the
frontend can be developed against a fixed shape before every backend module
is fully implemented.
"""
from __future__ import annotations

from typing import Literal

from pydantic import BaseModel, Field


class SourceRef(BaseModel):
    """Points a piece of extracted/generated info back to where it came from."""

    page: int | None = None
    text: str


class ExtractedField(BaseModel):
    text: str
    source: SourceRef | None = None


class ValidationWarning(BaseModel):
    field: str
    message: str


class ValidationResult(BaseModel):
    status: Literal["passed", "warning"] = "passed"
    warnings: list[ValidationWarning] = Field(default_factory=list)


class AnalyzeResult(BaseModel):
    document_type: str
    summary: str
    target: ExtractedField | None = None
    deadline: ExtractedField | None = None
    location: ExtractedField | None = None
    money: ExtractedField | None = None
    required_documents: list[str] = Field(default_factory=list)
    contact: ExtractedField | None = None
    actions: list[str] = Field(default_factory=list)
    validation: ValidationResult = Field(default_factory=ValidationResult)


class AnalyzeTextRequest(BaseModel):
    text: str

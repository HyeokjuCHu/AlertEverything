"""Turns raw input (PDF bytes or plain text) into a page/paragraph-indexed
Document, so every downstream extraction can point back to "where" a piece
of information came from (section 8.6, "원문 근거 표시").
"""
from __future__ import annotations

from dataclasses import dataclass, field


@dataclass
class Paragraph:
    page: int
    index: int
    text: str


@dataclass
class Document:
    paragraphs: list[Paragraph] = field(default_factory=list)

    @property
    def full_text(self) -> str:
        return "\n".join(p.text for p in self.paragraphs)

    @property
    def page_count(self) -> int:
        return max((p.page for p in self.paragraphs), default=0)


def _split_paragraphs(page_text: str) -> list[str]:
    # A "paragraph" is any non-empty line/block. PDF text extraction rarely
    # preserves blank-line-separated paragraphs, so line-based splitting is
    # the more robust default for administrative notices.
    raw_lines = [line.strip() for line in page_text.splitlines()]
    return [line for line in raw_lines if line]


def parse_text(text: str) -> Document:
    """Wrap raw pasted text (문자/공고문 붙여넣기, section 8.1) as a single-page Document."""
    paragraphs = [
        Paragraph(page=1, index=i, text=line)
        for i, line in enumerate(_split_paragraphs(text))
    ]
    if not paragraphs and text.strip():
        paragraphs = [Paragraph(page=1, index=0, text=text.strip())]
    return Document(paragraphs=paragraphs)


def parse_pdf(pdf_bytes: bytes) -> Document:
    """Extract text per page from a PDF using PyMuPDF.

    Falls back to raising a clear error if the PDF has no extractable text
    layer (e.g. a scanned image) -- that case is handled by backend/ocr.
    """
    import fitz  # PyMuPDF

    paragraphs: list[Paragraph] = []
    with fitz.open(stream=pdf_bytes, filetype="pdf") as doc:
        for page_number, page in enumerate(doc, start=1):
            page_text = page.get_text()
            for i, line in enumerate(_split_paragraphs(page_text)):
                paragraphs.append(Paragraph(page=page_number, index=i, text=line))

    if not paragraphs:
        raise ValueError(
            "PDF에서 텍스트를 추출하지 못했습니다. 스캔 이미지형 PDF는 OCR 처리가 필요합니다."
        )
    return Document(paragraphs=paragraphs)

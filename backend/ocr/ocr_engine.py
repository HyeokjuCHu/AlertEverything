"""Image-based document input (안내문 이미지 업로드, 사진 속 문자 인식 -- section 8.2).

The heavy OCR dependency (easyocr) is intentionally kept out of
requirements.txt (see requirements-optional.txt) so the core API installs
fast. Install requirements-optional.txt to enable this module.
"""
from __future__ import annotations


class OcrNotAvailable(RuntimeError):
    pass


_reader = None


def _get_reader():
    global _reader
    if _reader is None:
        try:
            import easyocr
        except ImportError as exc:  # pragma: no cover - exercised only without extra
            raise OcrNotAvailable(
                "easyocr가 설치되어 있지 않습니다. "
                "pip install -r backend/requirements-optional.txt 로 설치하세요."
            ) from exc
        _reader = easyocr.Reader(["ko", "en"], gpu=False)
    return _reader


def extract_text_from_image(image_bytes: bytes) -> str:
    """Run OCR on a single image and return recognized text, line by line."""
    reader = _get_reader()
    results = reader.readtext(image_bytes, detail=0, paragraph=True)
    return "\n".join(results)

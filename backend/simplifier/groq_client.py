"""Real-time AI simplification via Groq's free-tier hosted inference of
open-weight models (Llama 3.3) -- section 8.4's "AI 변환" step.

Instead of matching against disaster_glossary.py's fixed term list, this asks
the model directly for a plain-Korean summary and action steps, so wording the
glossary never anticipated (대설, 지진해일, 감염병 안내문, ...) still gets a real
translation instead of falling back to a generic sentence.

Returns None (caller falls back to the rule-based/glossary path) when
GROQ_API_KEY isn't set or the request fails, so the rest of the pipeline and
existing tests don't need network access or a key.
"""
from __future__ import annotations

import json
import os
import re

import httpx

GROQ_API_URL = "https://api.groq.com/openai/v1/chat/completions"
DEFAULT_MODEL = "llama-3.3-70b-versatile"

# Llama 3.3 via Groq occasionally leaks a stray non-Korean token into an
# otherwise-Korean sentence (observed repeatedly: "높은 곳으로 ngay 대피하세요").
# Rather than trying to patch the sentence, treat it as a failed generation --
# a garbled/foreign-mixed alert is worse than falling back to the rule-based
# path. A short allowlist keeps legitimate unit abbreviations from tripping this.
_STRAY_WORD_RE = re.compile(r"(?<![0-9A-Za-z°])[a-z]{3,}(?![0-9A-Za-z])")
_ALLOWED_LATIN_WORDS = {"km", "kg", "mm", "cm", "pdf", "tv", "sns", "cctv", "ai", "gps", "ktx"}

SYSTEM_PROMPT = (
    "당신은 재난문자·정부 안내문을 노인이 이해하기 쉬운 말로 바꿔주는 도우미입니다. "
    "다음 규칙을 반드시 지키세요.\n"
    "1. 무슨 상황인지 1~2문장의 쉬운 말로 요약하세요.\n"
    "2. 지금 해야 할 행동을 1~3개, 짧고 구체적인 문장으로 알려주세요.\n"
    "3. 원문의 날짜, 시간, 장소, 금액, 전화번호 등 사실 정보는 절대 바꾸지 말고 "
    "필요하면 그대로 인용하세요.\n"
    "4. 전문 용어(폭염특보, 열대야, 대상자 등)는 초등학생도 알 수 있는 말로 풀어 쓰세요.\n"
    "5. 반드시 한국어로만 답하세요. 영어, 베트남어 등 다른 언어 단어를 절대 섞지 마세요.\n"
    '6. 반드시 이 JSON 형식으로만 답하세요: {"summary": "...", "actions": ["...", "..."]}'
)


def _has_stray_foreign_word(text: str) -> bool:
    return any(
        word.lower() not in _ALLOWED_LATIN_WORDS for word in _STRAY_WORD_RE.findall(text)
    )


def simplify_with_groq(text: str, timeout: float = 15.0) -> dict | None:
    """Returns {"summary": str, "actions": list[str]}, or None if AI
    simplification isn't available right now."""
    api_key = os.environ.get("GROQ_API_KEY")
    if not api_key:
        return None

    model = os.environ.get("GROQ_MODEL", DEFAULT_MODEL)
    try:
        response = httpx.post(
            GROQ_API_URL,
            headers={"Authorization": f"Bearer {api_key}"},
            json={
                "model": model,
                "messages": [
                    {"role": "system", "content": SYSTEM_PROMPT},
                    {"role": "user", "content": text},
                ],
                "temperature": 0.1,
                "response_format": {"type": "json_object"},
            },
            timeout=timeout,
        )
        response.raise_for_status()
        content = response.json()["choices"][0]["message"]["content"]
        parsed = json.loads(content)
        summary = parsed.get("summary")
        actions = parsed.get("actions")
        if not summary or not isinstance(actions, list) or not actions:
            return None

        summary = str(summary)
        actions = [str(a) for a in actions if a]
        if _has_stray_foreign_word(summary) or any(_has_stray_foreign_word(a) for a in actions):
            return None
        return {"summary": summary, "actions": actions}
    except Exception:
        return None

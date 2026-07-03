"""Easy-Korean rewriting (section 8.4).

v1 is rule-based (phrase-table substitution) so the pipeline runs fully
offline without any model weights. `simplify_with_llm` is the integration
point for the open-weight model chosen in week 4 of the schedule (see
requirements-optional.txt) -- it is optional and falls back to the
rule-based pass if no model server is reachable.
"""
from __future__ import annotations

import os
import re

# Longer, exact administrative phrases first (checked as substrings).
PHRASE_REPLACEMENTS: list[tuple[str, str]] = [
    ("구비서류를 지참하여 방문 신청하시기 바랍니다.", "필요한 서류를 가지고 직접 방문해 신청하세요."),
    ("야외활동을 자제하여 주시기 바랍니다.", "가능하면 밖에 나가지 마세요."),
]

# Generic word/ending level replacements, applied after the phrase table.
WORD_REPLACEMENTS: list[tuple[str, str]] = [
    ("하시기 바랍니다", "하세요"),
    ("하여 주시기 바랍니다", "해 주세요"),
    ("자제하여 주시기", "하지 않도록 하시기"),
    ("제출하여야 합니다", "제출해야 합니다"),
    ("지참하여", "가지고"),
    ("지참하시고", "가지고"),
    ("실시합니다", "합니다"),
    ("실시함", "합니다"),
    ("완료하여야", "완료해야"),
    ("~까지 완료", "까지 끝내야"),
    ("해당하는 자", "해당하는 사람"),
    ("귀하", "당신"),
    ("상기", "위"),
    ("관계 법령에 의거", "관련 법에 따라"),
]

_SPLIT_CONNECTIVES = re.compile(r"(며|이며|하고|하며)(?=\s|[가-힣])")


def simplify_sentence(text: str) -> str:
    result = text
    for old, new in PHRASE_REPLACEMENTS:
        result = result.replace(old, new)
    for old, new in WORD_REPLACEMENTS:
        result = result.replace(old, new)
    return result


def simplify_text(text: str) -> str:
    lines = [simplify_sentence(line) for line in text.splitlines()]
    return "\n".join(lines)


def simplify_with_llm(text: str, model: str | None = None) -> str:
    """Best-effort LLM-based simplification via a local Ollama server.

    Controlled by the OLLAMA_HOST env var (e.g. http://localhost:11434).
    Falls back to the rule-based simplifier if Ollama isn't reachable or the
    optional `ollama` package isn't installed -- keeps the API usable without
    a running model server.
    """
    host = os.environ.get("OLLAMA_HOST")
    if not host:
        return simplify_text(text)

    try:
        import ollama

        client = ollama.Client(host=host)
        response = client.generate(
            model=model or os.environ.get("MODU_ALERT_MODEL", "qwen2.5:7b"),
            prompt=(
                "다음 공공 안내문 문장을 짧고 쉬운 한국어로 바꿔줘. "
                "날짜, 금액, 대상 조건 같은 사실 정보는 절대 바꾸지 마.\n\n"
                f"문장: {text}"
            ),
        )
        return response["response"].strip()
    except Exception:
        return simplify_text(text)

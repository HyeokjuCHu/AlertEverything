"""Plain-language glossary for disaster/weather jargon (section 8.4 extension).

Real 재난문자 rarely state a target age group or deadline -- they pack in
alert-level jargon instead ("폭염특보", "열대야", "화재위험경보" ...). The
generic extractor/summary fallback ("재난 안내문 내용을 분석했습니다.") does
not actually explain anything, so this module recognizes the common alert
terms and maps each to a short plain-Korean description and one concrete
action. Rule-based by design (no model weights) -- same category as
backend/simplifier's phrase table, just scoped to disaster terminology.
"""
from __future__ import annotations

import re
from dataclasses import dataclass


@dataclass
class GlossaryMatch:
    label: str
    description: str
    action: str
    position: int


@dataclass
class _Family:
    label: str
    pattern: re.Pattern[str]
    description: str
    action: str


_FAMILIES: list[_Family] = [
    _Family(
        "폭염",
        re.compile(r"폭염(?:주의보|경보|특보)?"),
        "날씨가 매우 덥습니다.",
        "물을 자주 마시고 시원한 곳에서 쉬세요.",
    ),
    _Family(
        "열대야",
        re.compile(r"열대야"),
        "밤에도 기온이 높아 덥습니다.",
        "선풍기나 에어컨을 켜고 시원하게 주무세요.",
    ),
    _Family(
        "태풍",
        re.compile(r"태풍"),
        "강한 바람과 많은 비를 몰고 오는 태풍이 다가옵니다.",
        "창문을 닫아 두고 외출을 자제하세요.",
    ),
    _Family(
        "호우",
        re.compile(r"호우(?:주의보|경보)?"),
        "비가 많이 내립니다.",
        "하천이나 낮은 지역에는 가지 마세요.",
    ),
    _Family(
        "강풍",
        re.compile(r"강풍(?:주의보|경보)?"),
        "바람이 강하게 붑니다.",
        "간판이나 넘어질 수 있는 물건을 조심하세요.",
    ),
    _Family(
        "한파",
        re.compile(r"한파(?:주의보|경보)?"),
        "날씨가 매우 춥습니다.",
        "옷을 따뜻하게 입고 외출을 자제하세요.",
    ),
    _Family(
        "화재위험",
        re.compile(r"건조(?:주의보|경보)|화재위험경보"),
        "날씨가 건조해서 불이 나기 쉽습니다.",
        "담뱃불, 촛불 등 불씨 사용에 주의하세요.",
    ),
    _Family(
        "미세먼지",
        re.compile(r"미세먼지(?:주의보|경보)?"),
        "공기 중에 몸에 해로운 먼지가 많습니다.",
        "마스크를 쓰고 외출을 줄이세요.",
    ),
    _Family(
        "지진",
        re.compile(r"지진"),
        "땅이 흔들리는 지진이 발생했습니다.",
        "책상 아래로 몸을 피하고 흔들림이 멈출 때까지 기다리세요.",
    ),
    _Family(
        "산불",
        re.compile(r"산불"),
        "산에 불이 났습니다.",
        "그 지역 근처에 가지 말고 안내에 따라 대피하세요.",
    ),
    _Family(
        "실종경보",
        re.compile(r"실종\s*경보"),
        "실종된 사람을 찾고 있습니다.",
        "안내된 인상착의를 확인하고, 보이면 경찰에 신고하세요.",
    ),
    _Family(
        "대피",
        re.compile(r"대피(?:명령|안내)?"),
        "위험할 수 있으니 안전한 곳으로 이동해야 합니다.",
        "안내된 장소로 미리 이동하세요.",
    ),
]


def match_disaster_terms(text: str) -> list[GlossaryMatch]:
    """Returns plain-language matches in order of first appearance, one per label."""
    matches: list[GlossaryMatch] = []
    for family in _FAMILIES:
        m = family.pattern.search(text)
        if m:
            matches.append(
                GlossaryMatch(
                    label=family.label,
                    description=family.description,
                    action=family.action,
                    position=m.start(),
                )
            )
    matches.sort(key=lambda match: match.position)
    return matches

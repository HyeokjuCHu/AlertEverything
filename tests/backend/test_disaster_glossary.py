"""Realistic 재난문자 is jargon-heavy (폭염특보/열대야/화재위험경보 ...) and rarely
states an age target or deadline. Without the glossary, the extractor falls
back to a generic, unhelpful summary/action -- these tests pin the plain-
language behavior the glossary is supposed to produce instead.
"""
from extractor import disaster_glossary, rule_extractor
from parser.document import parse_text

HEATWAVE_TEXT = (
    "[안전안내문자] 오늘 낮 최고기온 36도로 폭염특보가 발효되었습니다. "
    "밤사이 열대야가 예상되며, 건조주의보로 화재 위험이 높으니 유의하시기 바랍니다."
)


def test_match_disaster_terms_returns_plain_descriptions_in_order():
    matches = disaster_glossary.match_disaster_terms(HEATWAVE_TEXT)
    labels = [m.label for m in matches]

    assert labels == ["폭염", "열대야", "화재위험"]
    assert all(m.description and m.action for m in matches)


def test_match_disaster_terms_no_match_returns_empty():
    assert disaster_glossary.match_disaster_terms("복지 공고 안내입니다.") == []


def test_document_type_detects_heatwave_alert_without_disaster_word():
    document = parse_text("오늘 밤 열대야가 예상되니 건강에 유의하시기 바랍니다.")
    assert rule_extractor.extract_document_type(document) == "재난 안내문"


def test_build_summary_uses_disaster_descriptions_over_generic_fallback():
    summary = rule_extractor.build_summary(
        "재난 안내문",
        target_text=None,
        disaster_descriptions=["날씨가 매우 덥습니다.", "밤에도 기온이 높아 덥습니다."],
    )
    assert summary == "날씨가 매우 덥습니다. 밤에도 기온이 높아 덥습니다."
    assert "분석했습니다" not in summary


def test_generate_actions_skips_generic_prep_action_for_pure_disaster_alert():
    actions = rule_extractor.generate_actions(
        has_target=False,
        has_residency=False,
        has_employment=False,
        documents=[],
        deadline=None,
        location=None,
        disaster_actions=["물을 자주 마시고 시원한 곳에서 쉬세요."],
    )
    assert actions == ["물을 자주 마시고 시원한 곳에서 쉬세요."]
    assert not any("준비물" in a for a in actions)


def test_generate_actions_keeps_generic_prep_action_when_no_disaster_context():
    actions = rule_extractor.generate_actions(
        has_target=False,
        has_residency=False,
        has_employment=False,
        documents=[],
        deadline=None,
        location=None,
    )
    assert any("준비물" in a for a in actions)

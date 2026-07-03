"""Regression test using the worked example from section 7 of the plan
(입력 문장 / 모두알림 결과) so the extractor stays aligned with the demo script.
"""
from extractor import rule_extractor
from parser.document import parse_text

SAMPLE_SENTENCE = (
    "공고일 기준 해당 지자체에 주민등록상 거주하는 만 19세 이상 34세 이하의 미취업 청년"
    "을 대상으로 하며, 신청 기간은 7월 1일부터 7월 15일까지입니다."
)


def test_extract_target_age_and_conditions():
    document = parse_text(SAMPLE_SENTENCE)
    result = rule_extractor.extract_target(document)

    assert result is not None
    text, para = result
    assert "만 19세 이상 34세 이하" in text
    assert "미취업" in text
    assert "주민등록" in text
    assert para.text == SAMPLE_SENTENCE


def test_extract_deadline_date_range():
    document = parse_text(SAMPLE_SENTENCE)
    result = rule_extractor.extract_deadline(document)

    assert result is not None
    text, para = result
    assert text == "7월 1일부터 7월 15일까지"
    assert para.text == SAMPLE_SENTENCE


def test_extract_deadline_single_date_keeps_space():
    document = parse_text("신청은 8월 20일까지입니다.")
    result = rule_extractor.extract_deadline(document)

    assert result is not None
    text, _ = result
    assert text == "8월 20일까지"


def test_generate_actions_matches_demo_order():
    document = parse_text(SAMPLE_SENTENCE)
    target = rule_extractor.extract_target(document)
    deadline = rule_extractor.extract_deadline(document)
    full_text = document.full_text

    actions = rule_extractor.generate_actions(
        has_target=target is not None,
        has_residency=any(k in full_text for k in rule_extractor.RESIDENCY_KEYWORDS),
        has_employment=any(k in full_text for k in rule_extractor.EMPLOYMENT_KEYWORDS),
        documents=[],
        deadline=deadline[0] if deadline else None,
        location=None,
    )

    assert actions[0] == "자신의 나이가 지원 대상에 포함되는지 확인하세요."
    assert "주민등록 주소를 확인하세요." in actions
    assert "현재 취업 상태를 확인하세요." in actions
    assert any("신청하세요" in a for a in actions)


def test_document_type_detection():
    welfare_doc = parse_text(SAMPLE_SENTENCE)
    assert rule_extractor.extract_document_type(welfare_doc) == "복지 공고"

    disaster_doc = parse_text("호우 특보 발효 중입니다. 야외활동을 자제하여 주시기 바랍니다.")
    assert rule_extractor.extract_document_type(disaster_doc) == "재난 안내문"

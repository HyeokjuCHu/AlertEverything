from fastapi.testclient import TestClient

from api.main import app

client = TestClient(app)

SAMPLE_SENTENCE = (
    "공고일 기준 해당 지자체에 주민등록상 거주하는 만 19세 이상 34세 이하의 미취업 청년"
    "을 대상으로 하며, 신청 기간은 7월 1일부터 7월 15일까지입니다."
)


def test_health():
    response = client.get("/api/health")
    assert response.status_code == 200
    assert response.json() == {"status": "ok"}


def test_analyze_text_end_to_end():
    response = client.post("/api/analyze/text", json={"text": SAMPLE_SENTENCE})
    assert response.status_code == 200

    body = response.json()
    assert body["document_type"] == "복지 공고"
    assert "19세" in body["target"]["text"]
    assert body["target"]["source"]["text"] == SAMPLE_SENTENCE
    assert body["deadline"]["text"] == "7월 1일부터 7월 15일까지"
    assert body["validation"]["status"] == "passed"
    assert len(body["actions"]) >= 3


def test_analyze_text_rejects_empty_input():
    response = client.post("/api/analyze/text", json={"text": ""})
    assert response.status_code == 422


def test_analyze_text_simplifies_disaster_jargon():
    text = (
        "[안전안내문자] 오늘 낮 최고기온 36도로 폭염특보가 발효되었습니다. "
        "밤사이 열대야가 예상되니 유의하시기 바랍니다."
    )
    response = client.post("/api/analyze/text", json={"text": text})
    assert response.status_code == 200

    body = response.json()
    assert body["document_type"] == "재난 안내문"
    assert body["summary"] == "날씨가 매우 덥습니다. 밤에도 기온이 높아 덥습니다."
    assert "물을 자주 마시고 시원한 곳에서 쉬세요." in body["actions"]
    assert not any("준비물" in a for a in body["actions"])

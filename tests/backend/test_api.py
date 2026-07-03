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

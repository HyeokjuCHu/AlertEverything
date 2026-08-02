"""AI simplification (backend/simplifier/groq_client.py) must never touch the
network in tests -- these mock the HTTP call so CI doesn't need a real
GROQ_API_KEY, and pin the fallback/override/fact-check wiring in api/main.py.
"""
import os
from unittest.mock import patch

from fastapi.testclient import TestClient

from api.main import app
from simplifier import groq_client

client = TestClient(app)


def test_simplify_with_groq_returns_none_without_api_key(monkeypatch):
    monkeypatch.delenv("GROQ_API_KEY", raising=False)
    assert groq_client.simplify_with_groq("아무 텍스트") is None


def test_simplify_with_groq_returns_none_on_request_failure(monkeypatch):
    monkeypatch.setenv("GROQ_API_KEY", "fake-key-for-test")
    with patch("httpx.post", side_effect=ConnectionError("network down")):
        assert groq_client.simplify_with_groq("아무 텍스트") is None


def test_analyze_text_uses_ai_summary_when_available(monkeypatch):
    monkeypatch.setenv("GROQ_API_KEY", "fake-key-for-test")
    fake_result = {
        "summary": "산에 눈이 많이 옵니다.",
        "actions": ["외출을 피하세요.", "따뜻하게 입으세요."],
    }
    with patch("api.main.simplify_with_groq", return_value=fake_result):
        response = client.post(
            "/api/analyze/text",
            json={"text": "강원 산간 지역에 대설특보가 발효되었습니다."},
        )
    assert response.status_code == 200
    body = response.json()
    assert body["summary"] == fake_result["summary"]
    assert body["actions"] == fake_result["actions"]
    assert body["validation"]["status"] == "passed"


def test_analyze_text_flags_ai_summary_with_hallucinated_number(monkeypatch):
    monkeypatch.setenv("GROQ_API_KEY", "fake-key-for-test")
    # Source says "8월 20일까지" -- AI output below invents "9월 5일", which
    # should trip the fact-check (check_field) and surface as a warning.
    fake_result = {
        "summary": "9월 5일까지 신청하세요.",
        "actions": ["서류를 준비하세요."],
    }
    with patch("api.main.simplify_with_groq", return_value=fake_result):
        response = client.post(
            "/api/analyze/text",
            json={"text": "지원 신청은 8월 20일까지입니다."},
        )
    assert response.status_code == 200
    body = response.json()
    assert body["validation"]["status"] == "warning"
    assert any("숫자" in w["message"] for w in body["validation"]["warnings"])

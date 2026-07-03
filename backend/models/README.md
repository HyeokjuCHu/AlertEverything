# model-server (week 4 milestone)

Placeholder for the open-weight LLM integration referenced in section 12/13
of the plan (e.g. Qwen/Gemma served through Ollama or vLLM).

Current status: `backend/simplifier/easy_korean.py` already has the
integration point (`simplify_with_llm`, gated by the `OLLAMA_HOST` env var)
so this can be filled in without changing the API contract in
`backend/schemas/models.py`.

Before picking a final model, confirm per section 13 of the plan:

- weights are publicly released (오픈웨이트)
- license permits redistribution / competition use
- runs on a normal laptop within the ~15s per-document budget (section 20)

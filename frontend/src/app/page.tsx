"use client";

import { useState } from "react";
import { analyzePdf, analyzeText, ApiError, type AnalyzeResult } from "@/lib/api";
import { FieldCard } from "@/components/FieldCard";

type InputMode = "text" | "pdf";

function speak(text: string) {
  if (typeof window === "undefined" || !("speechSynthesis" in window)) return;
  window.speechSynthesis.cancel();
  const utterance = new SpeechSynthesisUtterance(text);
  utterance.lang = "ko-KR";
  window.speechSynthesis.speak(utterance);
}

export default function Home() {
  const [mode, setMode] = useState<InputMode>("text");
  const [text, setText] = useState("");
  const [file, setFile] = useState<File | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<AnalyzeResult | null>(null);

  const [largeText, setLargeText] = useState(false);
  const [highContrast, setHighContrast] = useState(false);

  async function handleAnalyze() {
    setError(null);
    setResult(null);
    setLoading(true);
    try {
      const data =
        mode === "text" ? await analyzeText(text) : await analyzePdf(file!);
      setResult(data);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "분석 중 오류가 발생했습니다.");
    } finally {
      setLoading(false);
    }
  }

  const canSubmit =
    !loading && (mode === "text" ? text.trim().length > 0 : file != null);

  return (
    <div
      className={`min-h-screen ${
        highContrast ? "bg-black text-white" : "bg-slate-50 text-slate-900"
      } ${largeText ? "text-xl" : "text-base"}`}
    >
      <main className="mx-auto flex max-w-3xl flex-col gap-6 px-4 py-10">
        <header className="flex flex-col gap-2">
          <h1 className={`font-bold ${largeText ? "text-4xl" : "text-3xl"}`}>
            모두알림
          </h1>
          <p className="opacity-80">
            어려운 공공 안내문을 쉬운 한국어와 단계별 행동지침으로 바꿔드립니다.
          </p>

          <div className="mt-2 flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => setLargeText((v) => !v)}
              className={`rounded-md border px-3 py-1.5 text-sm ${
                highContrast ? "border-white" : "border-slate-300 bg-white"
              }`}
              aria-pressed={largeText}
            >
              {largeText ? "큰 글씨 끄기" : "큰 글씨 모드"}
            </button>
            <button
              type="button"
              onClick={() => setHighContrast((v) => !v)}
              className={`rounded-md border px-3 py-1.5 text-sm ${
                highContrast ? "border-white" : "border-slate-300 bg-white"
              }`}
              aria-pressed={highContrast}
            >
              {highContrast ? "고대비 끄기" : "고대비 모드"}
            </button>
          </div>
        </header>

        <section
          className={`rounded-xl border p-5 ${
            highContrast ? "border-white" : "border-slate-200 bg-white"
          }`}
        >
          <div className="mb-4 flex gap-2">
            <button
              type="button"
              onClick={() => setMode("text")}
              className={`rounded-md px-3 py-1.5 text-sm font-medium ${
                mode === "text"
                  ? "bg-blue-600 text-white"
                  : highContrast
                    ? "border border-white"
                    : "bg-slate-100"
              }`}
            >
              문장 직접 입력
            </button>
            <button
              type="button"
              onClick={() => setMode("pdf")}
              className={`rounded-md px-3 py-1.5 text-sm font-medium ${
                mode === "pdf"
                  ? "bg-blue-600 text-white"
                  : highContrast
                    ? "border border-white"
                    : "bg-slate-100"
              }`}
            >
              PDF 업로드
            </button>
          </div>

          {mode === "text" ? (
            <textarea
              value={text}
              onChange={(e) => setText(e.target.value)}
              placeholder="복지 공고, 재난문자, 학교/병원 안내문을 붙여넣으세요."
              rows={6}
              className={`w-full rounded-md border p-3 ${
                highContrast
                  ? "border-white bg-black text-white"
                  : "border-slate-300"
              }`}
            />
          ) : (
            <input
              type="file"
              accept="application/pdf"
              onChange={(e) => setFile(e.target.files?.[0] ?? null)}
              className="block w-full text-sm"
            />
          )}

          <button
            type="button"
            onClick={handleAnalyze}
            disabled={!canSubmit}
            className="mt-4 w-full rounded-md bg-blue-600 px-4 py-2.5 font-medium text-white disabled:opacity-40"
          >
            {loading ? "분석 중..." : "분석하기"}
          </button>

          {error && (
            <p className="mt-3 rounded-md bg-red-50 p-3 text-sm text-red-700">
              {error}
            </p>
          )}
        </section>

        {result && (
          <section className="flex flex-col gap-4">
            <div
              className={`rounded-xl border p-5 ${
                highContrast ? "border-white" : "border-slate-200 bg-white"
              }`}
            >
              <span className="inline-block rounded-full bg-blue-100 px-3 py-1 text-sm font-medium text-blue-800">
                {result.document_type}
              </span>
              <p className="mt-3 text-lg">{result.summary}</p>
              <button
                type="button"
                onClick={() => speak(`${result.summary}. ${result.actions.join(". ")}`)}
                className={`mt-3 rounded-md border px-3 py-1.5 text-sm ${
                  highContrast ? "border-white" : "border-slate-300"
                }`}
              >
                음성으로 읽어주기
              </button>
            </div>

            {result.validation.status === "warning" && (
              <div className="rounded-xl border border-amber-400 bg-amber-50 p-4 text-amber-900">
                <div className="font-semibold">검증 경고</div>
                <ul className="mt-1 list-disc pl-5 text-sm">
                  {result.validation.warnings.map((w, i) => (
                    <li key={i}>{w.message}</li>
                  ))}
                </ul>
              </div>
            )}

            <div className="grid gap-4 sm:grid-cols-2">
              <FieldCard label="대상" field={result.target} highContrast={highContrast} />
              <FieldCard label="기한" field={result.deadline} highContrast={highContrast} />
              <FieldCard label="장소" field={result.location} highContrast={highContrast} />
              <FieldCard label="금액" field={result.money} highContrast={highContrast} />
              <FieldCard label="연락처" field={result.contact} highContrast={highContrast} />
            </div>

            {result.required_documents.length > 0 && (
              <div
                className={`rounded-xl border p-5 ${
                  highContrast ? "border-white" : "border-slate-200 bg-white"
                }`}
              >
                <div className="font-semibold">준비물 / 제출 서류</div>
                <ul className="mt-2 list-disc pl-5">
                  {result.required_documents.map((doc) => (
                    <li key={doc}>{doc}</li>
                  ))}
                </ul>
              </div>
            )}

            {result.actions.length > 0 && (
              <div
                className={`rounded-xl border p-5 ${
                  highContrast ? "border-white" : "border-slate-200 bg-white"
                }`}
              >
                <div className="font-semibold">지금 해야 할 일</div>
                <ol className="mt-2 list-decimal space-y-1 pl-5">
                  {result.actions.map((action, i) => (
                    <li key={i}>{action}</li>
                  ))}
                </ol>
              </div>
            )}
          </section>
        )}
      </main>
    </div>
  );
}

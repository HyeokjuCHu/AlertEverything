"use client";

import { useState } from "react";
import type { ExtractedField } from "@/lib/api";

export function FieldCard({
  label,
  field,
  highContrast,
}: {
  label: string;
  field: ExtractedField | null;
  highContrast: boolean;
}) {
  const [showSource, setShowSource] = useState(false);

  if (!field) return null;

  return (
    <div
      className={`rounded-lg border p-4 ${
        highContrast
          ? "border-white bg-black text-white"
          : "border-slate-200 bg-white"
      }`}
    >
      <div className="text-sm font-medium opacity-70">{label}</div>
      <div className="mt-1 text-lg font-semibold">{field.text}</div>

      {field.source && (
        <div className="mt-2">
          <button
            type="button"
            onClick={() => setShowSource((v) => !v)}
            className={`text-sm underline underline-offset-2 ${
              highContrast ? "text-yellow-300" : "text-blue-600"
            }`}
          >
            {showSource ? "원문 근거 숨기기" : "원문 근거 보기"}
          </button>
          {showSource && (
            <blockquote
              className={`mt-2 border-l-4 pl-3 text-sm opacity-90 ${
                highContrast ? "border-yellow-300" : "border-slate-300"
              }`}
            >
              {field.source.page != null && (
                <div className="mb-1 opacity-70">
                  {field.source.page}페이지
                </div>
              )}
              {field.source.text}
            </blockquote>
          )}
        </div>
      )}
    </div>
  );
}

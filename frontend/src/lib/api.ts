export type SourceRef = {
  page: number | null;
  text: string;
};

export type ExtractedField = {
  text: string;
  source: SourceRef | null;
};

export type ValidationWarning = {
  field: string;
  message: string;
};

export type ValidationResult = {
  status: "passed" | "warning";
  warnings: ValidationWarning[];
};

export type AnalyzeResult = {
  document_type: string;
  summary: string;
  target: ExtractedField | null;
  deadline: ExtractedField | null;
  location: ExtractedField | null;
  money: ExtractedField | null;
  required_documents: string[];
  contact: ExtractedField | null;
  actions: string[];
  validation: ValidationResult;
};

const API_BASE_URL =
  process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:8000";

export class ApiError extends Error {}

async function parseErrorDetail(response: Response): Promise<string> {
  try {
    const body = await response.json();
    if (typeof body?.detail === "string") return body.detail;
  } catch {
    // ignore, fall through to generic message
  }
  return `요청이 실패했습니다 (${response.status})`;
}

export async function analyzeText(text: string): Promise<AnalyzeResult> {
  const response = await fetch(`${API_BASE_URL}/api/analyze/text`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ text }),
  });
  if (!response.ok) {
    throw new ApiError(await parseErrorDetail(response));
  }
  return response.json();
}

export async function analyzePdf(file: File): Promise<AnalyzeResult> {
  const formData = new FormData();
  formData.append("file", file);
  const response = await fetch(`${API_BASE_URL}/api/analyze/pdf`, {
    method: "POST",
    body: formData,
  });
  if (!response.ok) {
    throw new ApiError(await parseErrorDetail(response));
  }
  return response.json();
}

export function repairCommonJsonIssues(jsonText: string): string {
  // Remove trailing commas before closing object/array brackets.
  const withoutTrailingCommas = jsonText.replace(/,(\s*[}\]])/g, "$1");
  // Insert missing comma between adjacent object elements inside arrays (e.g. `}\n  {`).
  return withoutTrailingCommas.replace(/}(\s*){/g, "},$1{");
}

export function extractJsonObject(raw: string): unknown {
  const trimmed = raw.trim().replace(/^```(?:json)?\s*/i, "").replace(/\s*```$/, "");
  try {
    return JSON.parse(trimmed);
  } catch (directError) {
    const start = trimmed.indexOf("{");
    const end = trimmed.lastIndexOf("}");
    if (start !== -1 && end > start) {
      const slice = trimmed.slice(start, end + 1);
      try {
        return JSON.parse(slice);
      } catch {
        const repaired = repairCommonJsonIssues(slice);
        try {
          return JSON.parse(repaired);
        } catch {
          throw directError;
        }
      }
    }
    throw new Error("Model response did not contain a valid JSON object.");
  }
}

export function formatParseErrorExcerpt(raw: string, err: unknown): string {
  const message = err instanceof Error ? err.message : String(err);
  const posMatch = /position\s+(\d+)/i.exec(message);
  if (posMatch) {
    const pos = Number(posMatch[1]);
    const from = Math.max(0, pos - 100);
    const to = Math.min(raw.length, pos + 100);
    return raw.slice(from, to).replace(/\n/g, "\\n");
  }
  return raw.slice(0, 200).replace(/\n/g, "\\n");
}

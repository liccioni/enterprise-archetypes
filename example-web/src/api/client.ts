/** A failed API call: the ProblemDetail the server sent, or just the status line when the body wasn't JSON. */
export class ApiError extends Error {
  readonly status: number;
  readonly title?: string;
  readonly detail?: string;
  /** The fact a 422 says is missing (rules). */
  readonly fact?: string;
  /** The column a rule-text 400 points at. */
  readonly column?: number;

  constructor(
    status: number,
    message: string,
    problem: { title?: string; detail?: string; fact?: string; column?: number } = {},
  ) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.title = problem.title;
    this.detail = problem.detail;
    this.fact = problem.fact;
    this.column = problem.column;
  }
}

type Params = Record<string, string | number | undefined | null>;

function url(path: string, params?: Params): string {
  const target = new URL(path, window.location.origin);
  for (const [name, value] of Object.entries(params ?? {})) {
    if (value !== undefined && value !== null && value !== "") target.searchParams.set(name, String(value));
  }
  return target.pathname + target.search;
}

function text(value: unknown): string | undefined {
  return typeof value === "string" ? value : undefined;
}

async function failure(response: Response): Promise<ApiError> {
  const fallback = `${response.status} ${response.statusText}`.trim();
  const body: unknown = await response.json().catch(() => null);
  if (typeof body !== "object" || body === null) return new ApiError(response.status, fallback);
  const problem = body as Record<string, unknown>;
  const title = text(problem.title);
  const detail = text(problem.detail);
  return new ApiError(response.status, detail ?? title ?? fallback, {
    title,
    detail,
    fact: text(problem.fact),
    column: typeof problem.column === "number" ? problem.column : undefined,
  });
}

async function call<T>(method: string, path: string, params?: Params, body?: unknown): Promise<T> {
  const response = await fetch(url(path, params), {
    method,
    headers: body === undefined ? undefined : { "Content-Type": "application/json" },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  if (!response.ok) throw await failure(response);
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

export function getJson<T>(path: string, params?: Params): Promise<T> {
  return call<T>("GET", path, params);
}

export function send<T>(method: "POST" | "PUT" | "DELETE", path: string, body?: unknown): Promise<T> {
  return call<T>(method, path, undefined, body);
}

/** One path segment, escaped. */
export const enc = encodeURIComponent;

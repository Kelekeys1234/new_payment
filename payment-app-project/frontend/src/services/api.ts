import axios from "axios";
import { clearStoredAuth, getToken } from "./authStorage";

const baseURL = import.meta.env.VITE_API_BASE_URL || "https://newpayment-production.up.railway.app/api";
let backendReady = false;
let backendWarmup: Promise<void> | null = null;

function delay(ms: number): Promise<void> {
  return new Promise((resolve) => window.setTimeout(resolve, ms));
}

async function waitForBackend(): Promise<void> {
  if (backendReady) return;
  if (!backendWarmup) {
    backendWarmup = (async () => {
      const deadline = Date.now() + 90_000;
      while (Date.now() < deadline) {
        try {
          const { data } = await axios.get<{ status?: string }>(`${baseURL}/health`, { timeout: 10_000 });
          if (data?.status === "UP") {
            backendReady = true;
            return;
          }
        } catch {
          // A sleeping Render instance may reject requests until its cold start completes.
        }
        await delay(4_000);
      }
    })().finally(() => {
      backendWarmup = null;
    });
  }
  await backendWarmup;
}

// Start Render's cold boot while the user is viewing the app, before their first submission.
void waitForBackend();

export const api = axios.create({
  baseURL,
  headers: {
    "Content-Type": "application/json",
  },
});

api.interceptors.request.use((config) => {
  const token = getToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.request.use(async (config) => {
  if (!config.url?.endsWith("/health")) await waitForBackend();
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (axios.isAxiosError(error) && error.response?.status === 401) {
      clearStoredAuth();
    }
    return Promise.reject(error);
  }
);

/**
 * Shape of the error body returned by the backend's GlobalExceptionHandler.
 */
export interface ApiErrorBody {
  message: string;
  status: number;
  timestamp: string;
  details?: string[];
}

/**
 * Extracts a human-readable message from any error thrown by an api.* call,
 * falling back to a generic message if the response isn't in the expected shape.
 */
export function getErrorMessage(error: unknown): string {
  if (axios.isAxiosError(error)) {
    const body = error.response?.data as ApiErrorBody | undefined;
    if (body?.message) {
      return body.message;
    }
    if (error.code === "ERR_NETWORK") {
      return "Could not reach the backend at " + baseURL + ". It may still be waking up; please try again shortly.";
    }
  }
  return "Something went wrong. Please try again.";
}

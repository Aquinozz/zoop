import axios from "axios";

export const API_BASE = process.env.NEXT_PUBLIC_API_URL ?? "/api";

export const TOKEN_KEY = "zoop_token";

// Sem Content-Type fixo: o axios usa JSON para objetos e multipart para FormData.
// Forçar application/json fazia o FormData dos uploads ser serializado como JSON.
export const api = axios.create({
  baseURL: API_BASE,
});

api.interceptors.request.use((config) => {
  if (typeof window !== "undefined") {
    const token = localStorage.getItem(TOKEN_KEY);
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
  }
  return config;
});

let onUnauthorized: (() => void) | null = null;

export function setUnauthorizedHandler(handler: (() => void) | null) {
  onUnauthorized = handler;
}

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const isLogin = String(error?.config?.url ?? "").includes("/auth/login");
    if (error?.response?.status === 401 && !isLogin && typeof window !== "undefined") {
      localStorage.removeItem(TOKEN_KEY);
      onUnauthorized?.();
    }
    return Promise.reject(error);
  }
);

"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useRef,
  useState,
  type ReactNode,
} from "react";
import { api, setUnauthorizedHandler, TOKEN_KEY } from "./api";
import type { UserRole } from "./types";

export interface AuthUser {
  email: string;
  role: UserRole;
  exp?: number;
}

interface AuthContextData {
  user: AuthUser | null;
  token: string | null;
  isAuthenticated: boolean;
  isHydrated: boolean;
  tutorId: number | null;
  prestadorId: number | null;
  nome: string | null;
  fotoUrl: string | null;
  signIn: (token: string) => void;
  signOut: () => void;
  setTutorId: (id: number) => void;
  setPrestadorId: (id: number) => void;
  setNome: (nome: string) => void;
  setFotoUrl: (url: string | null) => void;
}

/** Renova o token quando faltar isso para vencer, desde que tenha havido uso do app na janela de atividade. */
const RENEW_BEFORE_MS = 2 * 60 * 1000;
const ACTIVITY_WINDOW_MS = 15 * 60 * 1000;

const AuthContext = createContext<AuthContextData | undefined>(undefined);

const STORAGE_KEYS = {
  tutorId: "zoop_tutor_id",
  prestadorId: "zoop_prestador_id",
  nome: "zoop_nome",
  fotoUrl: "zoop_foto_url",
};

function parseToken(token: string): AuthUser | null {
  try {
    const base64 = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
    const payload = JSON.parse(atob(base64));
    const role = (payload.roles?.[0] ?? payload.role) as UserRole;
    return { email: payload.sub, role, exp: payload.exp };
  } catch {
    return null;
  }
}

function isExpired(user: AuthUser | null) {
  return !user || (user.exp != null && user.exp * 1000 <= Date.now());
}

export function dashboardPathFor(role?: UserRole | null) {
  return role === "ROLE_PROFISSIONAL" || role === "ROLE_ADMIN" ? "/profissional" : "/tutor";
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [token, setToken] = useState<string | null>(null);
  const [user, setUser] = useState<AuthUser | null>(null);
  const [tutorId, setTutorIdState] = useState<number | null>(null);
  const [prestadorId, setPrestadorIdState] = useState<number | null>(null);
  const [nome, setNomeState] = useState<string | null>(null);
  const [fotoUrl, setFotoUrlState] = useState<string | null>(null);
  const [isHydrated, setIsHydrated] = useState(false);

  const signOut = useCallback(() => {
    localStorage.removeItem(TOKEN_KEY);
    Object.values(STORAGE_KEYS).forEach((key) => localStorage.removeItem(key));
    setToken(null);
    setUser(null);
    setTutorIdState(null);
    setPrestadorIdState(null);
    setNomeState(null);
    setFotoUrlState(null);
  }, []);

  // Lê a sessão só no cliente, depois da hidratação, para o HTML do SSR bater com o primeiro render.
  useEffect(() => {
    const storedToken = localStorage.getItem(TOKEN_KEY);
    const parsed = storedToken ? parseToken(storedToken) : null;
    if (storedToken && !isExpired(parsed)) {
      const storedTutor = localStorage.getItem(STORAGE_KEYS.tutorId);
      const storedPrestador = localStorage.getItem(STORAGE_KEYS.prestadorId);
      /* eslint-disable react-hooks/set-state-in-effect */
      setToken(storedToken);
      setUser(parsed);
      setTutorIdState(storedTutor ? Number(storedTutor) : null);
      setPrestadorIdState(storedPrestador ? Number(storedPrestador) : null);
      setNomeState(localStorage.getItem(STORAGE_KEYS.nome));
      setFotoUrlState(localStorage.getItem(STORAGE_KEYS.fotoUrl));
    } else if (storedToken) {
      signOut();
    }
    setIsHydrated(true);
    /* eslint-enable react-hooks/set-state-in-effect */
  }, [signOut]);

  useEffect(() => {
    setUnauthorizedHandler(signOut);
    return () => setUnauthorizedHandler(null);
  }, [signOut]);

  // Marca a última interação: a sessão só é renovada para quem está usando o app.
  const lastActivity = useRef(0);
  useEffect(() => {
    const mark = () => { lastActivity.current = Date.now(); };
    mark();
    const events = ["pointerdown", "keydown", "scroll"] as const;
    events.forEach((name) => window.addEventListener(name, mark, { passive: true }));
    return () => events.forEach((name) => window.removeEventListener(name, mark));
  }, []);

  // Pouco antes de o JWT vencer: renova se houve uso recente; senão, encerra a sessão no vencimento.
  useEffect(() => {
    if (!user?.exp) return;
    const expiresAt = user.exp * 1000;
    const clamp = (ms: number) => Math.max(0, Math.min(ms, 2 ** 31 - 1));
    const renewTimer = window.setTimeout(() => {
      if (Date.now() - lastActivity.current > ACTIVITY_WINDOW_MS) return;
      api
        .post<{ token: string }>("/usuarios/me/renovar-token")
        .then(({ data }) => {
          localStorage.setItem(TOKEN_KEY, data.token);
          setToken(data.token);
          setUser(parseToken(data.token));
        })
        .catch(() => undefined);
    }, clamp(expiresAt - Date.now() - RENEW_BEFORE_MS));
    const expireTimer = window.setTimeout(signOut, clamp(expiresAt - Date.now()));
    return () => {
      window.clearTimeout(renewTimer);
      window.clearTimeout(expireTimer);
    };
  }, [user, signOut]);

  const signIn = (newToken: string) => {
    localStorage.setItem(TOKEN_KEY, newToken);
    setToken(newToken);
    setUser(parseToken(newToken));
  };

  const setTutorId = (id: number) => {
    localStorage.setItem(STORAGE_KEYS.tutorId, String(id));
    setTutorIdState(id);
  };
  const setPrestadorId = (id: number) => {
    localStorage.setItem(STORAGE_KEYS.prestadorId, String(id));
    setPrestadorIdState(id);
  };
  const setNome = (value: string) => {
    localStorage.setItem(STORAGE_KEYS.nome, value);
    setNomeState(value);
  };
  const setFotoUrl = (url: string | null) => {
    if (url) localStorage.setItem(STORAGE_KEYS.fotoUrl, url);
    else localStorage.removeItem(STORAGE_KEYS.fotoUrl);
    setFotoUrlState(url);
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        token,
        isAuthenticated: !!token,
        isHydrated,
        tutorId,
        prestadorId,
        nome,
        fotoUrl,
        signIn,
        signOut,
        setTutorId,
        setPrestadorId,
        setNome,
        setFotoUrl,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used within AuthProvider");
  return ctx;
}

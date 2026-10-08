import type { UserRole } from "./types";

export interface AuthUser {
  email: string;
  role: UserRole;
  exp?: number;
}

/** Lê o payload do JWT (sem validar a assinatura — isso é papel do backend). */
export function parseToken(token: string): AuthUser | null {
  try {
    const base64 = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
    const payload = JSON.parse(atob(base64));
    const role = (payload.roles?.[0] ?? payload.role) as UserRole;
    return { email: payload.sub, role, exp: payload.exp };
  } catch {
    return null;
  }
}

export function isExpired(user: AuthUser | null, now: number = Date.now()) {
  return !user || (user.exp != null && user.exp * 1000 <= now);
}

export function dashboardPathFor(role?: UserRole | null) {
  if (role === "ROLE_ADMIN") return "/admin";
  return role === "ROLE_PROFISSIONAL" ? "/profissional" : "/tutor";
}

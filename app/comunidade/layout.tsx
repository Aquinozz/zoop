"use client";

import type { ReactNode } from "react";

import { AppShell } from "@/components/zoop/app-shell";
import { dashboardPathFor, useAuth } from "@/lib/auth";

/** A comunidade é a mesma para tutores e profissionais; só o menu lateral muda. */
export default function ComunidadeLayout({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  return <AppShell role={dashboardPathFor(user?.role) === "/tutor" ? "tutor" : "professional"}>{children}</AppShell>;
}

import type { ReactNode } from "react";

import { AppShellPorPapel } from "@/components/zoop/app-shell";

export default function NotificacoesLayout({ children }: { children: ReactNode }) {
  return <AppShellPorPapel>{children}</AppShellPorPapel>;
}

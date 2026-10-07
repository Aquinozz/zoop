import type { ReactNode } from "react";

import { AppShellPorPapel } from "@/components/zoop/app-shell";

/** A comunidade é a mesma para tutores e profissionais; só o menu lateral muda. */
export default function ComunidadeLayout({ children }: { children: ReactNode }) {
  return <AppShellPorPapel>{children}</AppShellPorPapel>;
}

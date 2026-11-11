"use client";

import type { CSSProperties, HTMLAttributes, ReactNode } from "react";
import { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { AlertCircle, Check, ChevronRight, PawPrint, X } from "lucide-react";

import type { StatusTone } from "@/lib/format";

export function PageIntro({
  eyebrow,
  title,
  accent,
  description,
  action,
}: {
  eyebrow?: string;
  title: string;
  accent?: string;
  description: string;
  action?: ReactNode;
}) {
  return (
    <header className="zoop-page-intro zoop-reveal">
      <div>
        {eyebrow && <span className="zoop-eyebrow">{eyebrow}</span>}
        <h1>
          {title} {accent && <strong>{accent}</strong>}
        </h1>
        <p>{description}</p>
      </div>
      {action && <div className="zoop-page-intro__action">{action}</div>}
    </header>
  );
}

export function StatusPill({
  children,
  tone = "success",
}: {
  children: ReactNode;
  tone?: StatusTone;
}) {
  return <span className={`zoop-status zoop-status--${tone}`}>{children}</span>;
}

export function PersonAvatar({
  initials,
  name,
  tone = "green",
  size = "md",
  photoUrl,
}: {
  initials: string;
  name: string;
  tone?: "green" | "gold" | "teal" | "rose";
  size?: "sm" | "md" | "lg";
  photoUrl?: string | null;
}) {
  if (photoUrl) {
    return (
      // eslint-disable-next-line @next/next/no-img-element
      <img className={`zoop-avatar zoop-avatar--${size} zoop-avatar--photo`} src={photoUrl} alt={name} />
    );
  }
  return (
    <span className={`zoop-avatar zoop-avatar--${tone} zoop-avatar--${size}`} role="img" aria-label={name}>
      {initials}
    </span>
  );
}

export function PetAvatar({
  size = "md",
  className = "",
  name,
  photoUrl,
}: {
  size?: "sm" | "md" | "lg" | "hero";
  className?: string;
  name?: string;
  photoUrl?: string | null;
}) {
  if (photoUrl) {
    return (
      // eslint-disable-next-line @next/next/no-img-element
      <img className={`zoop-pet-avatar zoop-pet-avatar--${size} zoop-pet-avatar--photo ${className}`.trim()} src={photoUrl} alt={name ? `Foto de ${name}` : "Foto do pet"} />
    );
  }
  return (
    <span className={`zoop-pet-avatar zoop-pet-avatar--${size} ${className}`.trim()} role="img" aria-label={name ? `Foto de ${name}` : "Sem foto cadastrada"}>
      <span />
    </span>
  );
}

export function AnimatedNumber({
  value,
  suffix = "",
  duration = 900,
}: {
  value: number;
  suffix?: string;
  duration?: number;
}) {
  const [display, setDisplay] = useState(0);

  useEffect(() => {
    const reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    if (reduceMotion) {
      const reducedFrame = requestAnimationFrame(() => setDisplay(value));
      return () => cancelAnimationFrame(reducedFrame);
    }

    let frame = 0;
    const start = performance.now();
    const tick = (now: number) => {
      const progress = Math.min((now - start) / duration, 1);
      const eased = 1 - Math.pow(1 - progress, 3);
      setDisplay(Math.round(value * eased));
      if (progress < 1) frame = requestAnimationFrame(tick);
    };
    frame = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(frame);
  }, [duration, value]);

  return <>{display.toLocaleString("pt-BR")}{suffix}</>;
}

export function TiltCard({
  children,
  className = "",
  ...props
}: HTMLAttributes<HTMLDivElement> & { children: ReactNode }) {
  const ref = useRef<HTMLDivElement>(null);

  function handlePointerMove(event: React.PointerEvent<HTMLDivElement>) {
    const element = ref.current;
    if (!element || window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    const rect = element.getBoundingClientRect();
    const x = (event.clientX - rect.left) / rect.width - 0.5;
    const y = (event.clientY - rect.top) / rect.height - 0.5;
    element.style.setProperty("--tilt-x", `${(-y * 4).toFixed(2)}deg`);
    element.style.setProperty("--tilt-y", `${(x * 5).toFixed(2)}deg`);
    element.style.setProperty("--glow-x", `${((x + 0.5) * 100).toFixed(0)}%`);
    element.style.setProperty("--glow-y", `${((y + 0.5) * 100).toFixed(0)}%`);
  }

  function reset() {
    ref.current?.style.removeProperty("--tilt-x");
    ref.current?.style.removeProperty("--tilt-y");
  }

  return (
    <div
      ref={ref}
      className={`zoop-tilt-card ${className}`.trim()}
      onPointerMove={handlePointerMove}
      onPointerLeave={reset}
      {...props}
    >
      {children}
    </div>
  );
}

export function IconBadge({ children }: { children: ReactNode }) {
  return <span className="zoop-icon-badge">{children}</span>;
}

export function EmptyState({
  title,
  description,
  action,
  icon,
}: {
  title: string;
  description?: string;
  action?: ReactNode;
  icon?: ReactNode;
}) {
  return (
    <div className="zoop-empty-state">
      <span>{icon ?? <PawPrint />}</span>
      <h3>{title}</h3>
      {description && <p>{description}</p>}
      {action}
    </div>
  );
}

export type Passo = { titulo: string; descricao: string; href: string; feito: boolean };

/** Lista de primeiros passos do painel. Some sozinha quando todos estão feitos (ou enquanto os dados carregam). */
export function PrimeirosPassos({ passos }: { passos: Passo[] | null }) {
  if (!passos || passos.every((passo) => passo.feito)) return null;
  const feitos = passos.filter((passo) => passo.feito).length;
  return (
    <section className="zoop-panel zoop-primeiros-passos zoop-reveal" aria-label="Primeiros passos">
      <div className="zoop-primeiros-passos__topo">
        <div><span className="zoop-eyebrow">Primeiros passos</span><h2>{feitos} de {passos.length} concluídos</h2></div>
        <div className="zoop-primeiros-passos__barra" role="progressbar" aria-valuemin={0} aria-valuemax={passos.length} aria-valuenow={feitos}>
          <span style={{ width: `${(feitos / passos.length) * 100}%` }} />
        </div>
      </div>
      <ol>
        {passos.map((passo) => (
          <li className={passo.feito ? "is-feito" : ""} key={passo.titulo}>
            <span className="zoop-primeiros-passos__marca" aria-hidden="true">{passo.feito ? <Check /> : null}</span>
            {passo.feito ? (
              <div><strong>{passo.titulo}</strong><small>Feito</small></div>
            ) : (
              <Link href={passo.href}><div><strong>{passo.titulo}</strong><small>{passo.descricao}</small></div><ChevronRight /></Link>
            )}
          </li>
        ))}
      </ol>
    </section>
  );
}

export function LoadingState({ label = "Carregando..." }: { label?: string }) {
  return (
    <div className="zoop-state zoop-state--loading" role="status" aria-live="polite">
      <span className="zoop-dashboard-loading__spinner" aria-hidden="true" />
      {label}
    </div>
  );
}

export function ErrorState({
  message = "Não foi possível carregar os dados.",
  onRetry,
}: {
  message?: string;
  onRetry?: () => void;
}) {
  return (
    <div className="zoop-state zoop-state--error" role="alert">
      <AlertCircle aria-hidden="true" />
      <span>{message}</span>
      {onRetry && <button className="zoop-text-button" type="button" onClick={onRetry}>Tentar novamente</button>}
    </div>
  );
}

export function Modal({
  onClose,
  labelledBy,
  className = "",
  children,
}: {
  onClose: () => void;
  labelledBy?: string;
  className?: string;
  children: ReactNode;
}) {
  useEffect(() => {
    function onKey(event: KeyboardEvent) {
      if (event.key === "Escape") onClose();
    }
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [onClose]);

  return (
    <div className="zoop-modal-layer" role="presentation" onMouseDown={onClose}>
      <div className={`zoop-modal ${className}`.trim()} role="dialog" aria-modal="true" aria-labelledby={labelledBy} onMouseDown={(event) => event.stopPropagation()}>
        <button className="zoop-modal__close" type="button" onClick={onClose} aria-label="Fechar"><X /></button>
        {children}
      </div>
    </div>
  );
}

export function StarRating({ value, max = 5 }: { value: number; max?: number }) {
  const filled = Math.round(Math.max(0, Math.min(max, value)));
  return (
    <span className="zoop-stars" aria-label={`${value.toFixed(1).replace(".", ",")} de ${max} estrelas`}>
      {"★".repeat(filled)}<span className="zoop-stars__empty">{"★".repeat(max - filled)}</span>
    </span>
  );
}

export function SuccessMark({ label = "Concluído" }: { label?: string }) {
  return (
    <span className="zoop-success-mark" aria-label={label}>
      <Check />
    </span>
  );
}

export function Bar({ value, color = "green" }: { value: number; color?: "green" | "soft" | "gold" }) {
  return (
    <span className="zoop-bar" aria-label={`${value}%`}>
      <span className={`zoop-bar__fill zoop-bar__fill--${color}`} style={{ "--bar-value": `${value}%` } as CSSProperties} />
    </span>
  );
}

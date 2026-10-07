"use client";

import { useEffect, useId, useMemo, useRef, useState, type InputHTMLAttributes } from "react";
import { useRouter } from "next/navigation";
import { MapPin, Search, Stethoscope, Tag } from "lucide-react";

import { fetchSuggestions, MIN_AUTOCOMPLETE_CHARS, type Suggestion, type SuggestionKind } from "@/lib/search-index";

const DEBOUNCE_MS = 250;

const icons = { prestador: Stethoscope, categoria: Tag, servico: Search, local: MapPin };

type Props = Omit<InputHTMLAttributes<HTMLInputElement>, "value" | "onChange" | "onSelect"> & {
  value: string;
  onValueChange: (value: string) => void;
  kind?: SuggestionKind;
  /**
   * Chamado ao escolher uma sugestão. Sem ele, a escolha navega para o link da sugestão.
   * Profissionais sempre abrem o perfil.
   */
  onPick?: (suggestion: Suggestion) => void;
  /** Fonte própria de sugestões, no lugar da busca do Zoop. Precisa ser uma função estável. */
  source?: (term: string) => Promise<Suggestion[]>;
};

/**
 * Input com sugestões a partir de 3 caracteres. O elemento pai precisa ter
 * `position: relative` (a lista abre alinhada à largura dele).
 */
export function AutocompleteInput({ value, onValueChange, kind = "search", onPick, source, className = "", onKeyDown, onFocus, onBlur, ...inputProps }: Props) {
  const router = useRouter();
  const listId = useId();
  const [result, setResult] = useState<{ term: string; items: Suggestion[] }>({ term: "", items: [] });
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(-1);
  const blurTimer = useRef<number | undefined>(undefined);

  const hasMinimum = value.trim().length >= MIN_AUTOCOMPLETE_CHARS;

  // Consulta o servidor depois de uma pausa na digitação; respostas de termos antigos são descartadas.
  useEffect(() => {
    if (!hasMinimum) return;
    let cancelled = false;
    const timer = window.setTimeout(() => {
      (source ? source(value) : fetchSuggestions(value, kind))
        .then((items) => { if (!cancelled) setResult({ term: value, items }); })
        .catch(() => { if (!cancelled) setResult({ term: value, items: [] }); });
    }, DEBOUNCE_MS);
    return () => {
      cancelled = true;
      window.clearTimeout(timer);
    };
  }, [hasMinimum, kind, source, value]);

  const suggestions = useMemo(() => (hasMinimum ? result.items : []), [hasMinimum, result]);
  const visible = open && hasMinimum && suggestions.length > 0;

  function pick(suggestion: Suggestion) {
    setOpen(false);
    setActive(-1);
    if (suggestion.type === "prestador" || !onPick) {
      if (suggestion.type !== "prestador") onValueChange(suggestion.label);
      router.push(suggestion.href);
      return;
    }
    onValueChange(suggestion.label);
    onPick(suggestion);
  }

  function handleKeyDown(event: React.KeyboardEvent<HTMLInputElement>) {
    if (visible) {
      if (event.key === "ArrowDown") {
        event.preventDefault();
        setActive((index) => (index + 1) % suggestions.length);
        return;
      }
      if (event.key === "ArrowUp") {
        event.preventDefault();
        setActive((index) => (index <= 0 ? suggestions.length - 1 : index - 1));
        return;
      }
      if (event.key === "Enter" && active >= 0) {
        event.preventDefault();
        pick(suggestions[active]);
        return;
      }
      if (event.key === "Escape") {
        setOpen(false);
        return;
      }
    }
    if (event.key === "Enter") setOpen(false);
    onKeyDown?.(event);
  }

  return (
    <>
      <input
        {...inputProps}
        className={`zoop-ac-input ${className}`.trim()}
        value={value}
        onChange={(event) => {
          onValueChange(event.target.value);
          setOpen(true);
          setActive(-1);
        }}
        onFocus={(event) => {
          window.clearTimeout(blurTimer.current);
          setOpen(true);
          onFocus?.(event);
        }}
        onBlur={(event) => {
          // Atraso curto para o clique na sugestão acontecer antes de fechar a lista.
          blurTimer.current = window.setTimeout(() => setOpen(false), 120);
          onBlur?.(event);
        }}
        onKeyDown={handleKeyDown}
        role="combobox"
        aria-autocomplete="list"
        aria-expanded={visible}
        aria-controls={listId}
        aria-activedescendant={visible && active >= 0 ? `${listId}-${active}` : undefined}
        autoComplete="off"
      />
      {visible && (
        <ul className="zoop-ac-list" id={listId} role="listbox">
          {suggestions.map((suggestion, index) => {
            const Icon = icons[suggestion.type];
            return (
              <li
                id={`${listId}-${index}`}
                role="option"
                aria-selected={index === active}
                className={index === active ? "is-active" : ""}
                onMouseDown={(event) => event.preventDefault()}
                onMouseEnter={() => setActive(index)}
                onClick={() => pick(suggestion)}
                key={`${suggestion.type}-${suggestion.label}-${index}`}
              >
                <Icon aria-hidden="true" />
                <span><strong>{suggestion.label}</strong><small>{suggestion.detail}</small></span>
              </li>
            );
          })}
        </ul>
      )}
    </>
  );
}

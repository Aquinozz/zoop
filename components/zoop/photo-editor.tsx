"use client";

import { useEffect, useRef, useState } from "react";
import { Move, RotateCcw, RotateCw, ZoomIn, ZoomOut } from "lucide-react";

import { Modal } from "./ui";

// "retrato" = 4:5, o formato vertical do avatar grande do pet; "quadrado" = fotos de perfil redondas;
// "banner" = 16:9, capa do perfil do profissional. `out` é a largura do arquivo gerado.
const FORMATS = {
  retrato: { w: 280, h: 350, round: false, out: 800 },
  quadrado: { w: 300, h: 300, round: true, out: 800 },
  banner: { w: 336, h: 189, round: false, out: 1600 },
} as const;
const MAX_ZOOM = 4;

type Offset = { x: number; y: number };

/**
 * Editor de foto: arrastar para enquadrar, zoom e girar. Gera um JPEG 800x1000
 * com o recorte visível e entrega via onSave.
 */
export function PhotoEditor({
  source,
  title = "Editar foto",
  eyebrow = "Foto do pet",
  format = "retrato",
  saveLabel = "Salvar foto",
  onCancel,
  onSave,
}: {
  source: File | string;
  title?: string;
  eyebrow?: string;
  format?: keyof typeof FORMATS;
  saveLabel?: string;
  onCancel: () => void;
  onSave: (file: File) => Promise<void> | void;
}) {
  const { w: VIEW_W, h: VIEW_H, round, out: OUTPUT_W } = FORMATS[format];
  const [image, setImage] = useState<HTMLImageElement | null>(null);
  const [loadError, setLoadError] = useState(false);
  const [zoom, setZoom] = useState(1);
  const [rotation, setRotation] = useState(0);
  const [offset, setOffset] = useState<Offset>({ x: 0, y: 0 });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const drag = useRef<{ startX: number; startY: number; origin: Offset } | null>(null);

  useEffect(() => {
    const url = typeof source === "string" ? source : URL.createObjectURL(source);
    const img = new Image();
    img.onload = () => setImage(img);
    img.onerror = () => setLoadError(true);
    img.src = url;
    return () => {
      if (typeof source !== "string") URL.revokeObjectURL(url);
    };
  }, [source]);

  const turned = rotation % 180 !== 0;
  const naturalW = image?.naturalWidth ?? 1;
  const naturalH = image?.naturalHeight ?? 1;
  const boundW = turned ? naturalH : naturalW;
  const boundH = turned ? naturalW : naturalH;
  // Escala mínima para a imagem sempre cobrir o recorte inteiro, sem bordas vazias.
  const scale = Math.max(VIEW_W / boundW, VIEW_H / boundH) * zoom;

  function clamp(next: Offset, nextScale = scale): Offset {
    const maxX = Math.max(0, (boundW * nextScale - VIEW_W) / 2);
    const maxY = Math.max(0, (boundH * nextScale - VIEW_H) / 2);
    return { x: Math.min(maxX, Math.max(-maxX, next.x)), y: Math.min(maxY, Math.max(-maxY, next.y)) };
  }

  function changeZoom(value: number) {
    const next = Math.min(MAX_ZOOM, Math.max(1, value));
    const nextScale = Math.max(VIEW_W / boundW, VIEW_H / boundH) * next;
    setZoom(next);
    setOffset((current) => clamp(current, nextScale));
  }

  function rotate(delta: number) {
    setRotation((current) => (current + delta + 360) % 360);
    setOffset({ x: 0, y: 0 });
  }

  function reset() {
    setZoom(1);
    setRotation(0);
    setOffset({ x: 0, y: 0 });
  }

  function onPointerDown(event: React.PointerEvent<HTMLDivElement>) {
    event.currentTarget.setPointerCapture(event.pointerId);
    drag.current = { startX: event.clientX, startY: event.clientY, origin: offset };
  }

  function onPointerMove(event: React.PointerEvent<HTMLDivElement>) {
    if (!drag.current) return;
    const { startX, startY, origin } = drag.current;
    setOffset(clamp({ x: origin.x + event.clientX - startX, y: origin.y + event.clientY - startY }));
  }

  function onKeyDown(event: React.KeyboardEvent<HTMLDivElement>) {
    const step = event.shiftKey ? 20 : 6;
    const moves: Record<string, Offset> = { ArrowLeft: { x: -step, y: 0 }, ArrowRight: { x: step, y: 0 }, ArrowUp: { x: 0, y: -step }, ArrowDown: { x: 0, y: step } };
    const move = moves[event.key];
    if (!move) return;
    event.preventDefault();
    setOffset((current) => clamp({ x: current.x + move.x, y: current.y + move.y }));
  }

  async function save() {
    if (!image) return;
    setSaving(true);
    setError("");
    try {
      const factor = OUTPUT_W / VIEW_W;
      const canvas = document.createElement("canvas");
      canvas.width = OUTPUT_W;
      canvas.height = Math.round(VIEW_H * factor);
      const ctx = canvas.getContext("2d");
      if (!ctx) throw new Error("canvas");
      ctx.fillStyle = "#ffffff";
      ctx.fillRect(0, 0, canvas.width, canvas.height);
      ctx.imageSmoothingQuality = "high";
      ctx.translate(canvas.width / 2 + offset.x * factor, canvas.height / 2 + offset.y * factor);
      ctx.rotate((rotation * Math.PI) / 180);
      const drawW = naturalW * scale * factor;
      const drawH = naturalH * scale * factor;
      ctx.drawImage(image, -drawW / 2, -drawH / 2, drawW, drawH);
      const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, "image/jpeg", 0.9));
      if (!blob) throw new Error("blob");
      await onSave(new File([blob], "foto.jpg", { type: "image/jpeg" }));
    } catch {
      setError("Não foi possível salvar a foto. Tente outra imagem.");
      setSaving(false);
    }
  }

  return (
    <Modal onClose={() => !saving && onCancel()} labelledBy="photo-editor-title" className="zoop-photo-editor">
      <span className="zoop-eyebrow">{eyebrow}</span>
      <h2 id="photo-editor-title">{title}</h2>
      <p className="zoop-modal__lead"><Move /> Arraste para enquadrar e use o zoom para aproximar.</p>

      <div
        className={`zoop-photo-editor__frame ${round ? "is-round" : ""}`}
        style={{ width: VIEW_W, height: VIEW_H }}
        onPointerDown={onPointerDown}
        onPointerMove={onPointerMove}
        onPointerUp={() => { drag.current = null; }}
        onPointerCancel={() => { drag.current = null; }}
        onWheel={(event) => changeZoom(zoom - event.deltaY * 0.0015)}
        onKeyDown={onKeyDown}
        tabIndex={0}
        role="img"
        aria-label="Área de recorte da foto. Use as setas para mover."
      >
        {image ? (
          // eslint-disable-next-line @next/next/no-img-element
          <img
            src={image.src}
            alt=""
            draggable={false}
            style={{
              width: naturalW * scale,
              height: naturalH * scale,
              transform: `translate(-50%, -50%) translate(${offset.x}px, ${offset.y}px) rotate(${rotation}deg)`,
            }}
          />
        ) : (
          <span className="zoop-photo-editor__status">{loadError ? "Não foi possível abrir a imagem." : "Carregando imagem..."}</span>
        )}
      </div>

      <div className="zoop-photo-editor__controls">
        <button type="button" className="zoop-icon-control" onClick={() => changeZoom(zoom - 0.2)} aria-label="Diminuir zoom" disabled={!image}><ZoomOut /></button>
        <input type="range" min={1} max={MAX_ZOOM} step={0.01} value={zoom} onChange={(event) => changeZoom(Number(event.target.value))} aria-label="Zoom" disabled={!image} />
        <button type="button" className="zoop-icon-control" onClick={() => changeZoom(zoom + 0.2)} aria-label="Aumentar zoom" disabled={!image}><ZoomIn /></button>
      </div>
      <div className="zoop-photo-editor__controls">
        <button type="button" className="zoop-secondary-button" onClick={() => rotate(-90)} disabled={!image}><RotateCcw /> Girar</button>
        <button type="button" className="zoop-secondary-button" onClick={() => rotate(90)} disabled={!image}><RotateCw /> Girar</button>
        <button type="button" className="zoop-text-button" onClick={reset} disabled={!image}>Restaurar</button>
      </div>

      {error && <p className="zoop-auth-error" role="alert">{error}</p>}
      <div className="zoop-modal-actions">
        <button className="zoop-secondary-button" type="button" onClick={onCancel} disabled={saving}>Cancelar</button>
        <button className="zoop-primary-button" type="button" onClick={save} disabled={!image || saving}>{saving ? "Salvando..." : saveLabel}</button>
      </div>
    </Modal>
  );
}

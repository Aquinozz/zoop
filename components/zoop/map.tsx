"use client";

import { useCallback, useEffect, useRef } from "react";
import { LocateFixed } from "lucide-react";
import type { Map as LeafletMap, Marker } from "leaflet";
import "leaflet/dist/leaflet.css";

import type { Suggestion } from "@/lib/search-index";
import { AutocompleteInput } from "./autocomplete";

export type Ponto = { lat: number; lng: number };

const SALVADOR: Ponto = { lat: -12.9714, lng: -38.5014 };

/** Endereço aproximado do ponto (Nominatim/OpenStreetMap); vazio se a consulta falhar. */
async function enderecoDoPonto({ lat, lng }: Ponto): Promise<string> {
  try {
    const response = await fetch(`https://nominatim.openstreetmap.org/reverse?format=jsonv2&accept-language=pt-BR&lat=${lat}&lon=${lng}`);
    const { address = {} } = await response.json();
    return [address.road, address.house_number, address.suburb ?? address.neighbourhood, address.city ?? address.town].filter(Boolean).join(", ");
  } catch {
    return "";
  }
}

type Props = {
  value?: Ponto | null;
  onChange?: (ponto: Ponto) => void;
  center?: Ponto | null;
  endereco?: string;
  onEndereco?: (texto: string) => void;
};

/**
 * Mapa (Leaflet + OpenStreetMap) com um pino. Com `onChange` o local é escolhido digitando o endereço
 * (sugestões do Photon), clicando no mapa ou pela localização do aparelho; sem ele o mapa é só leitura.
 */
export function MapaLocal({ value, onChange, center, endereco = "", onEndereco }: Props) {
  const box = useRef<HTMLDivElement>(null);
  const leaflet = useRef<{ L: typeof import("leaflet"); map: LeafletMap; marker?: Marker } | null>(null);
  const latest = useRef({ value, onChange, center, onEndereco });
  useEffect(() => {
    latest.current = { value, onChange, center, onEndereco };
  });

  /** Pino colocado direto no mapa: o endereço passa a ser o do ponto. */
  function marcar(ponto: Ponto) {
    latest.current.onChange?.(ponto);
    enderecoDoPonto(ponto).then((texto) => { if (texto) latest.current.onEndereco?.(texto); });
  }

  // Sugestões de endereço enquanto digita, priorizando a região que o mapa está mostrando.
  const buscarEnderecos = useCallback(async (termo: string): Promise<Suggestion[]> => {
    const perto = leaflet.current?.map.getCenter() ?? SALVADOR;
    const response = await fetch(`https://photon.komoot.io/api/?limit=5&bbox=-74,-34,-34,5.3&lat=${perto.lat}&lon=${perto.lng}&q=${encodeURIComponent(termo)}`);
    const { features = [] } = await response.json();
    return features.map(({ properties: p, geometry }: { properties: Record<string, string | undefined>; geometry: { coordinates: [number, number] } }) => ({
      type: "local",
      href: "",
      label: p.name ?? [p.street, p.housenumber].filter(Boolean).join(", "),
      detail: [p.name && p.street, p.district ?? p.locality, p.city, p.state].filter(Boolean).join(", "),
      ponto: { lat: geometry.coordinates[1], lng: geometry.coordinates[0] },
    }));
  }, []);

  function drawPin() {
    const state = leaflet.current;
    const ponto = latest.current.value;
    if (!state || !ponto) return;
    if (state.marker) state.marker.setLatLng(ponto);
    else state.marker = state.L.marker(ponto, { icon: state.L.divIcon({ className: "zoop-map-pin", html: "<span></span>", iconSize: [28, 28], iconAnchor: [14, 28] }) }).addTo(state.map);
    state.map.setView(ponto, Math.max(state.map.getZoom(), 16));
  }

  useEffect(() => {
    let cancelled = false;
    // O Leaflet usa `window` ao ser importado, então só carrega no navegador.
    import("leaflet").then(({ default: L }) => {
      if (cancelled || !box.current) return;
      const start = latest.current.value ?? latest.current.center ?? SALVADOR;
      const map = L.map(box.current).setView(start, 13);
      L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", { maxZoom: 19, attribution: "&copy; OpenStreetMap" }).addTo(map);
      map.on("click", (event) => { if (latest.current.onChange) marcar({ lat: event.latlng.lat, lng: event.latlng.lng }); });
      leaflet.current = { L, map };
      drawPin();
    });
    return () => {
      cancelled = true;
      leaflet.current?.map.remove();
      leaflet.current = null;
    };
  }, []);

  useEffect(drawPin, [value?.lat, value?.lng]);

  return (
    <div className="zoop-map-field">
      {onChange && onEndereco && (
        <label className="zoop-map-search">
          <span>Endereço do atendimento</span>
          <AutocompleteInput
            className="zoop-booking-input"
            value={endereco}
            onValueChange={onEndereco}
            source={buscarEnderecos}
            onPick={(sugestao) => {
              if (sugestao.type !== "local" || !sugestao.ponto) return;
              onEndereco([sugestao.label, sugestao.detail].filter(Boolean).join(", "));
              onChange(sugestao.ponto);
            }}
            placeholder="Digite a rua e o número"
          />
        </label>
      )}
      <div className="zoop-map" ref={box} />
      {onChange && (
        <button
          className="zoop-text-button"
          type="button"
          onClick={() => navigator.geolocation?.getCurrentPosition((position) => marcar({ lat: position.coords.latitude, lng: position.coords.longitude }))}
        >
          <LocateFixed /> Usar minha localização
        </button>
      )}
    </div>
  );
}

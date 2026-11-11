import { HeartPulse, Pill, Scale, Syringe, TriangleAlert } from "lucide-react";

import type { PetResponseDto } from "@/lib/types";

/** "2026-03-01" → "01/03/2026" sem passar por Date (que leria a data em UTC e voltaria um dia). */
export function formatDia(iso: string) {
  const [ano, mes, dia] = iso.split("-");
  return `${dia}/${mes}/${ano}`;
}

/** Ficha do pet como o profissional vê: só o que o tutor preencheu. Sem nada preenchido, não aparece. */
export function FichaDoPet({ pet }: { pet: PetResponseDto }) {
  const vacinas = pet.vacinas ?? [];
  if (pet.pesoKg == null && !pet.alergias && !pet.medicacao && !pet.cuidados && !vacinas.length) return null;
  return (
    <dl className="zoop-ficha-pet">
      {pet.alergias && <div className="is-alerta"><dt><TriangleAlert /> Alergias</dt><dd>{pet.alergias}</dd></div>}
      {pet.cuidados && <div><dt><HeartPulse /> Cuidados</dt><dd>{pet.cuidados}</dd></div>}
      {pet.medicacao && <div><dt><Pill /> Medicação</dt><dd>{pet.medicacao}</dd></div>}
      {pet.pesoKg != null && <div><dt><Scale /> Peso</dt><dd>{String(pet.pesoKg).replace(".", ",")} kg</dd></div>}
      {vacinas.length > 0 && (
        <div>
          <dt><Syringe /> Vacinas</dt>
          <dd><ul>{vacinas.map((vacina) => <li key={`${vacina.nome}-${vacina.data}`}>{vacina.nome} · {formatDia(vacina.data)}</li>)}</ul></dd>
        </div>
      )}
    </dl>
  );
}

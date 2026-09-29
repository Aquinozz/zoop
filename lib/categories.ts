import { Bath, Dog, Footprints, Home, ShoppingBag, Stethoscope, type LucideIcon } from "lucide-react";

import type { TipoPrestador } from "./types";

export interface ServiceCategory {
  slug: string;
  label: string;
  icon: LucideIcon;
  types: TipoPrestador[];
}

/** Categorias exibidas na UI, mapeadas para os tipos de prestador que o backend conhece. */
export const serviceCategories: ServiceCategory[] = [
  { slug: "veterinario", label: "Veterinário", icon: Stethoscope, types: ["VETERINARIO", "CLINICA_VETERINARIA"] },
  { slug: "banho-e-tosa", label: "Banho e Tosa", icon: Bath, types: ["BANHO_E_TOSA"] },
  { slug: "petshop", label: "Petshop", icon: ShoppingBag, types: ["PETSHOP"] },
  { slug: "passeio", label: "Passeio", icon: Footprints, types: ["PASSEADOR"] },
  { slug: "cuidador", label: "Cuidador de pets", icon: Dog, types: ["PET_SITTER"] },
  { slug: "hospedagem", label: "Hospedagem", icon: Home, types: ["CRECHE_PET"] },
];

export function categoryForType(type?: string | null): ServiceCategory | undefined {
  return serviceCategories.find((category) => category.types.includes(type as TipoPrestador));
}

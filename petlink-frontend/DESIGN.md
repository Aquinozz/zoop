# PetLink — Design System

## Colors

### Brand (Green)
| Token | Hex |
|---|---|
| brand-950 | #0A2E28 |
| brand-900 | #0D3B34 |
| brand-800 | #0F4A40 |
| brand-700 | #15803D |
| brand-600 | #16A34A |
| brand-500 | #22C55E |
| brand-400 | #4ADE80 |
| brand-200 | #A7E07E |
| brand-100 | #EAF8ED |
| brand-50 | #F0FDF4 |

### Gray
| Token | Hex |
|---|---|
| gray-900 | #111827 |
| gray-700 | #374151 |
| gray-600 | #4B5563 |
| gray-500 | #6B7280 |
| gray-400 | #9CA3AF |
| gray-300 | #D1D5DB |
| gray-200 | #E5E7EB |
| gray-100 | #F3F4F6 |
| gray-50 | #F9FAFB |

### Semantic
| Token | Hex |
|---|---|
| accent | #FACC15 |
| bg | #F4F7F6 |
| border | #E5E7EB |
| white | #FFFFFF |
| danger-600 | #DC2626 |
| danger-500 | #EF4444 |
| danger-100 | #FEE2E2 |
| danger-50 | #FEF2F2 |
| success-600 | #16A34A |
| success-100 | #DCFCE7 |
| success-50 | #F0FDF4 |

## Typography

System font stack: `'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif`

| Size | Value |
|---|---|
| xs | 12px |
| sm | 13px |
| base | 14px |
| md | 15px |
| lg | 18px |
| xl | 20px |
| 2xl | 24px |
| 3xl | 30px |

## Spacing

| Token | Value |
|---|---|
| 1 | 4px |
| 2 | 8px |
| 3 | 12px |
| 4 | 16px |
| 5 | 20px |
| 6 | 24px |
| 8 | 32px |
| 10 | 40px |
| 12 | 48px |
| 16 | 64px |

## Border Radius

| Token | Value |
|---|---|
| sm | 6px |
| md | 8px |
| lg | 12px |
| xl | 16px |

## Shadows

| Token | Value |
|---|---|
| sm | 0 1px 2px rgba(15,23,42,0.04) |
| md | 0 1px 3px rgba(15,23,42,0.05), 0 4px 16px rgba(15,23,42,0.04) |

## Breakpoints

| Token | Value |
|---|---|
| sm | 640px |
| md | 768px |
| lg | 1023px |

## Components

18 custom components in `src/components/ui/`:
- **Layout:** Card, PageHeader, SectionHeader, EmptyState, ErrorState, Skeleton
- **Forms:** Button, Input, Select, Textarea, StarRating, StarRatingInput, ImageCropModal
- **Display:** Badge, StatusBadge, Avatar, EspecieIcon, TextLink

## Interaction patterns

- Hover transitions: `0.15s ease` on background-color, border-color
- Button variants: primary (green), secondary (white/gray), ghost, danger
- Loading states with Skeleton components
- Empty states with icons and CTAs
- Status badges for appointment states (AGENDADO, CONFIRMADO, FINALIZADO, CANCELADO)

## Language

All UI copy in Brazilian Portuguese (pt-BR). Date formatting with `toLocaleString('pt-BR')`.

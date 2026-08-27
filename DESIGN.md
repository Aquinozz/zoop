---
name: PetLink
description: Marketplace que conecta tutores de pets a profissionais de serviços pet
colors:
  brand-50: "#F0F7F2"
  brand-100: "#DDEDE2"
  brand-200: "#BCDAC8"
  brand-300: "#93C4AB"
  brand-400: "#6BA98A"
  brand-500: "#3E8A69"
  brand-600: "#2E7055"
  brand-700: "#245A44"
  brand-800: "#1A4636"
  brand-900: "#123528"
  brand-950: "#0A1F17"
  gray-50: "#F7F4EE"
  gray-100: "#EEE9DF"
  gray-200: "#DED7CB"
  gray-300: "#C4BBAE"
  gray-400: "#9A9083"
  gray-500: "#756C5F"
  gray-600: "#5C554A"
  gray-700: "#443E35"
  gray-900: "#26221C"
  accent: "#E0A93E"
  bg: "#FAF7F2"
  border: "#E8E2D6"
  danger-600: "#CB3A2E"
  danger-500: "#E05243"
  success-600: "#2E7055"
  info-bg: "#EDF2F7"
  info-text: "#2B527F"
  warning-bg: "#FBF6E9"
  warning-text: "#8B6914"
typography:
  display:
    fontFamily: "Fraunces Variable, Georgia, Times New Roman, serif"
    usage: "Títulos de página, hero headings, números grandes"
  body:
    fontFamily: "Figtree Variable, -apple-system, Segoe UI, sans-serif"
    usage: "Corpo, labels, metadata, todo texto normal"
rounded:
  sm: "4px"
  md: "6px"
  lg: "10px"
  xl: "14px"
spacing:
  1: "4px"
  2: "8px"
  3: "12px"
  4: "16px"
  5: "20px"
  6: "24px"
  8: "32px"
  10: "40px"
  12: "48px"
  16: "64px"
components:
  button-primary:
    backgroundColor: "{colors.brand-600}"
    hoverColor: "{colors.brand-700}"
    textColor: "{white}"
    rounded: "{rounded.md}"
    fontWeight: 600
  button-secondary:
    backgroundColor: "{white}"
    border: "1px solid {colors.gray-200}"
    textColor: "{colors.gray-700}"
    rounded: "{rounded.md}"
  card:
    backgroundColor: "{white}"
    border: "1px solid {colors.border}"
    rounded: "{rounded.lg}"
    shadow: "sm"
  badge-green:
    backgroundColor: "{colors.brand-100}"
    textColor: "{colors.brand-900}"
    rounded: "{rounded.sm}"
  badge-yellow:
    backgroundColor: "{colors.warning-bg}"
    textColor: "{colors.warning-text}"
  badge-red:
    backgroundColor: "{colors.danger-50}"
    textColor: "{colors.danger-600}"
---

# Design System — PetLink

## Visual Identity

PetLink usa uma paleta de verdes orgânicos que remete a natureza e cuidado animal, com tons quentes de cinza e um toque dourado de destaque. O design é limpo e funcional, com tipografia serifada para títulos (Fraunces) e sans-serif para corpo (Figtree), criando hierarquia visual clara.

### Paleta de Cores

**Verde da marca (brand):** 11 tons de #0A1F17 a #F0F7F2. O 600 (#2E7055) é a cor primária para botões, links e elementos interativos. O 50 (#F0F7F2) é usado para fundos de cards ativos e ícones.

**Cinza (gray):** Tons quentes com subtom âmbar (#26221C a #F7F4EE). Usado para texto, bordas, fundos secundários. O 900 é o texto principal, 500 é texto secundário, 400 é metadata.

**Accent (dourado):** #E0A93E — usado para estrelas de avaliação e destaques pontuais.

**Background:** #FAF7F2 — fundo geral das páginas, quente e acolhedor.

**Bordas:** #E8E2D6 — sutis, quentes, consistentes.

**Estados (stateColors):**
- Info: fundo #EDF2F7, texto #2B527F
- Success: fundo #F0F7F2, texto #245A44
- Warning: fundo #FBF6E9, texto #8B6914
- Danger: fundo #FCF3F0, texto #CB3A2E

### Tipografia

**Display (Fraunces Variable):** Títulos de página (26px/800), headings de seção (16-18px/700), números de stats (22-30px/800). Contraste forte com o corpo.

**Body (Figtree Variable):** Todo o texto funcional. Tamanhos: xs=12, sm=13, base=14, md=15, lg=18, xl=20, 2xl=24, 3xl=30, 4xl=40.

### Espaçamento

Sistema de 4px base: 4, 8, 12, 16, 20, 24, 32, 40, 48, 64. Consistente entre padding, gap e margin.

### Bordas Arredondadas

sm=4px (badges), md=6px (botões, inputs), lg=10px (cards), xl=14px (modais, containers grandes).

### Sombras

sm: sutil para cards em repouso. md: elevação para hover e modais. Ambas usam rgba(38,34,28) com baixa opacidade.

## Components

### Button
4 variantes: primary (verde), secondary (borda cinza), ghost (transparente), danger (vermelho). 3 tamanhos: sm, md, lg. Loading state com spinner. Hover com transição `all 0.15s ease`.

### Card
Container branco com borda sutil e sombra. Prop `hoverable` adiciona elevação no hover. Padding configurável.

### Badge
5 tons: green (verde), gray (cinza), yellow (dourado), red (vermelho), dark (verde escuro). Usado para status de agendamento e tags.

### StatusBadge
Mapeamento automático: AGENDADO→yellow, CONFIRMADO→green, FINALIZADO→gray, CANCELADO→red.

### Input / Select / Textarea
Labels acima, borda cinza, focus ring verde. Validação com borda vermelha e mensagem de erro.

### EmptyState
Ícone circular verde + título + descrição + CTA opcional. Centralizado, padding generoso.

### Skeleton
Placeholder de loading com shimmer animation. Usado em todas as listas e cards durante carregamento.

### Avatar
Iniciais do nome em círculo colorido (cor derivada do hash do nome). Tamanhos configuráveis.

### StarRating / StarRatingInput
Estrelas douradas (#E0A93E). Input permite seleção interativa com hover.

### PageHeader
Título em fontSize 26/800 + subtítulo em 14/gray-500. Ações alinhadas à direita.

### SectionHeader
Título de seção em 16/700 + ação opcional à direita.

## Layout

### Sidebar
Largura 232px no desktop, drawer overlay no mobile (≤1023px). Links ativos com background brand-50, borda esquerda brand-600, ícone colorido. Transição suave.

### Topbar
Altura 64px. Botão hamburguer no mobile à esquerda. Dropdown do perfil à direita com avatar + nome + seta.

### DashboardLayout
Grid 2 colunas (1.6fr 1fr) no desktop, 1 coluna no mobile. Padding responsivo: 32px/40px desktop, 20px/16px mobile.

## Patterns

### Listas com Hover
Itens de lista usam rows com `borderRadius: 8`, `transition: all 0.15s ease`, hover com `backgroundColor: gray[50]`. Sem border-bottom dividers.

### Cards de Resumo (Stats)
Cards coloridos por estado: success (verde), info (azul), warning (amarelo). Borda e background do estado. Número grande (22px/800) + label (14px/500).

### Upload com Crop
Modal de crop circular/retangular antes do upload. Preview com borda arredondada. Loading state durante upload.

### Auth
JWT token no localStorage. Redirect automático por role após login. Protected routes com redirect para /login.

## Anti-patterns (NÃO fazer)

- Não usar border-bottom dividers em listas (usar rows com hover)
- Não usar cinza puro para backgrounds (usar brand-50 ou gray-50)
- Não colocar texto importante em cinza-400 (muito baixo contraste)
- Não usar font-weight regular para títulos (mínimo 600)
- Não usar padding fixo sem considerar mobile
- Não misturar fontes display e body no mesmo elemento

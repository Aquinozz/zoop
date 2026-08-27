# Audit Report — PetLink Frontend

**Date:** 2026-08-25
**Scope:** petlink-frontend/src (all pages, components, contexts, routes)
**Mode:** Operate (dashboard/app UI)

---

## Summary

| Dimension | Score | Grade |
|---|---|---|
| Accessibility | 1/4 | Major gaps |
| Performance | 2/4 | Partial |
| Responsive | 3/4 | Good |
| Code Quality | 3/4 | Good |
| UX Patterns | 3/4 | Good |
| **Overall** | **12/20** | **60%** |

---

## 1. Accessibility — Score: 1/4 (Major gaps)

### CRITICAL

| ID | Issue | Location | Fix |
|---|---|---|---|
| A11y-01 | gray-400 (#9A9083) on white = 2.96:1 contrast (WCAG AA needs 4.5:1) | tokens.ts:20, EmptyState.tsx:71, Input.tsx:63, Sidebar.tsx:98, MeuPerfil.tsx:177 | Bump gray-400 to #706A5E or darker |
| A11y-02 | Focus ring removed globally (`:focus { outline: 0 }`) | index.css | Replace with branded focus ring (`:focus-visible { outline: 2px solid brand-600; outline-offset: 2px }`) |
| A11y-03 | No skip-nav link — keyboard users must tab through entire sidebar | All dashboard pages | Add skip-nav as first focusable element |

### HIGH

| ID | Issue | Location | Fix |
|---|---|---|---|
| A11y-04 | Sidebar links missing `aria-current="page"` | Sidebar.tsx:110-130 | Add `aria-current={active ? 'page' : undefined}` |
| A11y-05 | Camera buttons (photo upload) missing `aria-label` | MeusPets.tsx:157, MeuPerfil.tsx:270+ | Add `aria-label="Alterar foto do pet"` / `aria-label="Alterar foto do perfil"` |
| A11y-06 | Trash buttons missing `aria-label` | MeusPets.tsx:195 | Add `aria-label="Remover foto do pet"` |
| A11y-07 | Modal trap not implemented — focus can escape modal | Modal.tsx, ImageCropModal.tsx | Implement focus trap or use Radix Dialog |
| A11y-08 | ImageCropModal save button has no loading indicator | ImageCropModal.tsx:120 | Add loading state + disabled during save |

### MEDIUM

| ID | Issue | Location | Fix |
|---|---|---|---|
| A11y-09 | Nav element lacks `aria-label="Menu principal"` | Sidebar.tsx:37 | Add aria-label to aside/nav |
| A11y-10 | Form inputs missing `required` attribute | CadastroPage, MeuPerfil forms | Add `required` + `aria-required` |
| A11y-11 | Select elements not keyboard navigable | Agendamentos, Prestadores filters | Replace with native `<select>` or add keyboard handlers |
| A11y-12 | Heading hierarchy broken (h1 → h3) in dashboard | DashboardTutor, DashboardPrestador | Ensure h1 → h2 → h3 sequence |

---

## 2. Performance — Score: 2/4 (Partial)

### HIGH

| ID | Issue | Location | Fix |
|---|---|---|---|
| Perf-01 | Inline style objects `style={{ }}` in every render — defeats memoization | All pages, all components | Extract to constants or use `useMemo` |
| Perf-02 | New function allocations in render (onClick, onMouseEnter) | Agendamentos.tsx, MeusPets.tsx, Prestadores.tsx | Wrap in `useCallback` |
| Perf-03 | No `React.memo` on list item components | PrestadorRow (Prestadores.tsx), AgendamentoRow | Wrap with `memo()` |
| Perf-04 | `key={index}` in some map iterations | DashboardTutor.tsx:73, DashboardPrestador.tsx:72 | Use stable IDs |

### MEDIUM

| ID | Issue | Location | Fix |
|---|---|---|---|
| Perf-05 | Images loaded eagerly — no `loading="lazy"` | MeusPets.tsx:151, Prestadores.tsx:60, PrestadorPerfilPage.tsx | Add `loading="lazy"` to below-fold images |
| Perf-06 | No image optimization — raw JPEG/PNG served | All img tags | Consider WebP conversion or CDN |
| Perf-07 | Large JS bundle (429KB gzip 129KB) — no route-based splitting | App.tsx / routes | Add `React.lazy()` + `Suspense` per route |
| Perf-08 | `Promise.all` without error isolation — one failure kills all | DashboardTutor.tsx:36, DashboardPrestador.tsx:27 | Use `Promise.allSettled` |

---

## 3. Responsive Design — Score: 3/4 (Good)

### MEDIUM

| ID | Issue | Location | Fix |
|---|---|---|---|
| Resp-01 | Long pet names / provider names can overflow on small screens | MeusPets.tsx:166, Prestadores.tsx:72 | Add `overflow: hidden; text-overflow: ellipsis` |
| Resp-02 | Tab navigation (Agendamentos, MeuPerfil) may overflow on small screens | Agendamentos.tsx:380, MeuPerfil.tsx:120 | Add horizontal scroll or dropdown on mobile |
| Resp-03 | Topbar dropdown can overflow viewport on small screens | Topbar.tsx:100 | Position dropdown to stay within viewport |
| Resp-04 | Calendar input width not constrained on mobile | Agendamentos.tsx:470 | Set `maxWidth: '100%'` on date inputs |

### LOW

| ID | Issue | Location | Fix |
|---|---|---|---|
| Resp-05 | Map iframe not constrained on mobile | PrestadorPerfilPage.tsx | Add `maxWidth: '100%'` |
| Resp-06 | WhatsApp link text can overflow | Prestadores.tsx:120 | Add `overflow: hidden; text-overflow: ellipsis` |

---

## 4. Code Quality — Score: 3/4 (Good)

### HIGH

| ID | Issue | Location | Fix |
|---|---|---|---|
| Qual-01 | AuthContext catch blocks silently swallow errors | AuthContext.tsx | Add error reporting or toast |
| Qual-02 | Multiple `.catch(() => {})` empty catches | DashboardTutor.tsx:44, Prestadores.tsx:80, etc. | Log errors or show user feedback |
| Qual-03 | Backend: `catch (Exception e) { throw e; }` generic handler swallows stack traces | GlobalExceptionHandler.java:60 | Add `log.error` before rethrow |

### MEDIUM

| ID | Issue | Location | Fix |
|---|---|---|---|
| Qual-04 | `any` type used in several places | Multiple files | Replace with proper types |
| Qual-05 | No `console.log` statements found (good) | — | Keep clean |
| Qual-06 | Unused `useEffect` dependency suppression via eslint-disable | Sidebar.tsx:34 | Refactor to proper dependency array |

---

## 5. UX Patterns — Score: 3/4 (Good)

### HIGH

| ID | Issue | Location | Fix |
|---|---|---|---|
| UX-01 | Destructive actions (delete pet, cancel appointment) have no confirmation dialog | MeusPets.tsx:195, Agendamentos.tsx:110 | Add confirmation modal |
| UX-02 | No toast/notification system — success only flashes for 2s | MeuPerfil.tsx:45, Agendamentos.tsx:195 | Implement toast system (sonner/react-hot-toast) |
| UX-03 | Login/register pages have no error logging — errors are silent | LoginPage.tsx:50, CadastroPage.tsx:80 | Show error message to user |

### MEDIUM

| ID | Issue | Location | Fix |
|---|---|---|---|
| UX-04 | Empty states are generic text — no illustration or personality | EmptyState.tsx | Add SVG illustrations or emojis |
| UX-05 | No skeleton loading for image-heavy areas | MeusPets grid, Prestadores list | Add skeleton placeholders for images |
| UX-06 | Password fields have no show/hide toggle | LoginPage, CadastroPage | Add eye icon toggle |
| UX-07 | No "forgot password" flow | LoginPage | Implement or add "Em breve" notice |
| UX-08 | Form validation only on submit — no real-time feedback | All forms | Add field-level validation on blur |

---

## Priority Fix Order

### Phase 1: Critical A11y (do first)
1. A11y-01: Fix gray-400 contrast
2. A11y-02: Add branded focus ring
3. A11y-03: Add skip-nav link
4. A11y-04: Add aria-current to sidebar

### Phase 2: High Impact
5. UX-01: Add confirmation dialogs for destructive actions
6. UX-02: Add toast notification system
7. Perf-07: Route-based code splitting
8. A11y-07: Modal focus trap

### Phase 3: Polish
9. Perf-01-04: Memoization pass
10. Qual-01-02: Error handling pass
11. Resp-01-04: Overflow fixes
12. UX-04-08: Empty states, skeletons, password toggle

---

## Scores by Criteria (0-4)

| Criterion | Score | Notes |
|---|---|---|
| A11y: Contrast | 1 | gray-400 fails AA |
| A11y: ARIA | 2 | Some labels exist, gaps in sidebar/modals |
| A11y: Keyboard | 1 | Focus ring removed, no skip-nav, no focus trap |
| A11y: Semantics | 3 | Good heading hierarchy, landmarks present |
| Perf: Render | 2 | Inline styles everywhere, no memo |
| Perf: Bundle | 2 | No code splitting, 129KB gzip |
| Perf: Images | 2 | No lazy loading, no optimization |
| Resp: Breakpoints | 3 | useMediaQuery well used |
| Resp: Overflow | 2 | Long text can break |
| Resp: Touch | 3 | Most targets adequate |
| Code: TypeScript | 3 | Mostly typed, some `any` |
| Code: Error handling | 2 | Empty catches everywhere |
| Code: Dead code | 4 | Clean, minimal dead code |
| UX: Loading | 3 | Skeletons present |
| UX: Empty | 2 | Generic text |
| UX: Errors | 2 | Silent failures |
| UX: Confirmation | 1 | No confirmation dialogs |
| UX: Forms | 2 | Submit-only validation |

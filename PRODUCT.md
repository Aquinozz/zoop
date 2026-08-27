# PRODUCT.md — PetLink

## Product
PetLink is a two-sided marketplace connecting pet owners (tutors) with pet service providers (prestadores) in Brazil. Tutors find, compare, book, and review services like grooming, veterinary care, training, and boarding. Prestadores manage their schedules, accept bookings, and build their reputation through reviews.

**Tagline:** Encontre o profissional certo para cuidar do seu pet.

## Business Model
Startup real — monetização futura via comissão por agendamento ou subscription para prestadores. Atualmente em MVP funcional sem cobrança.

## Maturity
MVP funcional — core features funcionais, deploy ativo no Render, em iteração contínua de design e UX.

## Target Users
- **Tutors** (pet owners): Buscam serviços para seus pets, comparam prestadores, agendam e avaliam.
- **Prestadores** (pet service providers): Veterinários, pet shops, banho e tosa, passeadores, creches. Gerenciam agenda e perfil.

## Key Workflows
1. **Descoberta**: Tutor navega por prestadores, filtra por tipo/cidade/bairro, vê avaliações.
2. **Agendamento**: Tutor seleciona prestador, escolhe pet, data/hora e tipo de serviço.
3. **Gestão**: Tutor acompanha agendamentos (próximos, concluídos, cancelados). Prestador confirma ou cancela.
4. **Avaliação**: Após conclusão, tutor avalia com estrelas e comentário.
5. **Perfil**: Prestador gerencia foto, banner, serviços, descrição, localização.

## Features
- Auth com JWT (login, registro, roles)
- Dashboard personalizado por role (tutor / prestador)
- CRUD de pets com upload de foto (crop modal)
- Busca e listagem de prestadores com mapa
- Agendamento com calendário e types de serviço
- Sistema de avaliações com estrelas
- Perfil de prestador público com WhatsApp link
- Upload de foto e banner com crop
- Geocoding (Nominatim) para coordenadas
- Admin endpoints (backfill coords, seed de dados)

## Tone of Voice
Divertido e jovem. Linguagem acessível, tom leve, sem ser profissional demais. Pode usar emojis com moderação. Fala com o usuário como um amigo que entende de pets.

## Platform
Web — SPA React (TypeScript, Vite) + API Spring Boot (Java 21). Deploy no Render (free tier). Container Docker combinado.

## Scope
Brasil, conteúdo em PT-BR.

## Constraints
- Free tier Render: cold start ~30s, uploads efêmeros
- Backend e frontend no mesmo container Docker
- Neon Postgres (serverless) como banco
- Sem autenticação social (só email/senha)

## Success Metrics
- Usuários conseguem encontrar prestadores na sua região
- Agendamentos são criados e gerenciados com sucesso
- Avaliações são publicadas e visíveis
- Prestadores mantêm perfis atualizados

# Zoop

Plataforma web que conecta tutores de pets a profissionais e serviços para animais de estimação. Projeto acadêmico (TCC) com backend Spring Boot e frontend Vinext (React com SSR).

## Funcionalidades

**Público**
- Busca de profissionais por texto, categoria, cidade/bairro e nota mínima, com paginação e autocomplete (a partir de 3 caracteres)
- Busca "perto de mim" por geolocalização (raio em km, distância Haversine)
- Perfil público do profissional com foto, banner, serviços, horário, nota média e avaliações

**Tutor**
- Cadastro e login com JWT; sessão renovada automaticamente enquanto o app está em uso
- Gestão de pets: cadastrar, editar, remover e foto com editor (enquadrar, zoom e girar)
- Agendamento com calendário, horários ocupados bloqueados e opção de atendimento domiciliar
- Remarcar, cancelar e excluir agendamentos, mostrando só os horários livres do profissional
- Aceitar o novo horário proposto pelo profissional ou escolher outro
- Histórico de atendimentos e avaliação do profissional (1–5 estrelas + comentário)
- Foto de perfil

**Profissional**
- Painel com solicitações pendentes e agenda do dia
- Agenda semanal com confirmação, finalização e cancelamento de atendimentos
- Propor outro horário para um atendimento; o tutor aceita ou escolhe outro
- Lista de clientes e pets atendidos, com histórico
- Edição do perfil: contato, descrição, local, serviços, foto e banner
- Horário de atendimento por dia da semana, com até dois períodos por dia (intervalo de almoço), e bloqueio de datas (folgas, feriados, férias)
- Avaliações recebidas, com distribuição de notas e média por mês
- Relatórios por período: atendimentos, taxas de conclusão e cancelamento, serviços mais pedidos, clientes e notas, com gráficos e exportação em CSV

**Mensalidade dos profissionais** (Stripe)
- O profissional se cadastra sozinho em "Criar conta → Sou profissional" e assina a mensalidade em uma página do Stripe, com período de teste configurável
- Sem a mensalidade em dia (ainda não assinou, pagamento pendente ou assinatura encerrada), ele sai da busca, não recebe agendamentos nem mensagens e só acessa a tela de assinatura
- Cartão, faturas e cancelamento ficam no portal do Stripe; o Zoop não recebe dados de cartão
- O profissional é avisado no site quando a assinatura é confirmada, quando o teste está perto do fim, quando a cobrança falha e quando a assinatura é encerrada
- Profissionais anteriores à cobrança e os cadastrados pelo admin são isentos; o selo "Profissional verificado" é concedido pelo admin

**Administrador**
- Painel próprio com os números da plataforma (tutores, profissionais, pets, agendamentos e denúncias pendentes)
- Cadastro de profissionais, definindo o e-mail e a senha de acesso, consulta da rede e correção dos dados (nome, tipo, contato, local, serviços e apresentação); o profissional é avisado
- Lista de usuários com busca por nome ou e-mail
- Recuperação de senha: o admin define uma senha nova para o usuário, que é avisado dentro do site; o "Esqueceu a senha?" do login mostra o e-mail da equipe (`CONTATO_EMAIL`)
- Desativar e reativar contas (a conta desativada não entra no site e, se for de profissional, sai da busca)
- Isentar um profissional da mensalidade ou passar a cobrá-lo, e conceder o selo de verificado
- Moderação das denúncias da comunidade e do chat; o admin só lê uma conversa enquanto há denúncia pendente sobre ela

**Comunidade** (qualquer usuário logado)
- Feed com publicações de texto e até 4 fotos, marcadas como relato, conquista ou dúvida, com vínculo opcional a um pet do autor
- Comentários e reações ("Gostei", "Ajudou", "Parabéns")
- Busca no texto das publicações, publicações salvas, seguir membros (aba "Seguindo") e edição da própria publicação
- Denúncia de publicações e comentários; o admin mantém, oculta ou remove pela fila de moderação, e o autor vê o motivo
- As fotos só são entregues a usuários logados
- Perfil de cada membro, aberto pelo nome nas publicações: foto, apresentação, cidade, pets (o tutor pode ocultá-los) e publicações; "Meu perfil" no menu da conta leva à edição
- Galeria de cada pet, com as fotos das publicações em que ele foi marcado

**Chat** (tutor e profissional)
- O tutor abre a conversa por "Enviar mensagem" no perfil do profissional; o profissional também pode iniciar, pela agenda, com tutores que têm agendamento com ele
- Qualquer dos dois pode bloquear a conversa; só quem bloqueou desbloqueia
- Qualquer dos dois pode denunciar a conversa; a moderação lê as mensagens e pode bloqueá-la de vez
- Texto e uma foto por mensagem; as fotos só são entregues aos dois participantes
- As mensagens novas chegam por consulta periódica (a cada 4 s com a conversa aberta), e o menu mostra o total de não lidas

**Notificações** (todos os usuários logados)
- Sino no cabeçalho com o total de avisos não lidos e a lista dos 30 mais recentes; abrir a lista marca como lidos
- Apagar um aviso ou todos (com confirmação), e "Ver todas" abre o histórico completo em `/notificacoes`
- Avisos de agendamento (pedido, confirmação, conclusão, cancelamento e remarcação), de avaliação recebida, de comentário em publicação e de decisão da moderação

**Regras de negócio**
- Máquina de estados do agendamento: Agendado → Confirmado → Finalizado, com cancelamento a partir de Agendado ou Confirmado
- Um profissional não pode ter dois atendimentos ativos com horários que se cruzam; o atendimento dura 30 minutos, ou o que o tutor escolher (de 30 minutos a 8 horas) num serviço cobrado por hora
- Agendamentos finalizados ou cancelados não podem ser editados
- Remarcar um atendimento confirmado o devolve para Agendado, até o profissional confirmar o novo horário; agendamentos só podem ser excluídos depois de cancelados
- Um atendimento só pode ser finalizado a partir do horário marcado
- O horário proposto pelo profissional fica reservado até o tutor responder
- O backend trabalha no horário de Brasília (`America/Sao_Paulo`), mesmo em servidores configurados em UTC
- O atendimento precisa caber no período do dia definido pelo profissional e não pode cair em data bloqueada; quem ainda não definiu a semana aceita qualquer horário
- Só é possível avaliar atendimentos finalizados, uma vez por atendimento

## Stack

| Camada | Tecnologias |
|--------|-------------|
| Backend | Java 21, Spring Boot 3.5, Spring Data JPA, Spring Security, JWT (jjwt), Lombok, Springdoc OpenAPI |
| Frontend | React 19, TypeScript, Vinext (Vite 8 + SSR), Tailwind CSS 4, Axios, lucide-react, fonte Plus Jakarta Sans (hospedada no projeto) |
| Banco de dados | PostgreSQL (produção) / H2 (testes) |
| Infra | Docker, Docker Compose, Nginx, Render.com |
| CI/CD | GitHub Actions (testes, lint e build) |

## Estrutura do Projeto

```
zoop/
├── app/                         # Frontend Vinext (rotas SSR)
│   ├── page.tsx                 # Home
│   ├── entrar/ e cadastro/      # Login e cadastro de tutor
│   ├── servicos/                # Busca de profissionais
│   ├── profissionais/[id]/      # Perfil público do profissional e agendamento
│   ├── tutor/                   # Painel do tutor (pets, agendamentos, histórico)
│   ├── profissional/            # Painel do profissional (agenda, clientes, relatórios, perfil e serviços, avaliações)
│   ├── admin/                   # Painel do administrador (números, profissionais, usuários)
│   ├── comunidade/              # Comunidade: feed, publicações, comentários e moderação
│   ├── mensagens/               # Chat entre tutor e profissional
│   ├── globals.css              # Tailwind e estilos da home/header
│   └── styles/                  # Estilos do app por área, importados em ordem por experience.css;
│                                #   00-tokens.css concentra cores, raios, sombras e tipografia
├── components/
│   └── zoop/                    # Componentes do app (shell, header, autocomplete, editor de fotos, UI)
├── lib/                         # api, auth, token, services, types, format, agenda, categories, search-index
├── src/main/java/pet_link/      # Backend Spring Boot
│   ├── config/                  # Segurança, JWT, Swagger, carga inicial de dados
│   ├── controllers/             # Auth, Usuario, Prestador, Pet, Appointment, Review, Relatorio, Comunidade, Chat, Admin, Notificacao, Uploads, Assinatura
│   ├── services/                # Regras de negócio + GeocodingService (Nominatim/OpenStreetMap)
│   ├── models/                  # Users, RolesEntity, PetModel, PrestadorModel, AppointmentModel, ReviewModel
│   ├── dtos/                    # DTOs de requisição/resposta
│   ├── repositories/            # Repositórios Spring Data JPA e filtros da busca
│   ├── enums/                   # UserRole, PrestadorType, AppointmentStatus
│   ├── exceptions/              # GlobalExceptionHandler + exceções personalizadas
│   └── utils/                   # ImagemUpload (validação de uploads), Disponibilidade (semana e datas bloqueadas)
├── src/test/                    # Testes do backend (JUnit + Mockito)
├── tests/                       # Testes do frontend (node --test): formatação, agenda, token, busca e render das páginas
├── render/                      # nginx.conf e entrypoint.sh (Render/Docker)
├── docker-compose.yml
├── Dockerfile.combined          # Build multi-stage: backend + frontend + Nginx
└── render.yaml                  # Deploy no Render.com
```

## Começando

### Pré-requisitos

- Java 21
- Node.js 22.13+
- PostgreSQL
- Docker (opcional)

### Backend

```bash
# Configure o .env com as variáveis de ambiente (ver seção abaixo); ele não é versionado
./mvnw spring-boot:run
```

- API: `http://localhost:8080`
- Swagger (apenas admin): `http://localhost:8080/swagger-ui/index.html`

Na primeira subida, o `DataInitializer` cria o admin (com o e-mail e a senha de `ADMIN_EMAIL` e `ADMIN_PASSWORD`), um tutor de exemplo e profissionais de demonstração.

O login e o cadastro têm limite de tentativas: 30 logins a cada 5 minutos e 10 contas por hora por IP, e cinco senhas erradas seguidas bloqueiam a conta por 15 minutos. A contagem fica em memória e zera a cada deploy.

### Banco de dados e migrações

O esquema do banco vem das migrações do Flyway em `src/main/resources/db/migration`, registradas na tabela `zoop_migracoes`. O Hibernate não altera o banco: só confere, ao subir, se o esquema bate com as entidades (`ddl-auto=validate`). Banco que já existia sem migrações recebe a V1 como linha de base, sem executá-la.

Regras ao mexer no banco:

- **Mudou uma entidade, crie uma migração.** Campo, tabela, coluna ou tipo novo pede o próximo arquivo `V<n>__descricao.sql` (a última é a `V9__duracao_do_atendimento.sql`, então a próxima é a `V10`). Sem ela, a aplicação não sobe em produção, porque o `validate` recusa o esquema, e o CI falha antes.
- **Nunca edite uma migração que já foi para a `main`.** O Flyway guarda o checksum de cada uma e recusa subir se uma já aplicada mudar. Para corrigir, crie outra migração.
- **Índices só na migração.** O `validate` não confere índices, então um `@Index` na entidade sem a migração correspondente não chega ao banco.
- **Pense nos dados que já existem.** Coluna `not null` nova precisa de `default` (ou de um `update` antes); restrição única nova falha se já houver linhas repetidas.
- **Teste num Postgres vazio** com as variáveis `TEST_*` (seção Testes) antes de enviar, como o CI faz.

### Frontend

```bash
npm install
npm run dev
```

- App: `http://localhost:5173`
- Em desenvolvimento, o Vite encaminha `/api` e `/uploads` para o backend (`API_TARGET`, padrão `http://localhost:8080`)

### Docker Compose

```bash
docker compose up -d --build
```

O container sobe o backend, o frontend Vinext e o Nginx juntos:

- App (via Nginx): `http://localhost:80`

### Testes

```bash
# Backend
./mvnw test

# Frontend
npm run lint
npm test

# Ponta a ponta (com backend e frontend rodando localmente)
npm run test:e2e
```

O `test:e2e` abre o Chrome/Chromium instalado na máquina e percorre o fluxo principal pela interface: o tutor agenda, o horário fica bloqueado, o profissional confirma (e o botão de finalizar fica desabilitado antes do horário), finaliza o atendimento de demonstração do dia anterior, o tutor avalia e a avaliação aparece no perfil público. Ele grava dados, então só roda contra `localhost`.

Os dados de demonstração incluem um atendimento confirmado da tutora Bianca com a Clínica Pet Feliz no dia anterior, para mostrar o fluxo de finalizar e avaliar (só é possível finalizar depois do horário marcado). Ele é recriado a cada inicialização do backend quando não houver outro assim.

O `PetLinkApplicationTests` sobe o contexto completo num H2 em memória e nunca usa o banco do `.env`. No CI ele roda num Postgres vazio, com as migrações e o `validate` (variáveis `TEST_DATASOURCE_URL`, `TEST_DATASOURCE_USERNAME`, `TEST_DATASOURCE_PASSWORD`, `TEST_FLYWAY_ENABLED=true` e `TEST_DDL_AUTO=validate`).

## Endpoints Principais

Os caminhos abaixo são os do backend; pelo Nginx ou pelo Vite eles ficam sob `/api`.

| Método | Rota | Descrição | Acesso |
|--------|------|-----------|--------|
| POST | `/auth/register` | Cadastro de tutor | Público |
| POST | `/auth/login` | Login (retorna JWT) | Público |
| POST | `/auth/register-profissional` | Cadastro feito pelo próprio profissional | Público |
| GET | `/auth/me` | Dados do usuário atual | Autenticado |
| GET | `/auth/contato` | E-mail da equipe para quem esqueceu a senha | Público |
| POST | `/usuarios/me/renovar-token` | Troca o token atual por um novo | Autenticado |
| POST | `/usuarios/me/foto` | Foto de perfil do tutor | Autenticado |
| GET | `/prestadores/busca` | Busca paginada (texto, tipos, local, bairros, nota, ordem) | Público |
| GET | `/prestadores/proximos` | Busca por proximidade (lat/lng/raio) | Público |
| GET | `/prestadores/top-avaliados` | Profissionais mais bem avaliados | Público |
| GET | `/prestadores/locais` | Bairros e cidades com profissionais | Público |
| GET | `/prestadores/{id}` | Perfil do profissional | Público |
| GET | `/prestadores/{id}/avaliacoes` | Avaliações do profissional (paginadas) | Público |
| GET | `/prestadores/{id}/horarios-ocupados` | Horários ocupados em um dia (`servico` opcional: no prestador que atende serviços diferentes juntos, só os do mesmo serviço) | Público |
| GET | `/prestadores/{id}/horarios-confirmados` | Horários já confirmados em um dia (mesmo `servico` opcional) | Público |
| PATCH | `/prestadores/meu-perfil` | Atualiza o próprio perfil, a semana de atendimento (`horarios`), o horário próprio de cada serviço (`horariosPorServico`), se atende serviços diferentes no mesmo horário (`atendeServicosJuntos`), o preço de cada serviço (`precos`; sem preço = "A combinar"; `porHora` = valor por hora) e as datas bloqueadas (`diasBloqueados`) | Profissional |
| POST | `/prestadores/upload-foto`, `/upload-banner` | Foto e banner do profissional | Profissional |
| POST | `/prestadores` | Cadastra um profissional com e-mail e senha de acesso | Admin |
| GET | `/admin/resumo` | Números gerais da plataforma | Admin |
| GET | `/admin/usuarios` | Usuários, com busca (`q`) e paginação | Admin |
| PUT | `/admin/usuarios/{id}/senha` | Define uma senha nova para o usuário | Admin |
| PUT | `/admin/usuarios/{id}/ativo` | Desativa ou reativa a conta (`valor`) | Admin |
| PUT | `/admin/profissionais/{id}/isento` | Isenta da mensalidade ou passa a cobrar (`valor`) | Admin |
| GET | `/notificacoes`, `/notificacoes/nao-lidas` | Avisos do usuário e total de não lidos | Autenticado |
| POST | `/notificacoes/lidas` | Marca todos os avisos como lidos | Autenticado |
| GET | `/notificacoes/todas` | Histórico completo, paginado | Autenticado |
| DELETE | `/notificacoes/{id}`, `/notificacoes` | Apaga um aviso do próprio usuário, ou todos | Autenticado |
| GET | `/uploads/**` | Imagens públicas (pets, perfis, banners), lidas do banco | Público |
| GET | `/assinatura` | Situação da mensalidade | Profissional |
| POST | `/assinatura/checkout`, `/assinatura/portal` | Endereço da página de pagamento ou do portal do Stripe | Profissional |
| POST | `/stripe/webhook` | Eventos do Stripe, validados pela assinatura do cabeçalho | Stripe |
| GET | `/admin/profissionais` | Profissionais com a situação da mensalidade | Admin |
| PUT | `/admin/profissionais/{id}` | Corrige nome, tipo, contato, local, serviços e apresentação | Admin |
| PUT | `/admin/profissionais/{id}/verificado` | Concede ou retira o selo de verificado | Admin |
| GET / POST | `/pets` | Lista e cadastra pets | Tutor / Admin |
| PUT / DELETE | `/pets/{id}` | Edita e remove um pet | Tutor / Admin |
| POST / DELETE | `/pets/{id}/upload-foto`, `/pets/{id}/foto` | Envia e remove a foto do pet | Tutor / Admin |
| GET / POST | `/appointment` | Lista e cria agendamentos | Autenticado |
| PUT / DELETE | `/appointment/{id}` | Remarca e exclui um agendamento | Tutor dono / Admin |
| PATCH | `/appointment/{id}/status` | Confirma, finaliza (a partir do horário marcado) ou cancela | Tutor / Profissional |
| PATCH | `/appointment/{id}/proposta` | Propõe outro horário, com motivo opcional | Profissional do atendimento |
| PATCH | `/appointment/{id}/proposta/aceitar` | Aceita o horário proposto; o atendimento fica confirmado | Tutor dono / Admin |
| GET | `/relatorios/profissional` | Relatório consolidado do período (`de`, `ate`) | Profissional |
| GET | `/relatorios/profissional/atendimentos.csv` | Atendimentos do período em CSV | Profissional |
| GET / POST | `/comunidade/posts` | Feed paginado (`tipo`, `meus`, `q`, `salvos`, `seguindo`, `autorId`) e nova publicação com fotos | Autenticado |
| PUT | `/comunidade/posts/{id}` | Edita o texto e o tipo da própria publicação | Autor |
| PUT / DELETE | `/comunidade/posts/{id}/salvo` | Guarda ou tira dos salvos | Autenticado |
| PUT / DELETE | `/comunidade/perfis/{id}/seguir` | Segue ou deixa de seguir um membro | Autenticado |
| GET | `/comunidade/perfis/{id}`, `/comunidade/perfis/me` | Perfil de um membro na comunidade | Autenticado |
| PUT | `/comunidade/perfil` | Edita apresentação, cidade e visibilidade dos pets | Tutor / Admin |
| DELETE | `/comunidade/posts/{id}` | Exclui a publicação | Autor / Admin |
| GET / POST | `/comunidade/posts/{id}/comentarios` | Lista e cria comentários | Autenticado |
| DELETE | `/comunidade/comentarios/{id}` | Exclui o comentário | Autor / Admin |
| PUT / DELETE | `/comunidade/posts/{id}/reacao` | Reage ou retira a reação | Autenticado |
| POST | `/comunidade/denuncias` | Denuncia publicação, comentário ou conversa do chat (`conversaId`, só participante) | Autenticado |
| GET | `/comunidade/moderacao/denuncias` | Fila de denúncias pendentes | Admin |
| POST | `/comunidade/moderacao/denuncias/{id}/decisao` | Mantém, oculta ou remove o conteúdo; numa conversa, ocultar ou remover a bloqueia | Admin |
| GET | `/comunidade/moderacao/denuncias/{id}/mensagens`, `.../midia/{arquivo}` | Mensagens e fotos da conversa denunciada, só com a denúncia pendente | Admin |
| GET | `/comunidade/pets/{id}/fotos` | Fotos das publicações em que o pet foi marcado | Autenticado |
| GET | `/comunidade/midia/{arquivo}` | Foto de uma publicação | Autenticado |
| GET | `/chat/conversas` | Conversas do usuário, com prévia e não lidas | Tutor / Profissional |
| POST | `/chat/conversas` | Abre a conversa: tutor com um profissional, ou profissional com um tutor que tem agendamento com ele | Tutor / Profissional |
| PUT | `/chat/conversas/{id}/bloqueio` | Bloqueia ou desbloqueia a conversa (`valor`) | Participante |
| GET / POST | `/chat/conversas/{id}/mensagens` | Lê (`depoisDe`) e envia mensagens com texto e foto | Participante |
| GET | `/chat/nao-lidas` | Total de mensagens não lidas | Tutor / Profissional |
| GET | `/chat/midia/{arquivo}` | Foto de uma mensagem | Participante |
| GET / POST | `/reviews` | Lista e cria avaliações | Autenticado |
| DELETE | `/reviews/{id}` | Exclui a própria avaliação | Autor / Admin |

Uploads aceitam apenas imagens JPEG, PNG ou WebP de até 5 MB; o tipo é verificado pelo conteúdo do arquivo. As imagens ficam guardadas no banco (tabela `arquivos`) e são entregues em `/uploads/...`, então não se perdem quando o container é recriado. As fotos da comunidade e do chat são reduzidas no navegador (até 1600 px, JPEG) antes do envio.

## Variáveis de Ambiente

O `.env` (ignorado pelo Git) é lido pelo Docker Compose e pelo Spring Boot. As principais variáveis:

| Variável | Descrição |
|----------|-----------|
| `SPRING_DATASOURCE_URL` | URL de conexão do PostgreSQL |
| `SPRING_DATASOURCE_USERNAME` | Usuário do banco |
| `SPRING_DATASOURCE_PASSWORD` | Senha do banco |
| `JWT_SECRET` | Chave de assinatura do JWT |
| `JWT_EXPIRATION` | Validade do token em ms (padrão 900000 = 15 min) |
| `UPLOAD_DIR` | Pasta de imagens da versão antiga; o que ainda estiver nela é importado para o banco na primeira leitura (padrão `./uploads`) |
| `ADMIN_EMAIL` | E-mail do admin inicial |
| `ADMIN_PASSWORD` | Senha do admin inicial. Não tem valor padrão: sem ela o admin não é criado e o erro aparece no log. O `npm run test:e2e` também lê esta variável |
| `APP_PROXIES_CONFIAVEIS` | Quantos proxies próprios acrescentam IP ao `X-Forwarded-For` antes do backend, para achar o IP real no limite de tentativas (padrão 1: o nginx do container) |
| `CONTATO_EMAIL` | E-mail mostrado em "Esqueceu a senha?" no login (padrão: `ADMIN_EMAIL`) |
| `GOOGLE_CLIENT_ID` | ID do cliente OAuth do Google (`...apps.googleusercontent.com`) para o botão "Continuar com o Google". Sem ele, o botão não aparece. No Google Cloud Console, crie um "ID do cliente OAuth" do tipo **Aplicativo da Web** e coloque em "Origens JavaScript autorizadas" o endereço do site e `http://localhost:5173` |
| `API_TARGET` | (frontend, dev) endereço do backend para o proxy do Vite |
| `MAPBOX_TOKEN` | Token público do Mapbox (`pk...`) para o tempo de carro com trânsito na busca por perto. Sem ele, mostra só a distância |
| `STRIPE_SECRET_KEY` | Chave secreta do Stripe (`sk_test_...` em modo de teste). Sem ela e sem o preço, a cobrança fica desligada |
| `STRIPE_PRICE_ID` | ID do preço recorrente mensal criado no Stripe (`price_...`) |
| `STRIPE_WEBHOOK_SECRET` | Segredo do webhook (`whsec_...`) |
| `STRIPE_TRIAL_DAYS` | Dias de teste grátis (padrão 0 = sem teste) |
| `APP_BASE_URL` | Endereço público do site, para onde o Stripe devolve o usuário (padrão `http://localhost:5173`) |

## Mensalidade com Stripe (modo de teste)

1. Crie a conta em stripe.com e mantenha o **modo de teste** ligado.
2. Crie um produto "Mensalidade Zoop" com um preço **recorrente mensal** e copie o ID do preço (`price_...`).
3. Copie a chave secreta de teste (`sk_test_...`).
4. Ative o **portal do cliente** nas configurações de cobrança.
5. Crie um webhook para `https://<seu-site>/api/stripe/webhook` com os eventos `checkout.session.completed`, `customer.subscription.created`, `customer.subscription.updated`, `customer.subscription.deleted` e `customer.subscription.trial_will_end` (aviso de fim do teste), e copie o segredo (`whsec_...`).
6. Preencha as variáveis `STRIPE_*` e `APP_BASE_URL` no `.env` e no Render.

No computador, o webhook chega pelo Stripe CLI: `stripe listen --forward-to localhost:8080/stripe/webhook` (o comando mostra o `whsec_...` a usar). Cartão de teste: `4242 4242 4242 4242`, qualquer validade futura e CVC.

Sem as variáveis do Stripe, ninguém é bloqueado e o cadastro próprio cria o profissional como isento.

## Deploy

Configurado para **Render.com** via `render.yaml`:

- Build multi-stage com `Dockerfile.combined` (Spring Boot + build Vinext + Nginx)
- O Nginx serve o frontend e faz proxy das rotas `/api/` e `/uploads/` para o backend
- Backend roda internamente em `8090`, frontend Vinext em `3000` e Nginx expõe a porta `80`
- O banco é o PostgreSQL do Neon, acessado pelo endereço com pooler; por isso o driver roda com `prepareThreshold=0`

## Licença

Projeto acadêmico (TCC) — todos os direitos reservados.

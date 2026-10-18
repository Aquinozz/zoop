-- O Postgres não cria índice para chave estrangeira sozinho. Sem estes, as consultas mais frequentes
-- (agenda, conflito de horário, pets e avaliações do perfil, papéis de cada login) leem a tabela inteira.

-- Agenda do profissional, checagem de conflito e horários ocupados do dia.
create index if not exists idx_agendamento_prestador_data on appointment_model (prestador_id, data_hora);
-- Meus agendamentos e histórico do tutor.
create index if not exists idx_agendamento_tutor_data on appointment_model (tutor_id, data_hora);
create index if not exists idx_agendamento_pet on appointment_model (pet_id);

-- A chave primária começa por role_id; os papéis são carregados pelo usuário em toda autenticação.
create index if not exists idx_user_roles_usuario on user_roles (user_id);

create index if not exists idx_pet_tutor on pet_model (tutor_id);

create index if not exists idx_prestador_horarios_prestador on prestador_horarios (prestador_id);
create index if not exists idx_prestador_dias_bloqueados_prestador on prestador_dias_bloqueados (prestador_id);

create index if not exists idx_review_prestador on reviews (prestador_id);
create index if not exists idx_review_tutor on reviews (tutor_id);
create index if not exists idx_review_agendamento on reviews (agendamento_id);

-- A restrição única (tutor_id, prestador_id) já atende o tutor; o profissional precisa do seu.
create index if not exists idx_conversa_prestador on chat_conversas (prestador_id);

-- Feed da comunidade, perfil do autor e galeria do pet.
create index if not exists idx_post_status_criado on comunidade_posts (status, criado_em);
create index if not exists idx_post_autor on comunidade_posts (autor_id);
create index if not exists idx_post_pet on comunidade_posts (pet_id);
create index if not exists idx_post_fotos_post on comunidade_post_fotos (post_id);
create index if not exists idx_comentario_post on comunidade_comentarios (post_id);
create index if not exists idx_reacao_usuario on comunidade_reacoes (usuario_id);
create index if not exists idx_salvo_usuario on comunidade_salvos (usuario_id);
create index if not exists idx_seguidor_seguido on comunidade_seguidores (seguido_id);

create index if not exists idx_denuncia_post on comunidade_denuncias (post_id);
create index if not exists idx_denuncia_comentario on comunidade_denuncias (comentario_id);
create index if not exists idx_denuncia_conversa on comunidade_denuncias (conversa_id);

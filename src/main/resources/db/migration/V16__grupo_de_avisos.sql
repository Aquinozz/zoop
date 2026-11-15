-- Grupo oficial "Avisos Zoop": todos os membros participam e só a equipe do Zoop envia (pelo painel do admin).
alter table chat_conversas add column oficial boolean not null default false;
alter table chat_conversas alter column oficial drop default;

insert into chat_conversas (tipo, nome, descricao, foto_url, publico, oficial, criada_em, atualizada_em)
values ('GRUPO', 'Avisos Zoop', 'Novidades e avisos da equipe do Zoop. Só a equipe envia mensagens aqui.', '/icon.png', false, true, now(), now());

-- Contas ativas que não são da equipe; quem entrar depois é incluído no login.
insert into chat_membros (conversa_id, usuario_id, admin, leu_em, entrou_em)
select c.id, u.id, false, now(), now()
from chat_conversas c cross join users u
where c.oficial
  and (u.ativo is null or u.ativo = true)
  and not exists (select 1 from user_roles ur join roles r on r.id = ur.role_id where ur.user_id = u.id and r.nome = 'ROLE_ADMIN');

-- Um envio repetido podia gravar duas avaliações do mesmo atendimento; fica só a primeira.
delete from reviews r
where r.agendamento_id is not null
  and exists (select 1 from reviews o where o.agendamento_id = r.agendamento_id and o.id < r.id);

-- Mesma conta do ReviewService, agora sem as repetidas.
update prestador_model p
set avaliacao_media = (select avg(r.nota) from reviews r where r.prestador_id = p.id)
where exists (select 1 from reviews r where r.prestador_id = p.id);

create unique index if not exists uk_review_agendamento on reviews (agendamento_id);

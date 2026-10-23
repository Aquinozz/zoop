-- Cada serviço pode ter um horário próprio (ex.: banho e tosa só de terça e quinta de manhã). O serviço sem horário
-- próprio continua seguindo a semana de atendimento (prestador_horarios), então nada muda para quem já está cadastrado.
create table if not exists prestador_horarios_servico (
    abre time(6) not null,
    fecha time(6) not null,
    prestador_id bigint not null,
    dia varchar(255) not null check (dia in ('MONDAY','TUESDAY','WEDNESDAY','THURSDAY','FRIDAY','SATURDAY','SUNDAY')),
    servico varchar(255) not null,
    constraint fk_prestador_horarios_servico_prestador foreign key (prestador_id) references prestador_model
);

create index if not exists idx_prestador_horarios_servico_prestador on prestador_horarios_servico (prestador_id);

-- Serviços diferentes no mesmo horário (uma consulta e um banho e tosa às 10h) só quando o profissional marca que a
-- equipe dá conta. Começa desligado: a regra de sempre, um atendimento por vez.
alter table prestador_model
    add column if not exists atende_servicos_juntos boolean not null default false;

-- Serviço cobrado por hora: o tutor escolhe quanto tempo de atendimento quer. Os outros continuam com 30 minutos.
alter table appointment_model
    add column if not exists duracao_minutos integer not null default 30,
    add column if not exists fim_atendimento timestamp(6),
    add column if not exists fim_proposta timestamp(6);

-- O fim fica guardado para a checagem de conflito comparar intervalos (um passeio das 10h às 12h ocupa as 11h).
update appointment_model
set fim_atendimento = data_hora + interval '30 minutes',
    fim_proposta = data_hora_proposta + interval '30 minutes'
where fim_atendimento is null;

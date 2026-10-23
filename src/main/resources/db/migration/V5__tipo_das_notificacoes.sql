-- A tela escolhia a cor do aviso lendo o texto (uma frase alterada perdia a cor). Agora o aviso guarda o tipo.
-- Coluna nova com padrão OUTRO: nenhum aviso existente fica sem valor.
alter table notificacoes
    add column if not exists tipo varchar(255) not null default 'OUTRO'
    check (tipo in ('PEDIDO','REMARCACAO','CONFIRMACAO','CONCLUSAO','CANCELAMENTO','OUTRO'));

-- Os avisos de atendimento que já existem ganham o tipo pelas frases do AppointmentService (cancelamento primeiro,
-- como a tela fazia). Os outros continuam OUTRO.
update notificacoes set tipo = 'CANCELAMENTO'
where tipo = 'OUTRO' and texto like '% cancelou %';

update notificacoes set tipo = 'CONFIRMACAO'
where tipo = 'OUTRO' and (texto like '% confirmou %' or texto like '% aceitou o novo horário%');

update notificacoes set tipo = 'CONCLUSAO'
where tipo = 'OUTRO' and texto like '% concluiu %';

update notificacoes set tipo = 'PEDIDO'
where tipo = 'OUTRO' and texto like '% pediu um agendamento %';

update notificacoes set tipo = 'REMARCACAO'
where tipo = 'OUTRO' and (texto like '% remarcou %' or texto like '% propôs mudar %');

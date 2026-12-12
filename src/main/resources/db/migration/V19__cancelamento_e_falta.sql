-- "Não compareceu" como status do atendimento e prazo de cancelamento definido pelo profissional.
-- O check antigo do status nasceu sem nome (V1 ou ddl-auto); procura pelo conteúdo para funcionar nos dois casos.
do $$
declare restricao record;
begin
    for restricao in
        select conname from pg_constraint
        where conrelid = 'appointment_model'::regclass and contype = 'c' and pg_get_constraintdef(oid) like '%status%'
    loop
        execute format('alter table appointment_model drop constraint %I', restricao.conname);
    end loop;
end $$;

alter table appointment_model add constraint appointment_model_status_check
    check (status in ('AGENDADO', 'CONFIRMADO', 'FINALIZADO', 'CANCELADO', 'NAO_COMPARECEU'));

-- Horas de antecedência mínima para o tutor cancelar ou remarcar um atendimento confirmado; nulo = sem prazo.
alter table prestador_model add column antecedencia_cancelamento_horas integer;

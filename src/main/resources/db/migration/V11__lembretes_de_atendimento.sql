-- Horário do atendimento para o qual cada lembrete já saiu. Remarcado, deixa de bater e o lembrete sai de novo.
alter table appointment_model add column if not exists lembrete_vespera_para timestamp(6);
alter table appointment_model add column if not exists lembrete_proximo_para timestamp(6);

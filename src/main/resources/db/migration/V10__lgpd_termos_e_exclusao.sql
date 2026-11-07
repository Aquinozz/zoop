-- Quando a pessoa aceitou os termos de uso e a política de privacidade (nulo: conta anterior a eles).
alter table users add column if not exists termos_aceitos_em timestamp(6);
-- Conta excluída pelo próprio titular: os dados pessoais foram apagados e ela não volta a ser ativada.
alter table users add column if not exists excluido_em timestamp(6);

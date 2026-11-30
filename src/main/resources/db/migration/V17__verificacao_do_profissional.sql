-- Dados para a equipe conferir se o profissional pode exercer o serviço (CPF/CNPJ, CRMV e a consulta do CNPJ).
alter table prestador_model
    add column documento varchar(14),
    add column crmv varchar(10),
    add column crmv_uf varchar(2),
    add column cnpj_situacao varchar(40),
    add column cnpj_cnae varchar(200),
    add column cnpj_razao_social varchar(200),
    add column verificacao_recusada_em timestamp(6),
    add column verificacao_motivo varchar(300);

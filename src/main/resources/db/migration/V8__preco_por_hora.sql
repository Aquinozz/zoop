-- O preço do serviço pode ser por hora ("R$ 40/h"). Começa desligado: quem já tem preço continua com o valor fixo.
alter table prestador_precos_servico
    add column if not exists por_hora boolean not null default false;

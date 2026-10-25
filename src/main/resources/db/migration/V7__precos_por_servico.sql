-- Preço de cada serviço, em reais. Opcional: o serviço sem preço aparece como "A combinar".
create table if not exists prestador_precos_servico (
    preco numeric(10,2) not null,
    prestador_id bigint not null,
    servico varchar(255) not null,
    constraint fk_prestador_precos_servico_prestador foreign key (prestador_id) references prestador_model
);

create index if not exists idx_prestador_precos_servico_prestador on prestador_precos_servico (prestador_id);

-- Menor preço do profissional, para o "a partir de" da busca sem carregar a lista de cada um. Nulo = tudo a combinar.
alter table prestador_model
    add column if not exists preco_minimo numeric(10,2);

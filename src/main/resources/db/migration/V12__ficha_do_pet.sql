-- Ficha do pet, vista pelo profissional no agendamento. Tudo opcional.
alter table pet_model add column if not exists peso_kg float(53);
alter table pet_model add column if not exists alergias varchar(300);
alter table pet_model add column if not exists medicacao varchar(300);
alter table pet_model add column if not exists cuidados varchar(500);

-- Vacinas aplicadas, com a data.
create table if not exists pet_vacinas (
    pet_id bigint not null,
    nome varchar(120) not null,
    data date not null,
    constraint fk_pet_vacinas_pet foreign key (pet_id) references pet_model
);

create index if not exists idx_pet_vacinas_pet on pet_vacinas (pet_id);

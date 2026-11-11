-- Resposta pública do profissional a uma avaliação recebida.
alter table reviews add column resposta varchar(500);
alter table reviews add column resposta_em timestamp(6);

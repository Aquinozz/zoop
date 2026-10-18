-- O login passou a comparar o e-mail em minúsculas; contas antigas gravadas com maiúsculas são ajustadas.
-- Quem colide com outra conta (mesmo e-mail com outra caixa) fica como está, para não violar o unique.
update users u
set email = lower(trim(u.email))
where u.email <> lower(trim(u.email))
  and not exists (
      select 1 from users o
      where o.id <> u.id and lower(trim(o.email)) = lower(trim(u.email))
  );

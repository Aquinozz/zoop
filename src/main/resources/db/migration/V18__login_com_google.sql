-- Falso nas contas criadas pelo login com Google: a pessoa não conhece a senha (aleatória) e confirma ações com o Google.
alter table users add column senha_definida boolean;

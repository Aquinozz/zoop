-- Agendamentos criados juntos ("toda semana") compartilham o mesmo código de série.
ALTER TABLE appointment_model ADD COLUMN serie varchar(36);
CREATE INDEX idx_appointment_serie ON appointment_model (serie);

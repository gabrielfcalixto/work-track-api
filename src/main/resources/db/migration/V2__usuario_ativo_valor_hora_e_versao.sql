-- Desativar em vez de apagar: usuário com horas lançadas não pode sumir do histórico.
ALTER TABLE gfc_user ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;

-- Valor da hora por projeto, base do faturamento.
ALTER TABLE gfc_projects ADD COLUMN hourly_rate DECIMAL(12, 2) NOT NULL DEFAULT 0;

-- Lock otimista: dois gestores editando o mesmo projeto/tarefa não se sobrescrevem.
ALTER TABLE gfc_projects ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE gfc_task ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

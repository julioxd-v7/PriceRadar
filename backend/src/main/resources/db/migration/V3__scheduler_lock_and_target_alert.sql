-- Alerta de preço-alvo "armado": dispara uma vez ao atingir o alvo e é rearmado
-- quando o preço volta a ficar acima dele ou quando o usuário altera o alvo.
ALTER TABLE products ADD COLUMN target_alert_armed BOOLEAN NOT NULL DEFAULT TRUE;

-- Garante, no próprio banco, que só exista UMA execução do robô em andamento,
-- mesmo com várias instâncias da aplicação rodando.
CREATE UNIQUE INDEX uk_job_executions_single_running
    ON job_executions (execution_status)
    WHERE execution_status = 'RUNNING';

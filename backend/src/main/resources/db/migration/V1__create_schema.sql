-- =====================================================================
-- PriceRadar - esquema inicial
-- =====================================================================

CREATE TABLE users (
    id                     BIGSERIAL PRIMARY KEY,
    name                   VARCHAR(120)  NOT NULL,
    email                  VARCHAR(254)  NOT NULL,
    password_hash          VARCHAR(100)  NOT NULL,
    role                   VARCHAR(20)   NOT NULL DEFAULT 'USER',
    notification_email     VARCHAR(254),
    notify_price_drop      BOOLEAN       NOT NULL DEFAULT TRUE,
    notify_target_reached  BOOLEAN       NOT NULL DEFAULT TRUE,
    min_drop_percent       NUMERIC(5, 2) NOT NULL DEFAULT 0,
    created_at             TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('USER', 'ADMIN')),
    CONSTRAINT ck_users_min_drop CHECK (min_drop_percent >= 0 AND min_drop_percent <= 100)
);

CREATE TABLE products (
    id                    BIGSERIAL PRIMARY KEY,
    user_id               BIGINT         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name                  VARCHAR(500)   NOT NULL,
    url                   VARCHAR(2048)  NOT NULL,
    image_url             VARCHAR(2048),
    store                 VARCHAR(120)   NOT NULL,
    currency              VARCHAR(3)     NOT NULL DEFAULT 'BRL',
    current_price         NUMERIC(14, 2),
    target_price          NUMERIC(14, 2),
    monitoring_status     VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE',
    availability          VARCHAR(20)    NOT NULL DEFAULT 'UNKNOWN',
    consecutive_failures  INTEGER        NOT NULL DEFAULT 0,
    last_error            VARCHAR(1000),
    created_at            TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    last_checked_at       TIMESTAMPTZ,
    CONSTRAINT uk_products_user_url UNIQUE (user_id, url),
    CONSTRAINT ck_products_status CHECK (monitoring_status IN ('ACTIVE', 'PAUSED')),
    CONSTRAINT ck_products_availability CHECK (availability IN ('IN_STOCK', 'OUT_OF_STOCK', 'UNKNOWN')),
    CONSTRAINT ck_products_current_price CHECK (current_price IS NULL OR current_price >= 0),
    CONSTRAINT ck_products_target_price CHECK (target_price IS NULL OR target_price > 0)
);

CREATE INDEX idx_products_user ON products (user_id);
CREATE INDEX idx_products_status ON products (monitoring_status);
CREATE INDEX idx_products_store ON products (store);

CREATE TABLE price_history (
    id            BIGSERIAL PRIMARY KEY,
    product_id    BIGINT         NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    price         NUMERIC(14, 2),
    availability  VARCHAR(20)    NOT NULL DEFAULT 'UNKNOWN',
    collected_at  TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_history_price CHECK (price IS NULL OR price >= 0),
    CONSTRAINT ck_history_availability CHECK (availability IN ('IN_STOCK', 'OUT_OF_STOCK', 'UNKNOWN'))
);

CREATE INDEX idx_history_product_collected ON price_history (product_id, collected_at DESC);

CREATE TABLE notifications (
    id                 BIGSERIAL PRIMARY KEY,
    user_id            BIGINT         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    product_id         BIGINT         NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    price_history_id   BIGINT         REFERENCES price_history (id) ON DELETE SET NULL,
    previous_price     NUMERIC(14, 2),
    current_price      NUMERIC(14, 2) NOT NULL,
    notification_type  VARCHAR(30)    NOT NULL,
    delivery_status    VARCHAR(20)    NOT NULL DEFAULT 'PENDING',
    dedup_key          VARCHAR(200)   NOT NULL,
    attempts           INTEGER        NOT NULL DEFAULT 0,
    created_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    sent_at            TIMESTAMPTZ,
    error_message      VARCHAR(1000),
    CONSTRAINT uk_notifications_dedup UNIQUE (dedup_key),
    CONSTRAINT ck_notifications_type CHECK (notification_type IN ('PRICE_DROP', 'TARGET_REACHED')),
    CONSTRAINT ck_notifications_status CHECK (delivery_status IN ('PENDING', 'SENT', 'FAILED', 'SKIPPED'))
);

CREATE INDEX idx_notifications_user_created ON notifications (user_id, created_at DESC);
CREATE INDEX idx_notifications_product ON notifications (product_id);
CREATE INDEX idx_notifications_status ON notifications (delivery_status);

CREATE TABLE scraping_logs (
    id                  BIGSERIAL PRIMARY KEY,
    product_id          BIGINT        REFERENCES products (id) ON DELETE CASCADE,
    job_execution_id    BIGINT,
    url                 VARCHAR(2048),
    execution_status    VARCHAR(20)   NOT NULL,
    execution_duration  BIGINT        NOT NULL DEFAULT 0, -- milissegundos
    attempts            INTEGER       NOT NULL DEFAULT 1,
    strategy            VARCHAR(60),
    error_message       VARCHAR(1000),
    executed_at         TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_logs_status CHECK (execution_status IN ('SUCCESS', 'FAILED'))
);

CREATE INDEX idx_logs_product_executed ON scraping_logs (product_id, executed_at DESC);
CREATE INDEX idx_logs_executed ON scraping_logs (executed_at DESC);
CREATE INDEX idx_logs_status ON scraping_logs (execution_status);

CREATE TABLE job_executions (
    id                       BIGSERIAL PRIMARY KEY,
    trigger_type             VARCHAR(20)   NOT NULL DEFAULT 'SCHEDULED',
    started_at               TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    finished_at              TIMESTAMPTZ,
    total_products           INTEGER       NOT NULL DEFAULT 0,
    successful_collections   INTEGER       NOT NULL DEFAULT 0,
    failed_collections       INTEGER       NOT NULL DEFAULT 0,
    notifications_generated  INTEGER       NOT NULL DEFAULT 0,
    execution_status         VARCHAR(30)   NOT NULL DEFAULT 'RUNNING',
    error_message            VARCHAR(1000),
    CONSTRAINT ck_jobs_trigger CHECK (trigger_type IN ('SCHEDULED', 'MANUAL')),
    CONSTRAINT ck_jobs_status CHECK (execution_status IN ('RUNNING', 'COMPLETED', 'COMPLETED_WITH_ERRORS', 'FAILED', 'SKIPPED'))
);

CREATE INDEX idx_jobs_started ON job_executions (started_at DESC);

ALTER TABLE scraping_logs
    ADD CONSTRAINT fk_logs_job FOREIGN KEY (job_execution_id) REFERENCES job_executions (id) ON DELETE SET NULL;
CREATE INDEX idx_logs_job ON scraping_logs (job_execution_id);

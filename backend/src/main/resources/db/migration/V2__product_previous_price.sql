-- Preço válido anterior ao atual: permite filtrar "produtos com redução" direto no banco.
ALTER TABLE products ADD COLUMN previous_price NUMERIC(14, 2);
ALTER TABLE products ADD CONSTRAINT ck_products_previous_price CHECK (previous_price IS NULL OR previous_price >= 0);

CREATE INDEX idx_products_failures ON products (consecutive_failures) WHERE consecutive_failures > 0;

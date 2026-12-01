-- Date-times are stored without time zone and always expressed in UTC.
-- A single warehouse: the stock on hand is a column of the product.
CREATE TABLE products (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Stored trimmed and in upper case, so the same code cannot be registered twice with different casing
    sku        VARCHAR(50)    NOT NULL UNIQUE,
    name       VARCHAR(150)   NOT NULL,
    price      NUMERIC(12, 2) NOT NULL CHECK (price > 0),
    -- The last guard against selling stock that is not there
    stock      INT            NOT NULL DEFAULT 0 CHECK (stock >= 0),
    created_at TIMESTAMP      NOT NULL
);

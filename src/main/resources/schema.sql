-- Idempotent on purpose: spring.sql.init runs this on every startup.
-- Each guard is "IF <condition> <single statement>" rather than
-- "IF ... BEGIN ... END" — Spring's script splitter breaks on ';', and a
-- BEGIN/END block full of semicolons gets torn in half by that splitter.
IF NOT EXISTS (
    SELECT
        *
    FROM
        sys.tables
    WHERE
        name = 'products'
)
CREATE TABLE
    dbo.products (
        id BIGINT IDENTITY (1, 1) PRIMARY KEY,
        sku NVARCHAR (64) NOT NULL,
        name NVARCHAR (200) NOT NULL,
        description NVARCHAR (1000) NULL,
        price DECIMAL(10, 2) NOT NULL,
        stock_quantity INT NOT NULL DEFAULT 0,
        created_at DATETIME2 NOT NULL,
        updated_at DATETIME2 NOT NULL
    );

IF NOT EXISTS (
    SELECT
        *
    FROM
        sys.indexes
    WHERE
        name = 'ux_products_sku'
) CREATE UNIQUE INDEX ux_products_sku ON dbo.products (sku);

IF NOT EXISTS (
    SELECT
        1
    FROM
        dbo.products
)
INSERT INTO
    dbo.products (
        sku,
        name,
        description,
        price,
        stock_quantity,
        created_at,
        updated_at
    )
VALUES
    (
        'SKU-001',
        'Mechanical keyboard',
        '75% layout, hot-swappable switches',
        89.99,
        42,
        SYSUTCDATETIME (),
        SYSUTCDATETIME ()
    ),
    (
        'SKU-002',
        'USB-C dock',
        '10-port dock with 100W passthrough',
        59.50,
        8,
        SYSUTCDATETIME (),
        SYSUTCDATETIME ()
    ),
    (
        'SKU-003',
        '27in monitor',
        '1440p, 144Hz',
        279.00,
        15,
        SYSUTCDATETIME (),
        SYSUTCDATETIME ()
    ),
    (
        'SKU-004',
        'Webcam',
        '1080p with privacy shutter',
        34.99,
        3,
        SYSUTCDATETIME (),
        SYSUTCDATETIME ()
    );
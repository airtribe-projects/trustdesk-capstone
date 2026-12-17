ALTER TABLE customers DROP CONSTRAINT IF EXISTS customers_tier_check;
ALTER TABLE customers
    ADD CONSTRAINT customers_tier_check CHECK (tier IN ('gold', 'silver', 'standard', 'vip'));

ALTER TABLE tickets DROP CONSTRAINT IF EXISTS tickets_channel_check;
ALTER TABLE tickets
    ADD CONSTRAINT tickets_channel_check CHECK (channel IN ('email', 'chat', 'web'));

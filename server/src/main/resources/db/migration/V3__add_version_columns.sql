-- Optimistic locking: Hibernate (@Version) adds "AND version = ?" to every UPDATE of these rows and
-- increments the column, so an update based on stale data fails instead of silently overwriting
-- somebody else's change (lost update). Payments are never updated, so they need no version.

ALTER TABLE app_user      ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE zone          ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE subscriber    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE subscription  ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE tariff_month  ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE meter_reading ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE invoice       ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE app_user      ADD CONSTRAINT ck_app_user_version      CHECK (version >= 0);
ALTER TABLE zone          ADD CONSTRAINT ck_zone_version          CHECK (version >= 0);
ALTER TABLE subscriber    ADD CONSTRAINT ck_subscriber_version    CHECK (version >= 0);
ALTER TABLE subscription  ADD CONSTRAINT ck_subscription_version  CHECK (version >= 0);
ALTER TABLE tariff_month  ADD CONSTRAINT ck_tariff_month_version  CHECK (version >= 0);
ALTER TABLE meter_reading ADD CONSTRAINT ck_meter_reading_version CHECK (version >= 0);
ALTER TABLE invoice       ADD CONSTRAINT ck_invoice_version       CHECK (version >= 0);

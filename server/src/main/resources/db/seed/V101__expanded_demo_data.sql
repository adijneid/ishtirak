-- Expanded development demo. Applied once by Flyway; fictional people, phones and meters.
-- Adds enough history for the subscriber, reading, billing, invoice, payment and report screens.

INSERT INTO zone (name, is_rural) VALUES
    ('Kfardebian Heights', TRUE),
    ('Bnachii Lakeside', FALSE);

-- July and September/October rates are illustrative demo values. The ministry rates in V100 remain intact.
INSERT INTO tariff_month (billing_month, price_per_kwh, fee_5a, fee_10a, fee_per_extra_5a, rural_uplift_pct) VALUES
    ('2026-07-01', 45500, 385000, 685000, 300000, 10.0),
    ('2026-09-01', 49200, 385000, 685000, 300000, 10.0),
    ('2026-10-01', 51000, 385000, 685000, 300000, 10.0);

INSERT INTO subscriber (zone_id, full_name, phone, address, status) VALUES
    ((SELECT zone_id FROM zone WHERE name='Zgharta Center'), 'Samir Aoun', '03 710 101', 'Center, building 8', 'ACTIVE'),
    ((SELECT zone_id FROM zone WHERE name='Zgharta Center'), 'Lara Gerges', '70 710 102', 'New market road', 'ACTIVE'),
    ((SELECT zone_id FROM zone WHERE name='Zgharta Center'), 'Charbel Nader', '76 710 103', 'Industrial street', 'ACTIVE'),
    ((SELECT zone_id FROM zone WHERE name='Ehden'), 'Rana Sfeir', '03 710 104', 'Horsh district', 'ACTIVE'),
    ((SELECT zone_id FROM zone WHERE name='Ehden'), 'Elias Hobeika', '71 710 105', 'Old town, house 12', 'ACTIVE'),
    ((SELECT zone_id FROM zone WHERE name='Ardeh'), 'Mira Khazen', '81 710 106', 'Upper village', 'ACTIVE'),
    ((SELECT zone_id FROM zone WHERE name='Ardeh'), 'Tony Richa', '03 710 107', 'River road', 'ACTIVE'),
    ((SELECT zone_id FROM zone WHERE name='Kfardebian Heights'), 'Nour Farah', '70 710 108', 'Cedar lane', 'ACTIVE'),
    ((SELECT zone_id FROM zone WHERE name='Kfardebian Heights'), 'Jad Maalouf', '76 710 109', 'Church square', 'ACTIVE'),
    ((SELECT zone_id FROM zone WHERE name='Kfardebian Heights'), 'Maya Daher', '03 710 110', 'Mountain road', 'ACTIVE'),
    ((SELECT zone_id FROM zone WHERE name='Bnachii Lakeside'), 'Ralph Tannous', '71 710 111', 'Lake road', 'ACTIVE'),
    ((SELECT zone_id FROM zone WHERE name='Bnachii Lakeside'), 'Dima Fakhry', '81 710 112', 'Pine street', 'ACTIVE'),
    ((SELECT zone_id FROM zone WHERE name='Bnachii Lakeside'), 'Nabil Saad', '03 710 113', 'East shore', 'ACTIVE'),
    ((SELECT zone_id FROM zone WHERE name='Zgharta Center'), 'Closed Demo Account', '70 710 114', 'Former subscriber', 'CLOSED'),
    ((SELECT zone_id FROM zone WHERE name='Ehden'), 'Seasonal Demo Account', '76 710 115', 'Summer house', 'ACTIVE');

INSERT INTO subscription (subscriber_id, meter_serial, amperage, initial_reading, start_date, end_date)
SELECT s.subscriber_id, v.meter, v.amps, v.initial_value, v.starts, v.ends
FROM (VALUES
    ('03 710 101','MTR-DEMO-001',5, 100.0,'2026-07-01'::date,NULL::date),
    ('70 710 102','MTR-DEMO-002',10,250.0,'2026-07-01'::date,NULL::date),
    ('76 710 103','MTR-DEMO-003',15,800.0,'2026-07-01'::date,NULL::date),
    ('03 710 104','MTR-DEMO-004',20, 50.0,'2026-07-01'::date,NULL::date),
    ('71 710 105','MTR-DEMO-005',25,1400.0,'2026-07-01'::date,NULL::date),
    ('81 710 106','MTR-DEMO-006',30,320.0,'2026-07-01'::date,NULL::date),
    ('03 710 107','MTR-DEMO-007',5, 900.0,'2026-07-01'::date,NULL::date),
    ('70 710 108','MTR-DEMO-008',10,120.0,'2026-07-01'::date,NULL::date),
    ('76 710 109','MTR-DEMO-009',15, 60.0,'2026-07-01'::date,NULL::date),
    ('03 710 110','MTR-DEMO-010',20,600.0,'2026-07-01'::date,NULL::date),
    ('71 710 111','MTR-DEMO-011',25, 10.0,'2026-07-01'::date,NULL::date),
    ('81 710 112','MTR-DEMO-012',60,2000.0,'2026-07-01'::date,NULL::date),
    ('03 710 113','MTR-DEMO-013',5, 400.0,'2026-07-01'::date,NULL::date),
    ('70 710 114','MTR-DEMO-014',10, 30.0,'2026-07-01'::date,'2026-08-31'::date),
    ('76 710 115','MTR-DEMO-015',15, 75.0,'2026-07-01'::date,'2026-09-30'::date)
) AS v(phone,meter,amps,initial_value,starts,ends)
JOIN subscriber s ON s.phone=v.phone;

-- Month-to-month consumption patterns. MTR-DEMO-013 deliberately has no August reading;
-- MTR-DEMO-012, 013, and 015 have no October reading for the live billing preview.
INSERT INTO meter_reading (subscription_id, billing_month, reading_value, read_at, read_by)
SELECT sub.subscription_id, x.month_start,
       sub.initial_reading + (x.step * (12 + (sub.subscription_id % 8) * 4))::numeric(10,1),
       x.month_start + INTERVAL '27 days', (SELECT user_id FROM app_user WHERE username='collector')
FROM subscription sub
JOIN subscriber s ON s.subscriber_id=sub.subscriber_id
JOIN (VALUES
    ('2026-07-01'::date,1),('2026-08-01'::date,2),('2026-09-01'::date,3),('2026-10-01'::date,4)
) AS x(month_start,step) ON TRUE
WHERE sub.meter_serial LIKE 'MTR-DEMO-%'
  AND NOT (sub.meter_serial='MTR-DEMO-013' AND x.month_start='2026-08-01')
  AND NOT (sub.meter_serial IN ('MTR-DEMO-012','MTR-DEMO-013','MTR-DEMO-015') AND x.month_start='2026-10-01')
  AND (sub.end_date IS NULL OR x.month_start <= sub.end_date);

-- Create realistic historical invoice snapshots for July through September.
WITH billable AS (
    SELECT r.reading_id, r.reading_value - COALESCE(prev.reading_value, sub.initial_reading) AS consumption,
           sub.amperage, z.is_rural, t.price_per_kwh, t.fee_5a, t.fee_10a,
           t.fee_per_extra_5a, t.rural_uplift_pct, r.billing_month
    FROM meter_reading r
    JOIN subscription sub ON sub.subscription_id=r.subscription_id
    JOIN subscriber s ON s.subscriber_id=sub.subscriber_id
    JOIN zone z ON z.zone_id=s.zone_id
    JOIN tariff_month t ON t.billing_month=r.billing_month
    LEFT JOIN LATERAL (
        SELECT p.reading_value FROM meter_reading p
        WHERE p.subscription_id=r.subscription_id AND p.billing_month<r.billing_month
        ORDER BY p.billing_month DESC LIMIT 1
    ) prev ON TRUE
    WHERE sub.meter_serial LIKE 'MTR-DEMO-%' AND r.billing_month<'2026-10-01'
), amounts AS (
    SELECT reading_id, billing_month,
           ROUND(consumption*price_per_kwh*(CASE WHEN is_rural THEN 1+rural_uplift_pct/100 ELSE 1 END)
             + CASE WHEN amperage=5 THEN fee_5a WHEN amperage=10 THEN fee_10a
                    ELSE fee_10a+((amperage-10)/5)*fee_per_extra_5a END,0) AS amount_due
    FROM billable
)
INSERT INTO invoice (reading_id, consumption_kwh, amount_due, issued_at)
SELECT a.reading_id, r.reading_value - COALESCE(prev.reading_value, sub.initial_reading), a.amount_due,
       a.billing_month + INTERVAL '28 days'
FROM amounts a
JOIN meter_reading r ON r.reading_id=a.reading_id
JOIN subscription sub ON sub.subscription_id=r.subscription_id
LEFT JOIN LATERAL (
    SELECT p.reading_value FROM meter_reading p
    WHERE p.subscription_id=r.subscription_id AND p.billing_month<r.billing_month
    ORDER BY p.billing_month DESC LIMIT 1
) prev ON TRUE;

-- Include one void invoice so filters and void handling are visible in the demo.
WITH target AS (
    SELECT i.invoice_id FROM invoice i
    JOIN meter_reading r ON r.reading_id=i.reading_id
    JOIN subscription sub ON sub.subscription_id=r.subscription_id
    WHERE sub.meter_serial='MTR-DEMO-001' AND r.billing_month='2026-07-01'
)
UPDATE invoice SET voided=TRUE, void_reason='Demo: corrected meter entry' WHERE invoice_id IN (SELECT invoice_id FROM target);

-- Mix paid, partially paid, and unpaid invoices with realistic receipt history.
WITH ranked AS (
    SELECT i.invoice_id, i.amount_due, ROW_NUMBER() OVER (ORDER BY i.invoice_id) AS n
    FROM invoice i
    JOIN meter_reading r ON r.reading_id=i.reading_id
    JOIN subscription sub ON sub.subscription_id=r.subscription_id
    WHERE sub.meter_serial LIKE 'MTR-DEMO-%' AND NOT i.voided
), payments AS (
    SELECT invoice_id, amount_due, n,
           CASE WHEN n % 3=1 THEN amount_due
                WHEN n % 3=2 THEN GREATEST(1, FLOOR(amount_due*0.4))
                ELSE 0 END AS paid
    FROM ranked
)
INSERT INTO payment (invoice_id, receipt_no, amount, method, paid_at, received_by)
SELECT invoice_id, 'DEMO-' || LPAD(n::text,6,'0'), paid,
       CASE WHEN n % 2=0 THEN 'TRANSFER' ELSE 'CASH' END,
       TIMESTAMP '2026-10-01 10:00:00' + (n || ' hours')::interval,
       (SELECT user_id FROM app_user WHERE username='collector')
FROM payments WHERE paid>0;

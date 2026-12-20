-- PostgreSQL partial unique index guaranteeing at most one active (PENDING)
-- quote per provider on a given repair request even under concurrent inserts.
CREATE UNIQUE INDEX uq_quotes_active_request_provider
    ON quotes (repair_request_id, provider_id)
    WHERE status = 'PENDING';

-- SPEC-021: buscar documentos idénticos (mismo SHA-256) entre trámites para alertar a Secretaría.
CREATE INDEX ix_documento_hash ON documento (hash_sha256);

-- SPEC-011: fecha del último envío a Secretaría (T01 y, más adelante, T04).
ALTER TABLE pasantia ADD COLUMN enviada_en TIMESTAMPTZ;

-- NOT VALID: exige la fecha a los trámites que salgan de BORRADOR desde ahora, sin revalidar datos anteriores.
ALTER TABLE pasantia
    ADD CONSTRAINT ck_pasantia_enviada CHECK (estado = 'BORRADOR' OR enviada_en IS NOT NULL) NOT VALID;

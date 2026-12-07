-- Documentos coletados (atos do DOU, notícias da Receita...).
CREATE TABLE documento (
    id              BIGSERIAL PRIMARY KEY,
    fonte           VARCHAR(30)  NOT NULL,           -- DOU, RFB_NOTICIAS
    chave_externa   VARCHAR(300) NOT NULL,           -- id do ato no DOU, URL da notícia
    tipo            VARCHAR(200),                    -- Instrução Normativa, Lei, Notícia...
    orgao           VARCHAR(500),                    -- hierarquia do órgão (DOU)
    titulo          TEXT         NOT NULL,
    ementa          TEXT,
    texto           TEXT,
    url             VARCHAR(1000),
    data_publicacao DATE         NOT NULL,
    secao           VARCHAR(20),
    edicao          VARCHAR(20),
    pagina          VARCHAR(20),
    coletado_em     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- Texto sem acentos e em minúsculas (montado no Java), base da busca.
    busca_texto     TEXT         NOT NULL,
    busca           TSVECTOR GENERATED ALWAYS AS (to_tsvector('portuguese', busca_texto)) STORED,
    CONSTRAINT uk_documento_fonte_chave UNIQUE (fonte, chave_externa)
);

CREATE INDEX ix_documento_busca ON documento USING GIN (busca);
CREATE INDEX ix_documento_data ON documento (data_publicacao DESC, id DESC);

-- Histórico das execuções de coleta.
CREATE TABLE coleta (
    id            BIGSERIAL PRIMARY KEY,
    fonte         VARCHAR(30)  NOT NULL,
    referencia    VARCHAR(100) NOT NULL,             -- data da edição ou URL do feed
    iniciada_em   TIMESTAMPTZ  NOT NULL,
    terminada_em  TIMESTAMPTZ,
    status        VARCHAR(20)  NOT NULL,             -- OK, SEM_EDICAO, ERRO
    lidos         INT          NOT NULL DEFAULT 0,
    novos         INT          NOT NULL DEFAULT 0,
    mensagem      TEXT
);

CREATE INDEX ix_coleta_iniciada ON coleta (iniciada_em DESC);

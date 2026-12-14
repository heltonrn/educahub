-- Executar UMA vez no PostgreSQL local, conectado como superusuário (ex.: postgres).
-- No Windows: psql -U postgres -f docs/db/criar-bancos-locais.sql
-- Troque a senha se quiser; depois informe-a em EDUCAHUB_DB_SENHA ou no application-local.properties.
CREATE ROLE educahub LOGIN PASSWORD 'educahub';
CREATE DATABASE educahub OWNER educahub ENCODING 'UTF8' TEMPLATE template0;
CREATE DATABASE educahub_test OWNER educahub ENCODING 'UTF8' TEMPLATE template0;

-- PostgreSQL (Supabase: SQL Editor). Ejecutar una vez, como administrador.
-- Cambia la contrasena antes de ejecutar y NO guardes la real en git.
CREATE ROLE ms_asistencia LOGIN PASSWORD 'CAMBIAR_ESTA_CONTRASENA';
GRANT ms_asistencia TO CURRENT_USER;
-- Esquema propio: este usuario no tiene permisos sobre los de otros servicios.
CREATE SCHEMA IF NOT EXISTS asistencia AUTHORIZATION ms_asistencia;

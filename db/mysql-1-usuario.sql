-- MySQL / MariaDB / TiDB. Ejecutar una vez, como administrador.
-- Cambia la contrasena antes de ejecutar y NO guardes la real en git.
-- En TiDB Cloud Starter el usuario lleva el prefijo del cluster: '<prefijo>.ms_asistencia'.
CREATE DATABASE IF NOT EXISTS asistenciaITCH;
CREATE USER IF NOT EXISTS 'ms_asistencia'@'%' IDENTIFIED BY 'CAMBIAR_ESTA_CONTRASENA';
-- Solo su base: no puede leer las de otros servicios. DDL_AUTO=update necesita CREATE y ALTER.
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES ON asistenciaITCH.* TO 'ms_asistencia'@'%';

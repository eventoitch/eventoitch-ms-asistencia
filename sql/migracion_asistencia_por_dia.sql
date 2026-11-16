-- Migracion: asistencia por dia del evento.
-- Ejecutar ANTES de arrancar la nueva version del microservicio.
-- Hibernate (ddl-auto=update) agrega columnas, pero NO quita la unicidad antigua sobre inscripcionId.

USE asistenciaITCH;

-- 1. Columna fecha (nullable mientras se rellena).
ALTER TABLE asistencia ADD COLUMN fecha DATE NULL;

-- 2. Los registros existentes toman el dia de su entrada.
UPDATE asistencia SET fecha = DATE(fechaHoraEntrada) WHERE fecha IS NULL;

-- 3. Localizar el indice unico antiguo sobre inscripcionId (el nombre lo genera Hibernate).
SHOW INDEX FROM asistencia WHERE Column_name = 'inscripcionId';

-- 4. Quitar ese indice unico (reemplazar NOMBRE_INDICE por el Key_name que devolvio el paso 3).
-- ALTER TABLE asistencia DROP INDEX NOMBRE_INDICE;

-- 5. fecha obligatoria y nueva unicidad por (inscripcion, dia).
ALTER TABLE asistencia MODIFY fecha DATE NOT NULL;
ALTER TABLE asistencia ADD UNIQUE KEY uk_asistencia_inscripcion_fecha (inscripcionId, fecha);
-- Nota: al arrancar el servicio, Hibernate crea tambien su propia unicidad (UK... generada) sobre
-- (inscripcionId, fecha). Es duplicada e inofensiva; puede dejarse o borrarse uno de los dos.

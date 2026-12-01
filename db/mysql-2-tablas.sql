-- Tablas de ms-asistencia (MySQL / MariaDB / TiDB). Ejecutar despues de mysql-1-usuario.sql.
-- Generado de las entidades.
USE asistenciaITCH;

CREATE TABLE `asistencia` (
  `idAsistencia` bigint(20) NOT NULL AUTO_INCREMENT,
  `asistio` bit(1) NOT NULL,
  `estatus` int(11) NOT NULL,
  `estudianteId` bigint(20) NOT NULL,
  `eventoId` bigint(20) NOT NULL,
  `fecha` date NOT NULL,
  `fechaHoraEntrada` datetime(6) NOT NULL,
  `inscripcionId` bigint(20) NOT NULL,
  `metodoValidacion` enum('MANUAL','QR') NOT NULL,
  PRIMARY KEY (`idAsistencia`),
  UNIQUE KEY `UK61li37emcni0j3tot5rluxp6k` (`inscripcionId`,`fecha`)
) DEFAULT CHARSET=utf8mb4;

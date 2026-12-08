package com.eventoitch.asistencia.security;

import com.eventoitch.asistencia.controller.AsistenciaController;
import com.eventoitch.asistencia.exception.GlobalExceptionHandler;
import com.eventoitch.asistencia.service.AsistenciaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Consultar pide sesion; escribir asistencias es solo del personal del evento. */
@WebMvcTest(controllers = AsistenciaController.class)
@Import({SecurityConfig.class, ManejadorErroresSeguridad.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "seguridad.jwt.secreto=secreto-de-pruebas-con-al-menos-treinta-y-dos-caracteres")
class AsistenciaRolesTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private AsistenciaService asistenciaService;

    @Test
    void estudianteEInvitadoConsultanPeroNoEscriben() throws Exception {
        for (String rol : new String[]{"ESTUDIANTE", "INVITADO", "DOCENTE"}) {
            mvc.perform(get("/api/asistencia/estudiante/7").with(conRol(rol))).andExpect(status().isOk());
            mvc.perform(delete("/api/asistencia/7").with(conRol(rol))).andExpect(status().isForbidden());
        }
    }

    @Test
    void personalDelEventoEscribe() throws Exception {
        for (String rol : new String[]{"ORGANIZADOR", "ADMINISTRADOR"}) {
            mvc.perform(delete("/api/asistencia/7").with(conRol(rol))).andExpect(status().is2xxSuccessful());
        }
    }

    @Test
    void soloElPersonalConsultaRegistrosPorIdOEvento() throws Exception {
        for (String ruta : new String[]{"/api/asistencia/7", "/api/asistencia/evento/1",
                "/api/asistencia/evento/1/resumen", "/api/asistencia/evento/1/inscritos"}) {
            mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
            for (String rol : new String[]{"ESTUDIANTE", "INVITADO"}) {
                mvc.perform(get(ruta).with(conRol(rol))).andExpect(status().isForbidden());
            }
            for (String rol : new String[]{"DOCENTE", "ORGANIZADOR", "ADMINISTRADOR"}) {
                mvc.perform(get(ruta).with(conRol(rol))).andExpect(status().isOk());
            }
        }
    }

    private static RequestPostProcessor conRol(String rol) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + rol));
    }
}

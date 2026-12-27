package pe.coopac.asistente;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ChatControllerTest {

    private final MockMvc http = MockMvcBuilders.standaloneSetup(new ChatController(new SimulatedModel(), null, null)).build();

    /** Lo encontró el laboratorio (ZAP): una entrada mal formada respondía 502, como si la pasarela estuviera caída. */
    @Test
    void unaEntradaIlegibleEsErrorDeQuienLlama() throws Exception {
        for (String body : new String[] {"{", "{\"text\":\"hola\",\"history\":[],\"engine\":\"OTRA\"}"}) {
            http.perform(post("/asistente-api/mensajes").header("Authorization", "Bearer x").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }
}

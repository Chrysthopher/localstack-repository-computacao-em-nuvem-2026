package br.edu.utfpr.sqs.common;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;


public final class JsonUtils {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS, true);

    private JsonUtils() {
    }

    public static String paraJson(Pedido pedido) {
        try {
            return MAPPER.writeValueAsString(pedido);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao gerar JSON do pedido", e);
        }
    }

    public static Pedido deJson(String json) throws JsonProcessingException {
        return MAPPER.readValue(json, Pedido.class);
    }
}

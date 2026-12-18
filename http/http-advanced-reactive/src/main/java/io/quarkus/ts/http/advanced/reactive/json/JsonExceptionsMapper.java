package io.quarkus.ts.http.advanced.reactive.json;

import java.util.HashMap;
import java.util.Map;

import jakarta.json.JsonException;
import jakarta.json.bind.JsonbException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

public class JsonExceptionsMapper {
    @Provider
    public static class JsonExceptionMapper implements ExceptionMapper<JsonException> {
        @Override
        public Response toResponse(JsonException e) {
            return getResponse(e);
        }
    }

    @Provider
    public static class JsonbExceptionMapper implements ExceptionMapper<JsonbException> {
        @Override
        public Response toResponse(JsonbException e) {
            return getResponse(e);
        }
    }

    private static Response getResponse(RuntimeException e) {
        String message = e.getMessage();

        Map<String, Object> entity = new HashMap<>();
        entity.put("stack", message);

        return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(entity)
                .build();
    }
}

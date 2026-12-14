package ar.edu.austral.grupo10.language.web;

import ar.edu.austral.grupo10.language.dto.ErrorsResponse;
import ar.edu.austral.grupo10.language.dto.MessageResponse;
import ar.edu.austral.grupo10.language.rules.InvalidRulesException;
import ar.edu.austral.grupo10.language.service.InvalidCodeException;
import ar.edu.austral.grupo10.language.service.InvalidRequestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Traduce los errores a las respuestas del contrato. Solo aplica a {@link LanguageController}, así
 * no cambia cómo responden otros controllers que tenga el servicio.
 */
@RestControllerAdvice(assignableTypes = LanguageController.class)
public class LanguageExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(LanguageExceptionHandler.class);

    @ExceptionHandler({InvalidRequestException.class, InvalidRulesException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public MessageResponse badRequest(RuntimeException e) {
        return new MessageResponse(e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public MessageResponse unreadable(HttpMessageNotReadableException e) {
        return new MessageResponse("El cuerpo del pedido no es un JSON válido para este endpoint");
    }

    @ExceptionHandler(InvalidCodeException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
    public ErrorsResponse invalidCode(InvalidCodeException e) {
        return new ErrorsResponse(e.errors());
    }

    // Cualquier otra excepción es un error del engine o del servicio, no del pedido.
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public MessageResponse internal(Exception e) {
        LOG.error("Error interno en el servicio de lenguaje", e);
        return new MessageResponse("Error interno del servicio");
    }
}

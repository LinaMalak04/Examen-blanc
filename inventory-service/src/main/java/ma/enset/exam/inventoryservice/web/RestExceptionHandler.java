package ma.enset.exam.inventoryservice.web;

import org.axonframework.common.AxonException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;
import java.util.concurrent.CompletionException;

/** Les erreurs metier levees dans les agregats sont renvoyees en HTTP 400 avec leur message. */
@RestControllerAdvice
public class RestExceptionHandler {

    @ExceptionHandler({AxonException.class, CompletionException.class, IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<Map<String, String>> handle(Exception e) {
        Throwable cause = e;
        while (cause.getCause() != null && cause != cause.getCause()) cause = cause.getCause();
        String message = String.valueOf(cause.getMessage())
                .replace("An exception was thrown by the remote message handling component: ", "");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", message));
    }
}

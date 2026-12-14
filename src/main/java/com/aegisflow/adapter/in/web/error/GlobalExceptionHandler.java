
package com.aegisflow.adapter.in.web.error;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final String PROBLEM_NAMESPACE = "urn:aegisflow:problem:";

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        List<FieldViolation> errors = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> new FieldViolation(
                        error.getField(),
                        error.getDefaultMessage() == null
                                ? "Invalid value"
                                : error.getDefaultMessage()))
                .distinct()
                .sorted(Comparator.comparing(FieldViolation::field)
                        .thenComparing(FieldViolation::message))
                .toList();

        ProblemDetail problem = createProblem(
                HttpStatus.BAD_REQUEST,
                "validation-error",
                "Validation error",
                "One or more request fields are invalid.",
                request);

        problem.setProperty("errors", errors);

        return response(problem, headers, HttpStatus.BAD_REQUEST);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            org.springframework.http.converter.HttpMessageNotReadableException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        ProblemDetail problem = createProblem(
                HttpStatus.BAD_REQUEST,
                "malformed-request",
                "Malformed request",
                "The request body is missing or contains invalid data.",
                request);

        return response(problem, headers, HttpStatus.BAD_REQUEST);
    }

    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body,
            HttpHeaders headers,
            HttpStatusCode statusCode,
            WebRequest request) {

        if (body instanceof ProblemDetail) {
            ProblemDetail sanitizedProblem = sanitizeProblem(statusCode, request);
            return response(sanitizedProblem, headers, statusCode);
        }

        return super.createResponseEntity(body, headers, statusCode, request);
    }

    @ExceptionHandler(AuthorizationDeniedException.class)
    public ResponseEntity<Object> handleAuthorizationDenied(
            AuthorizationDeniedException exception,
            HttpServletRequest request) {

        ServletWebRequest webRequest = new ServletWebRequest(request);

        ProblemDetail problem = createProblem(
                HttpStatus.FORBIDDEN,
                "access-denied",
                "Access denied",
                "You do not have permission to access this resource.",
                webRequest);

        return response(
                problem,
                HttpHeaders.EMPTY,
                HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpectedException(
            Exception exception,
            HttpServletRequest request) {

        // Log only the exception type; do not expose exception messages or request data.
        LOGGER.error(
                "Unhandled exception while processing request. Exception type: {}",
                exception.getClass().getName());

        ServletWebRequest webRequest = new ServletWebRequest(request);

        ProblemDetail problem = createProblem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "internal-error",
                "Internal server error",
                "An unexpected error occurred.",
                webRequest);

        return response(
                problem,
                HttpHeaders.EMPTY,
                HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private ProblemDetail sanitizeProblem(
            HttpStatusCode status,
            WebRequest request) {

        if (status.value() == HttpStatus.BAD_REQUEST.value()) {
            return createProblem(
                    status,
                    "malformed-request",
                    "Malformed request",
                    "The request could not be understood or contains invalid data.",
                    request);
        }

        if (status.value() == HttpStatus.NOT_FOUND.value()) {
            return createProblem(
                    status,
                    "resource-not-found",
                    "Resource not found",
                    "The requested resource was not found.",
                    request);
        }

        if (status.value() == HttpStatus.INTERNAL_SERVER_ERROR.value()) {
            return createProblem(
                    status,
                    "internal-error",
                    "Internal server error",
                    "An unexpected error occurred.",
                    request);
        }

        return createProblem(
                status,
                "http-" + status.value(),
                "Request failed",
                "The request could not be processed.",
                request);
    }

    private ProblemDetail createProblem(
            HttpStatusCode status,
            String type,
            String title,
            String detail,
            WebRequest request) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(PROBLEM_NAMESPACE + type));
        problem.setTitle(title);

        if (request instanceof ServletWebRequest servletWebRequest) {
            String requestUri = servletWebRequest.getRequest().getRequestURI();
            problem.setInstance(URI.create(requestUri));
        }

        return problem;
    }

    private ResponseEntity<Object> response(
            ProblemDetail problem,
            HttpHeaders originalHeaders,
            HttpStatusCode status) {

        HttpHeaders headers = new HttpHeaders();
        headers.putAll(originalHeaders);
        headers.setContentType(MediaType.APPLICATION_PROBLEM_JSON);

        return new ResponseEntity<>(problem, headers, status);
    }

    public record FieldViolation(String field, String message) {
    }
}

package ai.saathi.portal.exception;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import ai.saathi.portal.dto.ApiErrorResponse;
import ai.saathi.portal.dto.ApiFieldError;

@Component
public class ApiErrorResponseFactory {
    public ApiErrorResponse create(
            HttpServletRequest request,
            HttpStatus status,
            String code,
            String message,
            List<ApiFieldError> fieldErrors) {
        Object requestIdAttribute = request.getAttribute(RequestCorrelationFilter.REQUEST_ID_ATTRIBUTE);
        String requestId = requestIdAttribute == null
                ? UUID.randomUUID().toString()
                : requestIdAttribute.toString();
        return new ApiErrorResponse(
                Instant.now(),
                status.value(),
                code,
                message,
                List.copyOf(fieldErrors),
                request.getRequestURI(),
                requestId);
    }
}

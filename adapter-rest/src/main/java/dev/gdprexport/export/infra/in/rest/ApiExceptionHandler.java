package dev.gdprexport.export.infra.in.rest;

import dev.gdprexport.export.domain.ArchiveNotFoundException;
import dev.gdprexport.export.domain.ArchiveNotReadyException;
import dev.gdprexport.export.domain.UnknownExportException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(UnknownExportException.class)
    public ProblemDetail unknownExport() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "This export does not exist.");
    }

    @ExceptionHandler(ArchiveNotReadyException.class)
    public ProblemDetail archiveNotReady() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "The archive is not ready yet.");
    }

    @ExceptionHandler(ArchiveNotFoundException.class)
    public ProblemDetail archiveGone() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.GONE, "The archive is no longer available.");
    }

    @ExceptionHandler(InvalidRequestException.class)
    public ProblemDetail invalidRequest(InvalidRequestException failure) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, failure.getMessage());
    }
}
